package com.carlog.garage.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CarLogDao {

    @Query("SELECT * FROM fuel_logs ORDER BY loggedAtMillis DESC, odometer DESC")
    fun observeFuelLogs(): Flow<List<FuelLogEntity>>

    @Query("SELECT * FROM fuel_logs ORDER BY loggedAtMillis DESC, odometer DESC")
    suspend fun getAllFuelLogs(): List<FuelLogEntity>

    @Query("SELECT COALESCE(MAX(legacyId), 0) FROM fuel_logs")
    suspend fun getMaxFuelLegacyId(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFuelLog(entity: FuelLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFuelLogs(entities: List<FuelLogEntity>)

    @Query("DELETE FROM fuel_logs WHERE recordKey = :recordKey")
    suspend fun deleteFuelLog(recordKey: String)

    @Query("DELETE FROM fuel_logs")
    suspend fun clearFuelLogs()

    @Query("SELECT * FROM expenses ORDER BY loggedAtMillis DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY loggedAtMillis DESC")
    suspend fun getAllExpenses(): List<ExpenseEntity>

    @Query("SELECT COALESCE(MAX(legacyId), 0) FROM expenses")
    suspend fun getMaxExpenseLegacyId(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(entity: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenses(entities: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE recordKey = :recordKey")
    suspend fun deleteExpense(recordKey: String)

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    @Query("SELECT * FROM maintenance_tasks ORDER BY completed ASC, loggedAtMillis DESC")
    fun observeMaintenanceTasks(): Flow<List<MaintenanceEntity>>

    @Query("SELECT * FROM maintenance_tasks ORDER BY completed ASC, loggedAtMillis DESC")
    suspend fun getAllMaintenanceTasks(): List<MaintenanceEntity>

    @Query("SELECT COALESCE(MAX(legacyId), 0) FROM maintenance_tasks")
    suspend fun getMaxMaintenanceLegacyId(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaintenanceTask(entity: MaintenanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaintenanceTasks(entities: List<MaintenanceEntity>)

    @Query("DELETE FROM maintenance_tasks WHERE recordKey = :recordKey")
    suspend fun deleteMaintenanceTask(recordKey: String)

    @Query("DELETE FROM maintenance_tasks")
    suspend fun clearMaintenanceTasks()

    @Query("SELECT * FROM vehicle_preferences WHERE id = 1 LIMIT 1")
    fun observeVehiclePreferences(): Flow<VehiclePreferencesEntity?>

    @Query("SELECT * FROM vehicle_preferences WHERE id = 1 LIMIT 1")
    suspend fun getVehiclePreferences(): VehiclePreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehiclePreferences(entity: VehiclePreferencesEntity)

    @Transaction
    suspend fun replaceAllData(
        fuelLogs: List<FuelLogEntity>,
        expenses: List<ExpenseEntity>,
        maintenance: List<MaintenanceEntity>,
        preferences: VehiclePreferencesEntity?
    ) {
        clearFuelLogs()
        clearExpenses()
        clearMaintenanceTasks()
        if (fuelLogs.isNotEmpty()) upsertFuelLogs(fuelLogs)
        if (expenses.isNotEmpty()) upsertExpenses(expenses)
        if (maintenance.isNotEmpty()) upsertMaintenanceTasks(maintenance)
        if (preferences != null) upsertVehiclePreferences(preferences)
    }

    @Transaction
    suspend fun mergeAllData(
        fuelLogs: List<FuelLogEntity>,
        expenses: List<ExpenseEntity>,
        maintenance: List<MaintenanceEntity>,
        preferences: VehiclePreferencesEntity?
    ) {
        if (fuelLogs.isNotEmpty()) upsertFuelLogs(fuelLogs)
        if (expenses.isNotEmpty()) upsertExpenses(expenses)
        if (maintenance.isNotEmpty()) upsertMaintenanceTasks(maintenance)
        if (preferences != null) upsertVehiclePreferences(preferences)
    }

    @Transaction
    suspend fun clearAllLogbookData() {
        clearFuelLogs()
        clearExpenses()
        clearMaintenanceTasks()
    }
}
