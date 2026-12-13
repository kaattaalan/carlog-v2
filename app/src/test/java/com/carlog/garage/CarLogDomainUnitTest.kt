package com.carlog.garage

import com.carlog.garage.data.backup.BackupJsonCodec
import com.carlog.garage.data.remote.FuelFormDraft
import com.carlog.garage.data.remote.FuelOcrExtraction
import com.carlog.garage.data.remote.FuelOcrParser
import com.carlog.garage.data.remote.OcrSourceType
import com.carlog.garage.domain.analytics.MaintenanceEvaluator
import com.carlog.garage.domain.analytics.ReminderUrgency
import com.carlog.garage.domain.analytics.TelemetryCalculator
import com.carlog.garage.domain.model.DistanceUnit
import com.carlog.garage.domain.model.FuelUnit
import com.carlog.garage.domain.model.MaintenanceTaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarLogDomainUnitTest {

    private val sampleBackupJson = """
        {
          "fuelLogs": [
            { "odometer": 62306, "pricePaid": 3617, "timestamp": 1783021797950, "notes": "Jio Pazhanthottam", "fuelAdded": 35.3, "id": 30 },
            { "odometer": 62868, "pricePaid": 3565.28, "timestamp": 1783239814571, "notes": "Jio pulinchode", "fuelAdded": 34.79, "id": 31 },
            { "odometer": 63399, "pricePaid": 513.12, "timestamp": 1784172718422, "notes": "Partial fill", "fuelAdded": 5, "id": 32 },
            { "odometer": 63419, "pricePaid": 3314.2, "timestamp": 1784210114936, "notes": "Full tank again", "fuelAdded": 32.34, "id": 33 },
            { "odometer": 70714, "pricePaid": 3850.02, "timestamp": 1795545000000, "notes": "Pazham", "fuelAdded": 36.5, "id": 50 }
          ],
          "expenses": [
            { "amount": 130, "notes": "Puc", "category": "Other", "timestamp": 1783198198046, "id": 5 },
            { "amount": 4307, "notes": "Alignment", "category": "Repair", "timestamp": 1784709425759, "id": 6 }
          ],
          "maintenance": [
            { "completed": false, "dueOdometer": 70000, "notes": "", "title": "Periodic Service", "timestamp": 1783196794235, "taskType": "distance", "repeatDistance": 10000, "id": 7 },
            { "completed": false, "title": "Insurance", "notes": "", "timestamp": 1783196880190, "taskType": "time", "repeatUnit": "years", "repeatInterval": 1, "startDate": "2026-11-20", "id": 8 }
          ],
          "preferences": {
            "carlog_name": "i20",
            "carlog_currency": "₹",
            "carlog_dist_unit": "km",
            "carlog_fuel_unit": "liters",
            "carlog_auto_sync": false,
            "carlog_sync_id": "driver@carlog.app"
          }
        }
    """.trimIndent()

    @Test
    fun backupCodec_roundTripsSchemaAndInfersPartialFill() {
        val codec = BackupJsonCodec()
        val parsed = codec.parse(sampleBackupJson).getOrThrow()

        assertEquals(5, parsed.fuelLogs.size)
        assertEquals(2, parsed.expenses.size)
        assertEquals(2, parsed.maintenance.size)
        assertEquals("i20", parsed.profile?.vehicleName)
        assertEquals("₹", parsed.profile?.currencySymbol)
        assertEquals(DistanceUnit.KM, parsed.profile?.distanceUnit)
        assertEquals(FuelUnit.LITERS, parsed.profile?.fuelUnit)

        val partialFill = parsed.fuelLogs.first { it.legacyId == 32L }
        assertFalse(partialFill.fullTank)

        val fullAgain = parsed.fuelLogs.first { it.legacyId == 33L }
        assertTrue(fullAgain.fullTank)

        val reExported = codec.serialize(parsed)
        val reParsed = codec.parse(reExported).getOrThrow()
        assertEquals(parsed.fuelLogs.size, reParsed.fuelLogs.size)
        assertEquals(parsed.expenses.size, reParsed.expenses.size)
        assertEquals(parsed.maintenance.size, reParsed.maintenance.size)
    }

    @Test
    fun telemetryCalculator_rollsPartialFillsIntoNextFullTank() {
        val codec = BackupJsonCodec()
        val parsed = codec.parse(sampleBackupJson).getOrThrow()
        val metrics = TelemetryCalculator.computeFuelMetrics(parsed.fuelLogs)

        val partialMetric = metrics.first { it.entry.legacyId == 32L }
        assertEquals(null, partialMetric.efficiency)

        val fullAgainMetric = metrics.first { it.entry.legacyId == 33L }
        assertNotNull(fullAgainMetric.efficiency)
        assertEquals(1, fullAgainMetric.includedPartialFillCount)
        // (63419 - 62868) / (5 + 32.34) = 551 / 37.34 ~= 14.756 km/L
        assertEquals(14.76, fullAgainMetric.efficiency!!, 0.05)
    }

    @Test
    fun maintenanceEvaluator_detectsOverdueDistanceAndRollsForward() {
        val codec = BackupJsonCodec()
        val parsed = codec.parse(sampleBackupJson).getOrThrow()
        val serviceTask = parsed.maintenance.first { it.taskType == MaintenanceTaskType.DISTANCE }

        val evaluated = MaintenanceEvaluator.evaluate(
            schedule = serviceTask,
            currentOdometer = 70714.0,
            distanceUnit = DistanceUnit.KM
        )
        assertEquals(ReminderUrgency.OVERDUE, evaluated.urgency)
        assertEquals(-714.0, evaluated.remainingDistance!!, 0.01)

        val rolled = MaintenanceEvaluator.rollForwardSchedule(serviceTask, currentOdometer = 70714.0)
        assertEquals(80714.0, rolled.dueOdometer!!, 0.01)
        assertFalse(rolled.completed)
    }

    @Test
    fun fuelOcrParser_parsesBillPumpAndOdometerJson() {
        val billJson = """
            {
              "odometer": null,
              "fuelAdded": 34.79,
              "pricePaid": 3565.28,
              "stationNotes": "IndianOil Edappally",
              "receiptDateIso": "2026-10-14",
              "detectedSource": "bill"
            }
        """.trimIndent()
        val parsedBill = FuelOcrParser.parseJson(billJson).getOrThrow()
        assertNull(parsedBill.odometer)
        assertEquals(34.79, parsedBill.fuelAdded!!, 0.001)
        assertEquals(3565.28, parsedBill.pricePaid!!, 0.001)
        assertEquals("IndianOil Edappally", parsedBill.stationNotes)
        assertEquals("2026-10-14", parsedBill.receiptDateIso)
        assertEquals(OcrSourceType.BILL, parsedBill.detectedSource)
        assertTrue(parsedBill.hasAnyValue)

        val odoJson = """
            {
              "odometer": 71240,
              "fuelAdded": null,
              "pricePaid": null,
              "stationNotes": null,
              "receiptDateIso": null,
              "detectedSource": "odometer"
            }
        """.trimIndent()
        val parsedOdo = FuelOcrParser.parseJson(odoJson).getOrThrow()
        assertEquals(71240.0, parsedOdo.odometer!!, 0.001)
        assertNull(parsedOdo.fuelAdded)
        assertEquals(OcrSourceType.ODOMETER, parsedOdo.detectedSource)
    }

    @Test
    fun fuelOcrParser_multiScanFillsEmptyFieldsAndPreservesExistingValues() {
        val initialMillis = 1_760_000_000_000L
        val emptyDraft = FuelFormDraft(
            odometerText = "",
            fuelText = "",
            priceText = "",
            notesText = "",
            loggedAtMillis = initialMillis,
            dateCustomizedByUser = false
        )

        // Scan 1: Dashboard odometer photo
        val odoScan = FuelOcrExtraction(
            odometer = 71240.0,
            detectedSource = OcrSourceType.ODOMETER
        )
        val afterFirstScan = FuelOcrParser.mergeIntoDraft(emptyDraft, odoScan)
        assertEquals("71240", afterFirstScan.updatedDraft.odometerText)
        assertEquals("", afterFirstScan.updatedDraft.fuelText)
        assertEquals(listOf("Odometer"), afterFirstScan.filledFieldLabels)
        assertTrue(afterFirstScan.preservedFieldLabels.isEmpty())

        // Scan 2: Petrol pump / bill photo with different odometer and full fuel/price/station/date
        val pumpScan = FuelOcrExtraction(
            odometer = 99999.0,
            fuelAdded = 35.5,
            pricePaid = 3720.45,
            stationNotes = "Jio-bp Highway",
            receiptDateIso = "2026-10-14",
            detectedSource = OcrSourceType.BILL
        )
        val afterSecondScan = FuelOcrParser.mergeIntoDraft(afterFirstScan.updatedDraft, pumpScan)
        assertEquals("71240", afterSecondScan.updatedDraft.odometerText)
        assertEquals("35.5", afterSecondScan.updatedDraft.fuelText)
        assertEquals("3720.45", afterSecondScan.updatedDraft.priceText)
        assertEquals("Jio-bp Highway", afterSecondScan.updatedDraft.notesText)
        assertEquals(
            MaintenanceEvaluator.parseIsoDateToStartOfDay("2026-10-14"),
            afterSecondScan.updatedDraft.loggedAtMillis
        )
        assertEquals(listOf("Fuel", "Total", "Station", "Date"), afterSecondScan.filledFieldLabels)
        assertEquals(listOf("Odometer"), afterSecondScan.preservedFieldLabels)

        // Scan 3: Custom date chosen by user must be preserved
        val customDateDraft = afterSecondScan.updatedDraft.copy(
            loggedAtMillis = initialMillis,
            dateCustomizedByUser = true
        )
        val afterCustomDateScan = FuelOcrParser.mergeIntoDraft(
            customDateDraft,
            FuelOcrExtraction(receiptDateIso = "2026-11-01", detectedSource = OcrSourceType.BILL)
        )
        assertEquals(initialMillis, afterCustomDateScan.updatedDraft.loggedAtMillis)
        assertTrue(afterCustomDateScan.filledFieldLabels.isEmpty())
        assertEquals(listOf("Date"), afterCustomDateScan.preservedFieldLabels)
    }

    @Test
    fun fuelOcrParser_detectsCompletionAndDefaultsToSystemTimeWhenNoDateScanned() {
        val systemNowMillis = 1_765_432_100_000L
        val startDraft = FuelFormDraft(loggedAtMillis = systemNowMillis)
        assertFalse(startDraft.hasAllRequiredFields)
        assertNull(FuelOcrParser.buildFuelEntryOrNull(startDraft, nowMillis = systemNowMillis))

        // Photo 1: Pump LCD (fuel + price, no odometer, no date)
        val afterPump = FuelOcrParser.mergeIntoDraft(
            startDraft,
            FuelOcrExtraction(
                fuelAdded = 32.4,
                pricePaid = 3420.5,
                detectedSource = OcrSourceType.PUMP_DISPLAY
            )
        ).updatedDraft
        assertFalse(afterPump.hasAllRequiredFields)
        assertEquals(systemNowMillis, afterPump.loggedAtMillis)

        // Photo 2: Odometer (odometer only, no date) -> now complete, ready for auto-close & auto-submit
        val afterOdo = FuelOcrParser.mergeIntoDraft(
            afterPump,
            FuelOcrExtraction(
                odometer = 71890.0,
                detectedSource = OcrSourceType.ODOMETER
            )
        ).updatedDraft
        assertTrue(afterOdo.hasAllRequiredFields)

        val autoEntry = FuelOcrParser.buildFuelEntryOrNull(afterOdo, nowMillis = systemNowMillis)
        assertNotNull(autoEntry)
        assertEquals(71890.0, autoEntry!!.odometer, 0.001)
        assertEquals(32.4, autoEntry.fuelAdded, 0.001)
        assertEquals(3420.5, autoEntry.pricePaid, 0.001)
        assertEquals(systemNowMillis, autoEntry.loggedAtMillis)
        assertTrue(autoEntry.fullTank)
    }
}
