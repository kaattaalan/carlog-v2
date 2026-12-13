package com.carlog.garage.domain.analytics

import com.carlog.garage.domain.model.DistanceUnit
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.MaintenanceTaskType
import com.carlog.garage.domain.model.RepeatTimeUnit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ReminderUrgency {
    OVERDUE,
    DUE_SOON,
    UPCOMING,
    COMPLETED
}

data class EvaluatedMaintenance(
    val schedule: MaintenanceSchedule,
    val urgency: ReminderUrgency,
    val remainingDistance: Double? = null,
    val remainingDays: Int? = null,
    val progressFraction: Float = 0f,
    val statusLabel: String,
    val repeatSummary: String
)

object MaintenanceEvaluator {

    private const val ISO_DATE_PATTERN = "yyyy-MM-dd"
    private const val DUE_SOON_DISTANCE_KM = 1000.0
    private const val DUE_SOON_DISTANCE_MI = 600.0
    private const val DUE_SOON_DAYS = 30

    fun evaluateAll(
        schedules: List<MaintenanceSchedule>,
        currentOdometer: Double?,
        distanceUnit: DistanceUnit,
        nowMillis: Long = System.currentTimeMillis()
    ): List<EvaluatedMaintenance> {
        return schedules
            .map { evaluate(it, currentOdometer, distanceUnit, nowMillis) }
            .sortedWith(
                compareBy<EvaluatedMaintenance> { it.urgency.ordinal }
                    .thenBy { it.remainingDays ?: Int.MAX_VALUE }
                    .thenBy { it.remainingDistance ?: Double.MAX_VALUE }
            )
    }

    fun evaluate(
        schedule: MaintenanceSchedule,
        currentOdometer: Double?,
        distanceUnit: DistanceUnit,
        nowMillis: Long = System.currentTimeMillis()
    ): EvaluatedMaintenance {
        if (schedule.completed) {
            return EvaluatedMaintenance(
                schedule = schedule,
                urgency = ReminderUrgency.COMPLETED,
                progressFraction = 1f,
                statusLabel = "Completed",
                repeatSummary = buildRepeatSummary(schedule, distanceUnit)
            )
        }

        return when (schedule.taskType) {
            MaintenanceTaskType.DISTANCE -> evaluateDistanceTask(schedule, currentOdometer, distanceUnit)
            MaintenanceTaskType.TIME -> evaluateTimeTask(schedule, nowMillis, distanceUnit)
        }
    }

    private fun evaluateDistanceTask(
        schedule: MaintenanceSchedule,
        currentOdometer: Double?,
        distanceUnit: DistanceUnit
    ): EvaluatedMaintenance {
        val dueOdo = schedule.dueOdometer ?: 0.0
        val repeatDist = schedule.repeatDistance ?: 0.0
        val unit = distanceUnit.shortLabel
        val soonThreshold = if (distanceUnit == DistanceUnit.KM) DUE_SOON_DISTANCE_KM else DUE_SOON_DISTANCE_MI

        if (currentOdometer == null) {
            return EvaluatedMaintenance(
                schedule = schedule,
                urgency = ReminderUrgency.UPCOMING,
                remainingDistance = dueOdo,
                progressFraction = 0f,
                statusLabel = "Due at ${formatNumber(dueOdo)} $unit",
                repeatSummary = buildRepeatSummary(schedule, distanceUnit)
            )
        }

        val remaining = dueOdo - currentOdometer
        val progress = if (repeatDist > 0.0) {
            val cycleStart = dueOdo - repeatDist
            ((currentOdometer - cycleStart) / repeatDist).toFloat().coerceIn(0f, 1f)
        } else if (dueOdo > 0.0) {
            (currentOdometer / dueOdo).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val urgency = when {
            remaining <= 0.0 -> ReminderUrgency.OVERDUE
            remaining <= soonThreshold -> ReminderUrgency.DUE_SOON
            else -> ReminderUrgency.UPCOMING
        }

        val statusLabel = when {
            remaining < 0.0 -> "Overdue by ${formatNumber(abs(remaining))} $unit"
            remaining == 0.0 -> "Due now at ${formatNumber(dueOdo)} $unit"
            else -> "${formatNumber(remaining)} $unit remaining"
        }

        return EvaluatedMaintenance(
            schedule = schedule,
            urgency = urgency,
            remainingDistance = remaining,
            progressFraction = progress,
            statusLabel = statusLabel,
            repeatSummary = buildRepeatSummary(schedule, distanceUnit)
        )
    }

    private fun evaluateTimeTask(
        schedule: MaintenanceSchedule,
        nowMillis: Long,
        distanceUnit: DistanceUnit
    ): EvaluatedMaintenance {
        val targetMillis = parseIsoDateToStartOfDay(schedule.startDate)
        if (targetMillis == null) {
            return EvaluatedMaintenance(
                schedule = schedule,
                urgency = ReminderUrgency.UPCOMING,
                progressFraction = 0f,
                statusLabel = "No target date set",
                repeatSummary = buildRepeatSummary(schedule, distanceUnit)
            )
        }

        val todayStart = startOfDayMillis(nowMillis)
        val diffDays = TimeUnit.MILLISECONDS.toDays(targetMillis - todayStart).toInt()
        val intervalDays = estimateIntervalDays(schedule.repeatInterval, schedule.repeatUnit)
        val progress = if (intervalDays > 0) {
            val elapsed = intervalDays - diffDays
            (elapsed.toFloat() / intervalDays.toFloat()).coerceIn(0f, 1f)
        } else {
            if (diffDays <= 0) 1f else 0f
        }

        val urgency = when {
            diffDays < 0 -> ReminderUrgency.OVERDUE
            diffDays <= DUE_SOON_DAYS -> ReminderUrgency.DUE_SOON
            else -> ReminderUrgency.UPCOMING
        }

        val statusLabel = when {
            diffDays < 0 -> "Overdue by ${abs(diffDays)} ${if (abs(diffDays) == 1) "day" else "days"}"
            diffDays == 0 -> "Due today"
            diffDays == 1 -> "Due tomorrow"
            else -> "Due in $diffDays days"
        }

        return EvaluatedMaintenance(
            schedule = schedule,
            urgency = urgency,
            remainingDays = diffDays,
            progressFraction = progress,
            statusLabel = statusLabel,
            repeatSummary = buildRepeatSummary(schedule, distanceUnit)
        )
    }

    /**
     * Advances a recurring maintenance schedule to its next odometer or calendar milestone.
     */
    fun rollForwardSchedule(
        schedule: MaintenanceSchedule,
        currentOdometer: Double?,
        nowMillis: Long = System.currentTimeMillis()
    ): MaintenanceSchedule {
        return when (schedule.taskType) {
            MaintenanceTaskType.DISTANCE -> {
                val repeat = schedule.repeatDistance ?: 0.0
                if (repeat <= 0.0) {
                    schedule.copy(completed = true, updatedAtMillis = nowMillis)
                } else {
                    val baseOdo = maxOf(schedule.dueOdometer ?: 0.0, currentOdometer ?: 0.0)
                    schedule.copy(
                        dueOdometer = baseOdo + repeat,
                        completed = false,
                        updatedAtMillis = nowMillis
                    )
                }
            }

            MaintenanceTaskType.TIME -> {
                val interval = schedule.repeatInterval ?: 0
                val unit = schedule.repeatUnit
                if (interval <= 0 || unit == null) {
                    schedule.copy(completed = true, updatedAtMillis = nowMillis)
                } else {
                    val baseMillis = maxOf(
                        parseIsoDateToStartOfDay(schedule.startDate) ?: startOfDayMillis(nowMillis),
                        startOfDayMillis(nowMillis)
                    )
                    val nextIso = advanceIsoDate(baseMillis, interval, unit)
                    schedule.copy(
                        startDate = nextIso,
                        completed = false,
                        updatedAtMillis = nowMillis
                    )
                }
            }
        }
    }

    fun isRecurring(schedule: MaintenanceSchedule): Boolean {
        return when (schedule.taskType) {
            MaintenanceTaskType.DISTANCE -> (schedule.repeatDistance ?: 0.0) > 0.0
            MaintenanceTaskType.TIME -> (schedule.repeatInterval ?: 0) > 0 && schedule.repeatUnit != null
        }
    }

    fun formatIsoDate(millis: Long): String {
        val formatter = SimpleDateFormat(ISO_DATE_PATTERN, Locale.US)
        return formatter.format(millis)
    }

    fun parseIsoDateToStartOfDay(isoDate: String?): Long? {
        if (isoDate.isNullOrBlank()) return null
        return try {
            val formatter = SimpleDateFormat(ISO_DATE_PATTERN, Locale.US).apply {
                isLenient = false
            }
            val parsed = formatter.parse(isoDate.trim()) ?: return null
            startOfDayMillis(parsed.time)
        } catch (_: Exception) {
            null
        }
    }

    private fun advanceIsoDate(baseMillis: Long, interval: Int, unit: RepeatTimeUnit): String {
        val calendar = Calendar.getInstance().apply { timeInMillis = baseMillis }
        when (unit) {
            RepeatTimeUnit.DAYS -> calendar.add(Calendar.DAY_OF_YEAR, interval)
            RepeatTimeUnit.MONTHS -> calendar.add(Calendar.MONTH, interval)
            RepeatTimeUnit.YEARS -> calendar.add(Calendar.YEAR, interval)
        }
        return formatIsoDate(calendar.timeInMillis)
    }

    private fun startOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun estimateIntervalDays(interval: Int?, unit: RepeatTimeUnit?): Int {
        if (interval == null || interval <= 0 || unit == null) return 0
        return when (unit) {
            RepeatTimeUnit.DAYS -> interval
            RepeatTimeUnit.MONTHS -> interval * 30
            RepeatTimeUnit.YEARS -> interval * 365
        }
    }

    private fun buildRepeatSummary(schedule: MaintenanceSchedule, distanceUnit: DistanceUnit): String {
        return when (schedule.taskType) {
            MaintenanceTaskType.DISTANCE -> {
                val repeat = schedule.repeatDistance ?: 0.0
                if (repeat > 0.0) "Every ${formatNumber(repeat)} ${distanceUnit.shortLabel}"
                else "One-time mileage check"
            }

            MaintenanceTaskType.TIME -> {
                val interval = schedule.repeatInterval ?: 0
                val unit = schedule.repeatUnit
                if (interval > 0 && unit != null) {
                    val unitLabel = if (interval == 1) unit.singularLabel else unit.pluralLabel
                    "Every $interval $unitLabel"
                } else {
                    "One-time date reminder"
                }
            }
        }
    }

    private fun formatNumber(value: Double): String {
        return String.format(Locale.getDefault(), "%,d", value.roundToInt())
    }
}
