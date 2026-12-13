package com.carlog.garage.data.backup

import com.carlog.garage.domain.analytics.TelemetryCalculator
import com.carlog.garage.domain.model.BackupPayload
import com.carlog.garage.domain.model.DistanceUnit
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.FuelUnit
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.MaintenanceTaskType
import com.carlog.garage.domain.model.RepeatTimeUnit
import com.carlog.garage.domain.model.VehicleProfile
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class BackupDocumentDto(
    @Json(name = "fuelLogs") val fuelLogs: List<FuelLogBackupDto> = emptyList(),
    @Json(name = "expenses") val expenses: List<ExpenseBackupDto> = emptyList(),
    @Json(name = "maintenance") val maintenance: List<MaintenanceBackupDto> = emptyList(),
    @Json(name = "preferences") val preferences: PreferencesBackupDto? = null
)

@JsonClass(generateAdapter = true)
data class FuelLogBackupDto(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "odometer") val odometer: Double? = null,
    @Json(name = "fuelAdded") val fuelAdded: Double? = null,
    @Json(name = "pricePaid") val pricePaid: Double? = null,
    @Json(name = "timestamp") val timestamp: Long? = null,
    @Json(name = "notes") val notes: String? = null
)

@JsonClass(generateAdapter = true)
data class ExpenseBackupDto(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "amount") val amount: Double? = null,
    @Json(name = "category") val category: String? = null,
    @Json(name = "notes") val notes: String? = null,
    @Json(name = "timestamp") val timestamp: Long? = null
)

@JsonClass(generateAdapter = true)
data class MaintenanceBackupDto(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "taskType") val taskType: String? = null,
    @Json(name = "completed") val completed: Boolean? = null,
    @Json(name = "notes") val notes: String? = null,
    @Json(name = "timestamp") val timestamp: Long? = null,
    @Json(name = "dueOdometer") val dueOdometer: Double? = null,
    @Json(name = "repeatDistance") val repeatDistance: Double? = null,
    @Json(name = "startDate") val startDate: String? = null,
    @Json(name = "repeatInterval") val repeatInterval: Int? = null,
    @Json(name = "repeatUnit") val repeatUnit: String? = null
)

@JsonClass(generateAdapter = true)
data class PreferencesBackupDto(
    @Json(name = "carlog_name") val carlogName: String? = null,
    @Json(name = "carlog_currency") val carlogCurrency: String? = null,
    @Json(name = "carlog_dist_unit") val carlogDistUnit: String? = null,
    @Json(name = "carlog_fuel_unit") val carlogFuelUnit: String? = null,
    @Json(name = "carlog_auto_sync") val carlogAutoSync: Boolean? = null,
    @Json(name = "carlog_sync_id") val carlogSyncId: String? = null
)

class BackupJsonCodec {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupDocumentDto::class.java).indent("  ")

    fun parse(jsonText: String): Result<BackupPayload> {
        return runCatching {
            val trimmed = jsonText.trim()
            require(trimmed.startsWith("{")) { "Selected file is not a valid JSON object." }

            val document = adapter.fromJson(trimmed)
                ?: throw IllegalArgumentException("Backup JSON could not be decoded.")

            val now = System.currentTimeMillis()
            val rawFuelLogs = document.fuelLogs.mapIndexedNotNull { index, dto ->
                val odo = dto.odometer ?: return@mapIndexedNotNull null
                val fuel = dto.fuelAdded ?: return@mapIndexedNotNull null
                if (fuel <= 0.0 || odo < 0.0) return@mapIndexedNotNull null
                val legacyId = dto.id ?: (index + 1L)
                val ts = dto.timestamp?.takeIf { it > 0L } ?: now
                FuelEntry(
                    recordKey = "fuel_${legacyId}_$ts",
                    legacyId = legacyId,
                    odometer = odo,
                    fuelAdded = fuel,
                    pricePaid = (dto.pricePaid ?: 0.0).coerceAtLeast(0.0),
                    loggedAtMillis = ts,
                    notes = dto.notes.orEmpty().trim().take(500),
                    fullTank = true,
                    updatedAtMillis = now
                )
            }
            val inferredFuelLogs = TelemetryCalculator.inferFullTankFlags(rawFuelLogs)

            val expenses = document.expenses.mapIndexedNotNull { index, dto ->
                val amount = dto.amount ?: return@mapIndexedNotNull null
                if (amount <= 0.0) return@mapIndexedNotNull null
                val legacyId = dto.id ?: (index + 1L)
                val ts = dto.timestamp?.takeIf { it > 0L } ?: now
                ExpenseEntry(
                    recordKey = "exp_${legacyId}_$ts",
                    legacyId = legacyId,
                    amount = amount,
                    category = dto.category.orEmpty().ifBlank { "Other" }.take(60),
                    notes = dto.notes.orEmpty().trim().take(500),
                    loggedAtMillis = ts,
                    updatedAtMillis = now
                )
            }

            val maintenance = document.maintenance.mapIndexedNotNull { index, dto ->
                val title = dto.title?.trim().orEmpty()
                if (title.isEmpty()) return@mapIndexedNotNull null
                val legacyId = dto.id ?: (index + 1L)
                val ts = dto.timestamp?.takeIf { it > 0L } ?: now
                val taskType = MaintenanceTaskType.fromSerialized(dto.taskType)
                MaintenanceSchedule(
                    recordKey = "maint_${legacyId}_$ts",
                    legacyId = legacyId,
                    title = title.take(120),
                    taskType = taskType,
                    completed = dto.completed ?: false,
                    notes = dto.notes.orEmpty().trim().take(500),
                    loggedAtMillis = ts,
                    dueOdometer = if (taskType == MaintenanceTaskType.DISTANCE) dto.dueOdometer else null,
                    repeatDistance = if (taskType == MaintenanceTaskType.DISTANCE) dto.repeatDistance else null,
                    startDate = if (taskType == MaintenanceTaskType.TIME) dto.startDate?.trim()?.take(20) else null,
                    repeatInterval = if (taskType == MaintenanceTaskType.TIME) dto.repeatInterval else null,
                    repeatUnit = if (taskType == MaintenanceTaskType.TIME) {
                        dto.repeatUnit?.let { RepeatTimeUnit.fromSerialized(it) }
                    } else null,
                    updatedAtMillis = now
                )
            }

            val profile = document.preferences?.let { prefs ->
                VehicleProfile(
                    vehicleName = prefs.carlogName.orEmpty().ifBlank { "My Car" }.take(80),
                    currencySymbol = prefs.carlogCurrency.orEmpty().ifBlank { "₹" }.take(8),
                    distanceUnit = DistanceUnit.fromSerialized(prefs.carlogDistUnit),
                    fuelUnit = FuelUnit.fromSerialized(prefs.carlogFuelUnit),
                    autoSyncEnabled = prefs.carlogAutoSync ?: false,
                    syncEmail = prefs.carlogSyncId.orEmpty().trim().take(160),
                    updatedAtMillis = now
                )
            }

            if (inferredFuelLogs.isEmpty() && expenses.isEmpty() && maintenance.isEmpty() && profile == null) {
                throw IllegalArgumentException("No CarLog records were found in the selected JSON file.")
            }

            BackupPayload(
                fuelLogs = inferredFuelLogs,
                expenses = expenses,
                maintenance = maintenance,
                profile = profile
            )
        }
    }

    fun serialize(payload: BackupPayload): String {
        val sortedFuel = payload.fuelLogs
            .sortedWith(compareBy<FuelEntry> { it.loggedAtMillis }.thenBy { it.odometer })
            .mapIndexed { index, entry ->
                FuelLogBackupDto(
                    id = if (entry.legacyId > 0L) entry.legacyId else (index + 1L),
                    odometer = entry.odometer,
                    fuelAdded = entry.fuelAdded,
                    pricePaid = entry.pricePaid,
                    timestamp = entry.loggedAtMillis,
                    notes = entry.notes
                )
            }

        val sortedExpenses = payload.expenses
            .sortedBy { it.loggedAtMillis }
            .mapIndexed { index, entry ->
                ExpenseBackupDto(
                    id = if (entry.legacyId > 0L) entry.legacyId else (index + 1L),
                    amount = entry.amount,
                    category = entry.category,
                    notes = entry.notes,
                    timestamp = entry.loggedAtMillis
                )
            }

        val sortedMaintenance = payload.maintenance
            .sortedBy { it.loggedAtMillis }
            .mapIndexed { index, task ->
                MaintenanceBackupDto(
                    id = if (task.legacyId > 0L) task.legacyId else (index + 1L),
                    title = task.title,
                    taskType = task.taskType.serializedValue,
                    completed = task.completed,
                    notes = task.notes,
                    timestamp = task.loggedAtMillis,
                    dueOdometer = if (task.taskType == MaintenanceTaskType.DISTANCE) task.dueOdometer else null,
                    repeatDistance = if (task.taskType == MaintenanceTaskType.DISTANCE) task.repeatDistance else null,
                    startDate = if (task.taskType == MaintenanceTaskType.TIME) task.startDate else null,
                    repeatInterval = if (task.taskType == MaintenanceTaskType.TIME) task.repeatInterval else null,
                    repeatUnit = if (task.taskType == MaintenanceTaskType.TIME) task.repeatUnit?.serializedValue else null
                )
            }

        val profileDto = payload.profile?.let { profile ->
            PreferencesBackupDto(
                carlogName = profile.vehicleName,
                carlogCurrency = profile.currencySymbol,
                carlogDistUnit = profile.distanceUnit.serializedValue,
                carlogFuelUnit = profile.fuelUnit.serializedValue,
                carlogAutoSync = profile.autoSyncEnabled,
                carlogSyncId = profile.syncEmail
            )
        }

        return adapter.toJson(
            BackupDocumentDto(
                fuelLogs = sortedFuel,
                expenses = sortedExpenses,
                maintenance = sortedMaintenance,
                preferences = profileDto
            )
        )
    }
}
