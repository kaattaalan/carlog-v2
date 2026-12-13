package com.carlog.garage.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.carlog.garage.domain.analytics.MaintenanceEvaluator
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.VehicleProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.math.abs
import kotlin.math.roundToLong

private const val TAG = "FuelOcrScanner"
private const val OCR_MODEL_NAME = "gemini-3.5-flash-lite"
private const val OCR_TIMEOUT_MS = 35_000L

enum class OcrSourceType(val wireValue: String, val displayLabel: String) {
    BILL("bill", "Fuel Bill"),
    PUMP_DISPLAY("pump_display", "Pump Display"),
    ODOMETER("odometer", "Odometer"),
    UNKNOWN("unknown", "Photo");

    companion object {
        fun fromWire(raw: String?): OcrSourceType {
            return entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
        }
    }
}

data class FuelOcrExtraction(
    val odometer: Double? = null,
    val fuelAdded: Double? = null,
    val pricePaid: Double? = null,
    val stationNotes: String? = null,
    val receiptDateIso: String? = null,
    val detectedSource: OcrSourceType = OcrSourceType.UNKNOWN
) {
    val hasAnyValue: Boolean
        get() = odometer != null ||
            fuelAdded != null ||
            pricePaid != null ||
            !stationNotes.isNullOrBlank() ||
            !receiptDateIso.isNullOrBlank()
}

data class FuelFormDraft(
    val odometerText: String = "",
    val fuelText: String = "",
    val priceText: String = "",
    val notesText: String = "",
    val fullTank: Boolean = true,
    val loggedAtMillis: Long = System.currentTimeMillis(),
    val dateCustomizedByUser: Boolean = false
) {
    val parsedOdometer: Double?
        get() = odometerText.toDoubleOrNull()?.takeIf { it in 0.0..10_000_000.0 }

    val parsedFuel: Double?
        get() = fuelText.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 10_000.0 }

    val parsedPrice: Double?
        get() = priceText.toDoubleOrNull()?.takeIf { it in 0.0..10_000_000.0 }

    val hasAllRequiredFields: Boolean
        get() = parsedOdometer != null && parsedFuel != null && parsedPrice != null

    val hasAnyContent: Boolean
        get() = odometerText.isNotBlank() ||
            fuelText.isNotBlank() ||
            priceText.isNotBlank() ||
            notesText.isNotBlank()
}

data class FuelOcrMergeResult(
    val updatedDraft: FuelFormDraft,
    val filledFieldLabels: List<String>,
    val preservedFieldLabels: List<String>
)

@JsonClass(generateAdapter = true)
internal data class FuelOcrWireResponse(
    val odometer: Double? = null,
    val fuelAdded: Double? = null,
    val pricePaid: Double? = null,
    val stationNotes: String? = null,
    val receiptDateIso: String? = null,
    val detectedSource: String? = null
)

object FuelOcrParser {
    private val moshi: Moshi = Moshi.Builder().build()
    private val adapter = moshi.adapter(FuelOcrWireResponse::class.java)

    fun parseJson(rawJson: String): Result<FuelOcrExtraction> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalStateException("Scanner returned an empty response."))
        }
        return runCatching {
            val wire = adapter.fromJson(trimmed)
                ?: throw IllegalStateException("Could not decode scanner JSON payload.")

            val sanitizedOdometer = wire.odometer
                ?.takeIf { it.isFinite() && it in 0.0..10_000_000.0 }
            val sanitizedFuel = wire.fuelAdded
                ?.takeIf { it.isFinite() && it > 0.0 && it <= 10_000.0 }
            val sanitizedPrice = wire.pricePaid
                ?.takeIf { it.isFinite() && it >= 0.0 && it <= 10_000_000.0 }
            val sanitizedNotes = wire.stationNotes
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(120)
            val sanitizedDate = wire.receiptDateIso
                ?.trim()
                ?.takeIf { MaintenanceEvaluator.parseIsoDateToStartOfDay(it) != null }

            FuelOcrExtraction(
                odometer = sanitizedOdometer,
                fuelAdded = sanitizedFuel,
                pricePaid = sanitizedPrice,
                stationNotes = sanitizedNotes,
                receiptDateIso = sanitizedDate,
                detectedSource = OcrSourceType.fromWire(wire.detectedSource)
            )
        }
    }

    /**
     * Merges scanned values into the active form draft by filling only empty fields
     * while preserving any previously entered or scanned values.
     */
    fun mergeIntoDraft(
        draft: FuelFormDraft,
        extraction: FuelOcrExtraction
    ): FuelOcrMergeResult {
        val filled = mutableListOf<String>()
        val preserved = mutableListOf<String>()

        var nextOdometer = draft.odometerText
        if (extraction.odometer != null) {
            if (draft.odometerText.isBlank()) {
                nextOdometer = formatScannedNumber(extraction.odometer, maxDecimals = 1)
                filled += "Odometer"
            } else {
                preserved += "Odometer"
            }
        }

        var nextFuel = draft.fuelText
        if (extraction.fuelAdded != null) {
            if (draft.fuelText.isBlank()) {
                nextFuel = formatScannedNumber(extraction.fuelAdded, maxDecimals = 2)
                filled += "Fuel"
            } else {
                preserved += "Fuel"
            }
        }

        var nextPrice = draft.priceText
        if (extraction.pricePaid != null) {
            if (draft.priceText.isBlank()) {
                nextPrice = formatScannedNumber(extraction.pricePaid, maxDecimals = 2)
                filled += "Total"
            } else {
                preserved += "Total"
            }
        }

        var nextNotes = draft.notesText
        if (!extraction.stationNotes.isNullOrBlank()) {
            if (draft.notesText.isBlank()) {
                nextNotes = extraction.stationNotes.trim().take(500)
                filled += "Station"
            } else {
                preserved += "Station"
            }
        }

        var nextDateMillis = draft.loggedAtMillis
        val receiptIso = extraction.receiptDateIso
        val parsedReceiptMillis = receiptIso
            ?.let { MaintenanceEvaluator.parseIsoDateToStartOfDay(it) }
        if (parsedReceiptMillis != null) {
            if (!draft.dateCustomizedByUser) {
                val currentIso = MaintenanceEvaluator.formatIsoDate(draft.loggedAtMillis)
                // Keep exact system time-of-day when receipt date matches today; otherwise apply receipt date.
                if (receiptIso != currentIso) {
                    nextDateMillis = parsedReceiptMillis
                }
                filled += "Date"
            } else {
                preserved += "Date"
            }
        }

        return FuelOcrMergeResult(
            updatedDraft = draft.copy(
                odometerText = nextOdometer,
                fuelText = nextFuel,
                priceText = nextPrice,
                notesText = nextNotes,
                loggedAtMillis = nextDateMillis
            ),
            filledFieldLabels = filled,
            preservedFieldLabels = preserved
        )
    }

    /**
     * Converts a complete scanned draft into a FuelEntry, falling back to system time
     * whenever no explicit receipt timestamp was provided.
     */
    fun buildFuelEntryOrNull(
        draft: FuelFormDraft,
        nowMillis: Long = System.currentTimeMillis()
    ): FuelEntry? {
        val odo = draft.parsedOdometer ?: return null
        val fuel = draft.parsedFuel ?: return null
        val price = draft.parsedPrice ?: return null
        val timestamp = if (draft.loggedAtMillis > 0L) draft.loggedAtMillis else nowMillis
        return FuelEntry(
            odometer = odo,
            fuelAdded = fuel,
            pricePaid = price,
            loggedAtMillis = timestamp,
            notes = draft.notesText.trim(),
            fullTank = true
        )
    }

    internal fun formatScannedNumber(value: Double, maxDecimals: Int): String {
        val roundedInt = value.roundToLong()
        if (abs(value - roundedInt.toDouble()) < 0.0005) {
            return roundedInt.toString()
        }
        val formatted = String.format(Locale.US, "%.${maxDecimals}f", value)
        return formatted.trimEnd('0').trimEnd('.')
    }
}

class FuelOcrScanner {
    private val ocrSchema = Schema.obj(
        properties = mapOf(
            "odometer" to Schema.double(
                description = "Total cumulative vehicle odometer reading visible on a dashboard or receipt. Ignore trip meters (Trip A / Trip B) if total odometer is shown.",
                nullable = true
            ),
            "fuelAdded" to Schema.double(
                description = "Total fuel quantity dispensed in liters or gallons.",
                nullable = true
            ),
            "pricePaid" to Schema.double(
                description = "Total bill or sale amount paid for the fuel fill-up, excluding unit rate per liter or gallon.",
                nullable = true
            ),
            "stationNotes" to Schema.string(
                description = "Short fuel station brand name and locality/city if clearly printed on a receipt.",
                nullable = true
            ),
            "receiptDateIso" to Schema.string(
                description = "Receipt transaction date formatted strictly as YYYY-MM-DD if clearly printed.",
                nullable = true
            ),
            "detectedSource" to Schema.enumeration(
                values = listOf("bill", "pump_display", "odometer", "unknown"),
                description = "Classification of what the photograph shows."
            )
        ),
        optionalProperties = listOf(
            "odometer",
            "fuelAdded",
            "pricePaid",
            "stationNotes",
            "receiptDateIso"
        )
    )

    private val model: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = OCR_MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ocrSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun scanFuelImage(
        bitmap: Bitmap,
        profile: VehicleProfile
    ): Result<FuelOcrExtraction> {
        val prompt = content {
            image(bitmap)
            text(buildPrompt(profile))
        }
        return try {
            val rawJson = withTimeout(OCR_TIMEOUT_MS) {
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                Result.failure(IllegalStateException("Scanner returned an empty response."))
            } else {
                FuelOcrParser.parseJson(rawJson)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Fuel OCR request timed out after ${OCR_TIMEOUT_MS}ms", e)
            Result.failure(IllegalStateException("Scanning timed out. Please retake a clear photo and try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fuel OCR request failed", e)
            Result.failure(e)
        }
    }

    private fun buildPrompt(profile: VehicleProfile): String {
        return """
            Read this photograph for a vehicle fuel logbook.
            The photo may be:
            1) A fuel receipt or printed bill
            2) A petrol/diesel pump dispenser LCD screen
            3) A car dashboard odometer cluster

            User's preferred units:
            - Distance unit: ${profile.distanceUnit.shortLabel}
            - Fuel volume unit: ${profile.fuelUnit.shortLabel}
            - Currency symbol: ${profile.currencySymbol}

            Rules:
            - Extract ONLY values that are clearly visible in the image. Return null for any field not present. Never guess or fabricate numbers.
            - For a petrol pump LCD screen, distinguish total sale price (pricePaid) from dispensed fuel volume (fuelAdded) and ignore per-unit rate.
            - For an odometer dashboard, extract the main cumulative odometer reading (odometer) and ignore Trip A/B counters, speed, clock, or range-to-empty.
            - For a fuel bill, extract total amount (pricePaid), volume (fuelAdded), station name/location (stationNotes), and date in YYYY-MM-DD (receiptDateIso) if visible.
            - Set detectedSource to "bill", "pump_display", "odometer", or "unknown".
        """.trimIndent()
    }
}
