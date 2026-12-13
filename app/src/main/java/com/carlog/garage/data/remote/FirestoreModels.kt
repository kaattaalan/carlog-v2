package com.carlog.garage.data.remote

import androidx.annotation.Keep
import com.carlog.garage.domain.model.DistanceUnit
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.FuelUnit
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.MaintenanceTaskType
import com.carlog.garage.domain.model.RepeatTimeUnit
import com.carlog.garage.domain.model.VehicleProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FuelLogRemoteDoc(
    @DocumentId val id: String = "",
    val legacyId: Long = 0L,
    val odometer: Double = 0.0,
    val fuelAdded: Double = 0.0,
    val pricePaid: Double = 0.0,
    val loggedAtMillis: Long = 0L,
    val notes: String = "",
    val fullTank: Boolean = true,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): FuelEntry = FuelEntry(
        recordKey = id,
        legacyId = legacyId,
        odometer = odometer,
        fuelAdded = fuelAdded,
        pricePaid = pricePaid,
        loggedAtMillis = loggedAtMillis,
        notes = notes,
        fullTank = fullTank,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun toCreateMap(entry: FuelEntry): Map<String, Any> = mapOf(
            "legacyId" to entry.legacyId.coerceAtLeast(0L),
            "odometer" to entry.odometer.coerceIn(0.0, 10_000_000.0),
            "fuelAdded" to entry.fuelAdded.coerceIn(0.001, 10_000.0),
            "pricePaid" to entry.pricePaid.coerceIn(0.0, 10_000_000.0),
            "loggedAtMillis" to entry.loggedAtMillis.coerceAtLeast(1L),
            "notes" to entry.notes.take(500),
            "fullTank" to entry.fullTank,
            "updatedAtMillis" to entry.updatedAtMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(entry: FuelEntry): Map<String, Any> = mapOf(
            "legacyId" to entry.legacyId.coerceAtLeast(0L),
            "odometer" to entry.odometer.coerceIn(0.0, 10_000_000.0),
            "fuelAdded" to entry.fuelAdded.coerceIn(0.001, 10_000.0),
            "pricePaid" to entry.pricePaid.coerceIn(0.0, 10_000_000.0),
            "loggedAtMillis" to entry.loggedAtMillis.coerceAtLeast(1L),
            "notes" to entry.notes.take(500),
            "fullTank" to entry.fullTank,
            "updatedAtMillis" to entry.updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class ExpenseRemoteDoc(
    @DocumentId val id: String = "",
    val legacyId: Long = 0L,
    val amount: Double = 0.0,
    val category: String = "Other",
    val notes: String = "",
    val loggedAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): ExpenseEntry = ExpenseEntry(
        recordKey = id,
        legacyId = legacyId,
        amount = amount,
        category = category.ifBlank { "Other" },
        notes = notes,
        loggedAtMillis = loggedAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun toCreateMap(entry: ExpenseEntry): Map<String, Any> = mapOf(
            "legacyId" to entry.legacyId.coerceAtLeast(0L),
            "amount" to entry.amount.coerceIn(0.01, 100_000_000.0),
            "category" to entry.category.ifBlank { "Other" }.take(60),
            "notes" to entry.notes.take(500),
            "loggedAtMillis" to entry.loggedAtMillis.coerceAtLeast(1L),
            "updatedAtMillis" to entry.updatedAtMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(entry: ExpenseEntry): Map<String, Any> = mapOf(
            "legacyId" to entry.legacyId.coerceAtLeast(0L),
            "amount" to entry.amount.coerceIn(0.01, 100_000_000.0),
            "category" to entry.category.ifBlank { "Other" }.take(60),
            "notes" to entry.notes.take(500),
            "loggedAtMillis" to entry.loggedAtMillis.coerceAtLeast(1L),
            "updatedAtMillis" to entry.updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class MaintenanceRemoteDoc(
    @DocumentId val id: String = "",
    val legacyId: Long = 0L,
    val title: String = "",
    val taskType: String = "distance",
    val completed: Boolean = false,
    val notes: String = "",
    val loggedAtMillis: Long = 0L,
    val dueOdometer: Double? = null,
    val repeatDistance: Double? = null,
    val startDate: String? = null,
    val repeatInterval: Int? = null,
    val repeatUnit: String? = null,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): MaintenanceSchedule = MaintenanceSchedule(
        recordKey = id,
        legacyId = legacyId,
        title = title,
        taskType = MaintenanceTaskType.fromSerialized(taskType),
        completed = completed,
        notes = notes,
        loggedAtMillis = loggedAtMillis,
        dueOdometer = dueOdometer,
        repeatDistance = repeatDistance,
        startDate = startDate,
        repeatInterval = repeatInterval,
        repeatUnit = repeatUnit?.let { RepeatTimeUnit.fromSerialized(it) },
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun toCreateMap(schedule: MaintenanceSchedule): Map<String, Any> {
            val raw = linkedMapOf<String, Any?>(
                "legacyId" to schedule.legacyId.coerceAtLeast(0L),
                "title" to schedule.title.trim().ifBlank { "Maintenance" }.take(120),
                "taskType" to schedule.taskType.serializedValue,
                "completed" to schedule.completed,
                "notes" to schedule.notes.take(500),
                "loggedAtMillis" to schedule.loggedAtMillis.coerceAtLeast(1L),
                "dueOdometer" to if (schedule.taskType == MaintenanceTaskType.DISTANCE) {
                    schedule.dueOdometer?.coerceIn(0.0, 10_000_000.0)
                } else null,
                "repeatDistance" to if (schedule.taskType == MaintenanceTaskType.DISTANCE) {
                    schedule.repeatDistance?.coerceIn(0.0, 1_000_000.0)
                } else null,
                "startDate" to if (schedule.taskType == MaintenanceTaskType.TIME) {
                    schedule.startDate?.take(20)
                } else null,
                "repeatInterval" to if (schedule.taskType == MaintenanceTaskType.TIME) {
                    schedule.repeatInterval?.coerceIn(0, 1000)
                } else null,
                "repeatUnit" to if (schedule.taskType == MaintenanceTaskType.TIME) {
                    schedule.repeatUnit?.serializedValue
                } else null,
                "updatedAtMillis" to schedule.updatedAtMillis.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            return raw.filterValues { it != null } as Map<String, Any>
        }

        fun toUpdateMap(schedule: MaintenanceSchedule): Map<String, Any> {
            val raw = linkedMapOf<String, Any?>(
                "legacyId" to schedule.legacyId.coerceAtLeast(0L),
                "title" to schedule.title.trim().ifBlank { "Maintenance" }.take(120),
                "taskType" to schedule.taskType.serializedValue,
                "completed" to schedule.completed,
                "notes" to schedule.notes.take(500),
                "loggedAtMillis" to schedule.loggedAtMillis.coerceAtLeast(1L),
                "dueOdometer" to if (schedule.taskType == MaintenanceTaskType.DISTANCE) {
                    schedule.dueOdometer?.coerceIn(0.0, 10_000_000.0)
                } else null,
                "repeatDistance" to if (schedule.taskType == MaintenanceTaskType.DISTANCE) {
                    schedule.repeatDistance?.coerceIn(0.0, 1_000_000.0)
                } else null,
                "startDate" to if (schedule.taskType == MaintenanceTaskType.TIME) {
                    schedule.startDate?.take(20)
                } else null,
                "repeatInterval" to if (schedule.taskType == MaintenanceTaskType.TIME) {
                    schedule.repeatInterval?.coerceIn(0, 1000)
                } else null,
                "repeatUnit" to if (schedule.taskType == MaintenanceTaskType.TIME) {
                    schedule.repeatUnit?.serializedValue
                } else null,
                "updatedAtMillis" to schedule.updatedAtMillis.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            return raw.mapValues { (_, value) -> value ?: FieldValue.delete() }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class VehiclePreferencesRemoteDoc(
    @DocumentId val id: String = "",
    val vehicleName: String = "My Car",
    val currencySymbol: String = "₹",
    val distanceUnit: String = "km",
    val fuelUnit: String = "liters",
    val autoSyncEnabled: Boolean = false,
    val syncEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(localNotificationsEnabled: Boolean): VehicleProfile = VehicleProfile(
        vehicleName = vehicleName.ifBlank { "My Car" },
        currencySymbol = currencySymbol.ifBlank { "₹" },
        distanceUnit = DistanceUnit.fromSerialized(distanceUnit),
        fuelUnit = FuelUnit.fromSerialized(fuelUnit),
        autoSyncEnabled = autoSyncEnabled,
        syncEmail = syncEmail,
        notificationsEnabled = localNotificationsEnabled,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun toCreateMap(profile: VehicleProfile): Map<String, Any> = mapOf(
            "vehicleName" to profile.vehicleName.take(80),
            "currencySymbol" to profile.currencySymbol.ifBlank { "₹" }.take(8),
            "distanceUnit" to profile.distanceUnit.serializedValue,
            "fuelUnit" to profile.fuelUnit.serializedValue,
            "autoSyncEnabled" to profile.autoSyncEnabled,
            "syncEmail" to profile.syncEmail.take(160),
            "updatedAtMillis" to profile.updatedAtMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(profile: VehicleProfile): Map<String, Any> = mapOf(
            "vehicleName" to profile.vehicleName.take(80),
            "currencySymbol" to profile.currencySymbol.ifBlank { "₹" }.take(8),
            "distanceUnit" to profile.distanceUnit.serializedValue,
            "fuelUnit" to profile.fuelUnit.serializedValue,
            "autoSyncEnabled" to profile.autoSyncEnabled,
            "syncEmail" to profile.syncEmail.take(160),
            "updatedAtMillis" to profile.updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
