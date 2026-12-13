package com.carlog.garage.domain.model

import java.util.UUID

enum class MaintenanceTaskType(val serializedValue: String) {
    DISTANCE("distance"),
    TIME("time");

    companion object {
        fun fromSerialized(value: String?): MaintenanceTaskType {
            return entries.firstOrNull { it.serializedValue.equals(value, ignoreCase = true) }
                ?: DISTANCE
        }
    }
}

enum class RepeatTimeUnit(val serializedValue: String, val singularLabel: String, val pluralLabel: String) {
    DAYS("days", "day", "days"),
    MONTHS("months", "month", "months"),
    YEARS("years", "year", "years");

    companion object {
        fun fromSerialized(value: String?): RepeatTimeUnit {
            return entries.firstOrNull { it.serializedValue.equals(value, ignoreCase = true) }
                ?: YEARS
        }
    }
}

enum class DistanceUnit(val serializedValue: String, val shortLabel: String) {
    KM("km", "km"),
    MI("mi", "mi");

    companion object {
        fun fromSerialized(value: String?): DistanceUnit {
            return entries.firstOrNull { it.serializedValue.equals(value, ignoreCase = true) } ?: KM
        }
    }
}

enum class FuelUnit(val serializedValue: String, val shortLabel: String) {
    LITERS("liters", "L"),
    GALLONS("gallons", "gal");

    companion object {
        fun fromSerialized(value: String?): FuelUnit {
            return entries.firstOrNull { it.serializedValue.equals(value, ignoreCase = true) }
                ?: LITERS
        }
    }
}

enum class ExpenseCategoryPreset(val label: String) {
    REPAIR("Repair"),
    SERVICE("Service"),
    INSURANCE("Insurance"),
    PUC_TAX("PUC / Tax"),
    WASH("Wash"),
    TOLL("Toll"),
    PARKING("Parking"),
    ACCESSORIES("Accessories"),
    OTHER("Other");

    companion object {
        val allLabels: List<String> = entries.map { it.label }
    }
}

data class FuelEntry(
    val recordKey: String = "fuel_${UUID.randomUUID().toString().replace("-", "").take(16)}",
    val legacyId: Long = 0L,
    val odometer: Double,
    val fuelAdded: Double,
    val pricePaid: Double,
    val loggedAtMillis: Long,
    val notes: String = "",
    val fullTank: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ExpenseEntry(
    val recordKey: String = "exp_${UUID.randomUUID().toString().replace("-", "").take(16)}",
    val legacyId: Long = 0L,
    val amount: Double,
    val category: String,
    val notes: String = "",
    val loggedAtMillis: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class MaintenanceSchedule(
    val recordKey: String = "maint_${UUID.randomUUID().toString().replace("-", "").take(16)}",
    val legacyId: Long = 0L,
    val title: String,
    val taskType: MaintenanceTaskType,
    val completed: Boolean = false,
    val notes: String = "",
    val loggedAtMillis: Long = System.currentTimeMillis(),
    val dueOdometer: Double? = null,
    val repeatDistance: Double? = null,
    val startDate: String? = null,
    val repeatInterval: Int? = null,
    val repeatUnit: RepeatTimeUnit? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class VehicleProfile(
    val vehicleName: String = "My Car",
    val currencySymbol: String = "₹",
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val fuelUnit: FuelUnit = FuelUnit.LITERS,
    val autoSyncEnabled: Boolean = false,
    val syncEmail: String = "",
    val notificationsEnabled: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class BackupPayload(
    val fuelLogs: List<FuelEntry>,
    val expenses: List<ExpenseEntry>,
    val maintenance: List<MaintenanceSchedule>,
    val profile: VehicleProfile?
)

enum class ImportMode {
    REPLACE,
    MERGE
}

enum class SyncResolutionStrategy {
    MERGE_BOTH,
    PUSH_LOCAL_TO_CLOUD,
    PULL_CLOUD_TO_LOCAL
}

data class SyncConflictSummary(
    val localFuelCount: Int,
    val localExpenseCount: Int,
    val localMaintenanceCount: Int,
    val cloudFuelCount: Int,
    val cloudExpenseCount: Int,
    val cloudMaintenanceCount: Int
)

data class CloudAccountState(
    val signedInUid: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val syncing: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
    val syncError: String? = null
) {
    val isSignedIn: Boolean get() = !signedInUid.isNullOrBlank()
}
