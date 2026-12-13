package com.carlog.garage.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.carlog.garage.domain.model.DistanceUnit
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.FuelUnit
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.MaintenanceTaskType
import com.carlog.garage.domain.model.RepeatTimeUnit
import com.carlog.garage.domain.model.VehicleProfile

@Entity(tableName = "fuel_logs")
data class FuelLogEntity(
    @PrimaryKey val recordKey: String,
    val legacyId: Long,
    val odometer: Double,
    val fuelAdded: Double,
    val pricePaid: Double,
    val loggedAtMillis: Long,
    val notes: String,
    val fullTank: Boolean,
    val updatedAtMillis: Long
) {
    fun toDomain(): FuelEntry = FuelEntry(
        recordKey = recordKey,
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
        fun fromDomain(entry: FuelEntry): FuelLogEntity = FuelLogEntity(
            recordKey = entry.recordKey,
            legacyId = entry.legacyId,
            odometer = entry.odometer,
            fuelAdded = entry.fuelAdded,
            pricePaid = entry.pricePaid,
            loggedAtMillis = entry.loggedAtMillis,
            notes = entry.notes,
            fullTank = entry.fullTank,
            updatedAtMillis = entry.updatedAtMillis
        )
    }
}

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val recordKey: String,
    val legacyId: Long,
    val amount: Double,
    val category: String,
    val notes: String,
    val loggedAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): ExpenseEntry = ExpenseEntry(
        recordKey = recordKey,
        legacyId = legacyId,
        amount = amount,
        category = category,
        notes = notes,
        loggedAtMillis = loggedAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(entry: ExpenseEntry): ExpenseEntity = ExpenseEntity(
            recordKey = entry.recordKey,
            legacyId = entry.legacyId,
            amount = entry.amount,
            category = entry.category,
            notes = entry.notes,
            loggedAtMillis = entry.loggedAtMillis,
            updatedAtMillis = entry.updatedAtMillis
        )
    }
}

@Entity(tableName = "maintenance_tasks")
data class MaintenanceEntity(
    @PrimaryKey val recordKey: String,
    val legacyId: Long,
    val title: String,
    val taskType: String,
    val completed: Boolean,
    val notes: String,
    val loggedAtMillis: Long,
    val dueOdometer: Double?,
    val repeatDistance: Double?,
    val startDate: String?,
    val repeatInterval: Int?,
    val repeatUnit: String?,
    val updatedAtMillis: Long
) {
    fun toDomain(): MaintenanceSchedule = MaintenanceSchedule(
        recordKey = recordKey,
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
        fun fromDomain(schedule: MaintenanceSchedule): MaintenanceEntity = MaintenanceEntity(
            recordKey = schedule.recordKey,
            legacyId = schedule.legacyId,
            title = schedule.title,
            taskType = schedule.taskType.serializedValue,
            completed = schedule.completed,
            notes = schedule.notes,
            loggedAtMillis = schedule.loggedAtMillis,
            dueOdometer = schedule.dueOdometer,
            repeatDistance = schedule.repeatDistance,
            startDate = schedule.startDate,
            repeatInterval = schedule.repeatInterval,
            repeatUnit = schedule.repeatUnit?.serializedValue,
            updatedAtMillis = schedule.updatedAtMillis
        )
    }
}

@Entity(tableName = "vehicle_preferences")
data class VehiclePreferencesEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val vehicleName: String,
    val currencySymbol: String,
    val distanceUnit: String,
    val fuelUnit: String,
    val autoSyncEnabled: Boolean,
    val syncEmail: String,
    val notificationsEnabled: Boolean,
    val updatedAtMillis: Long
) {
    fun toDomain(): VehicleProfile = VehicleProfile(
        vehicleName = vehicleName,
        currencySymbol = currencySymbol,
        distanceUnit = DistanceUnit.fromSerialized(distanceUnit),
        fuelUnit = FuelUnit.fromSerialized(fuelUnit),
        autoSyncEnabled = autoSyncEnabled,
        syncEmail = syncEmail,
        notificationsEnabled = notificationsEnabled,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        const val SINGLETON_ID = 1

        fun fromDomain(profile: VehicleProfile): VehiclePreferencesEntity = VehiclePreferencesEntity(
            id = SINGLETON_ID,
            vehicleName = profile.vehicleName,
            currencySymbol = profile.currencySymbol,
            distanceUnit = profile.distanceUnit.serializedValue,
            fuelUnit = profile.fuelUnit.serializedValue,
            autoSyncEnabled = profile.autoSyncEnabled,
            syncEmail = profile.syncEmail,
            notificationsEnabled = profile.notificationsEnabled,
            updatedAtMillis = profile.updatedAtMillis
        )
    }
}
