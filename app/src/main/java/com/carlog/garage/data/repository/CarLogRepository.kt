package com.carlog.garage.data.repository

import android.util.Log
import com.carlog.garage.data.backup.BackupJsonCodec
import com.carlog.garage.data.local.CarLogDao
import com.carlog.garage.data.local.ExpenseEntity
import com.carlog.garage.data.local.FuelLogEntity
import com.carlog.garage.data.local.MaintenanceEntity
import com.carlog.garage.data.local.VehiclePreferencesEntity
import com.carlog.garage.data.remote.CloudSnapshotBundle
import com.carlog.garage.data.remote.CloudSyncDataSource
import com.carlog.garage.domain.analytics.MaintenanceEvaluator
import com.carlog.garage.domain.model.BackupPayload
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.ImportMode
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.SyncConflictSummary
import com.carlog.garage.domain.model.SyncResolutionStrategy
import com.carlog.garage.domain.model.VehicleProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface InitialSyncCheckResult {
    data object SyncedAutomatically : InitialSyncCheckResult
    data class NeedsResolution(
        val summary: SyncConflictSummary,
        val cloudBundle: CloudSnapshotBundle
    ) : InitialSyncCheckResult
    data class Failed(val message: String) : InitialSyncCheckResult
}

/**
 * Offline-first repository that serves all Guest Mode features directly from Room SQLite
 * and activates Cloud Firestore synchronization strictly when signed in with Google.
 */
class CarLogRepository(
    private val dao: CarLogDao,
    private val cloudDataSource: CloudSyncDataSource,
    private val backupCodec: BackupJsonCodec = BackupJsonCodec(),
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var realtimeSyncJob: Job? = null

    val fuelLogs: Flow<List<FuelEntry>> = dao.observeFuelLogs()
        .map { entities -> entities.map { it.toDomain() } }

    val expenses: Flow<List<ExpenseEntry>> = dao.observeExpenses()
        .map { entities -> entities.map { it.toDomain() } }

    val maintenanceTasks: Flow<List<MaintenanceSchedule>> = dao.observeMaintenanceTasks()
        .map { entities -> entities.map { it.toDomain() } }

    val vehicleProfile: Flow<VehicleProfile> = dao.observeVehiclePreferences()
        .map { entity -> entity?.toDomain() ?: VehicleProfile() }

    private fun isSignedIn(): Boolean = !auth.currentUser?.uid.isNullOrBlank()

    private suspend fun shouldAutoMirrorToCloud(): Boolean {
        if (!isSignedIn()) return false
        return dao.getVehiclePreferences()?.autoSyncEnabled == true
    }

    suspend fun saveFuelEntry(entry: FuelEntry): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val assignedLegacyId = if (entry.legacyId > 0L) entry.legacyId else dao.getMaxFuelLegacyId() + 1L
        val normalized = entry.copy(
            legacyId = assignedLegacyId,
            notes = entry.notes.trim().take(500),
            updatedAtMillis = now
        )
        dao.upsertFuelLog(FuelLogEntity.fromDomain(normalized))
        if (shouldAutoMirrorToCloud()) {
            cloudDataSource.upsertFuelLog(normalized)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun deleteFuelEntry(recordKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        dao.deleteFuelLog(recordKey)
        if (shouldAutoMirrorToCloud()) {
            cloudDataSource.deleteFuelLog(recordKey)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun saveExpense(entry: ExpenseEntry): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val assignedLegacyId = if (entry.legacyId > 0L) entry.legacyId else dao.getMaxExpenseLegacyId() + 1L
        val normalized = entry.copy(
            legacyId = assignedLegacyId,
            category = entry.category.trim().ifBlank { "Other" }.take(60),
            notes = entry.notes.trim().take(500),
            updatedAtMillis = now
        )
        dao.upsertExpense(ExpenseEntity.fromDomain(normalized))
        if (shouldAutoMirrorToCloud()) {
            cloudDataSource.upsertExpense(normalized)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun deleteExpense(recordKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        dao.deleteExpense(recordKey)
        if (shouldAutoMirrorToCloud()) {
            cloudDataSource.deleteExpense(recordKey)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun saveMaintenance(schedule: MaintenanceSchedule): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val assignedLegacyId = if (schedule.legacyId > 0L) schedule.legacyId else dao.getMaxMaintenanceLegacyId() + 1L
        val normalized = schedule.copy(
            legacyId = assignedLegacyId,
            title = schedule.title.trim().take(120),
            notes = schedule.notes.trim().take(500),
            updatedAtMillis = now
        )
        dao.upsertMaintenanceTask(MaintenanceEntity.fromDomain(normalized))
        if (shouldAutoMirrorToCloud()) {
            cloudDataSource.upsertMaintenance(normalized)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun completeMaintenance(
        schedule: MaintenanceSchedule,
        rollForwardIfRecurring: Boolean,
        currentOdometer: Double?,
        optionalCost: Double?,
        optionalExpenseCategory: String,
        optionalExpenseNotes: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updatedSchedule = if (rollForwardIfRecurring && MaintenanceEvaluator.isRecurring(schedule)) {
            MaintenanceEvaluator.rollForwardSchedule(schedule, currentOdometer, now)
        } else {
            schedule.copy(completed = true, updatedAtMillis = now)
        }

        dao.upsertMaintenanceTask(MaintenanceEntity.fromDomain(updatedSchedule))
        var syncError: Throwable? = null

        if (shouldAutoMirrorToCloud()) {
            cloudDataSource.upsertMaintenance(updatedSchedule).onFailure { syncError = it }
        }

        if (optionalCost != null && optionalCost > 0.0) {
            val expenseId = dao.getMaxExpenseLegacyId() + 1L
            val expense = ExpenseEntry(
                legacyId = expenseId,
                amount = optionalCost,
                category = optionalExpenseCategory.ifBlank { "Service" },
                notes = optionalExpenseNotes.ifBlank { schedule.title },
                loggedAtMillis = now,
                updatedAtMillis = now
            )
            dao.upsertExpense(ExpenseEntity.fromDomain(expense))
            if (shouldAutoMirrorToCloud()) {
                cloudDataSource.upsertExpense(expense).onFailure { syncError = it }
            }
        }

        val error = syncError
        if (error != null) Result.failure(error) else Result.success(Unit)
    }

    suspend fun deleteMaintenance(recordKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        dao.deleteMaintenanceTask(recordKey)
        if (shouldAutoMirrorToCloud()) {
            cloudDataSource.deleteMaintenance(recordKey)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun saveVehicleProfile(profile: VehicleProfile): Result<Unit> = withContext(Dispatchers.IO) {
        val normalized = profile.copy(
            vehicleName = profile.vehicleName.trim().ifBlank { "My Car" }.take(80),
            currencySymbol = profile.currencySymbol.trim().ifBlank { "₹" }.take(8),
            syncEmail = profile.syncEmail.trim().take(160),
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertVehiclePreferences(VehiclePreferencesEntity.fromDomain(normalized))
        if (isSignedIn() && normalized.autoSyncEnabled) {
            cloudDataSource.upsertVehiclePreferences(normalized)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun parseBackupJson(jsonText: String): Result<BackupPayload> = withContext(Dispatchers.IO) {
        backupCodec.parse(jsonText)
    }

    suspend fun importBackup(payload: BackupPayload, mode: ImportMode): Result<Unit> = withContext(Dispatchers.IO) {
        val currentPrefs = dao.getVehiclePreferences()?.toDomain() ?: VehicleProfile()
        val activeEmail = auth.currentUser?.email
        val importedPrefs = payload.profile?.copy(
            // Preserve live signed-in session state if already connected; otherwise keep imported metadata
            autoSyncEnabled = if (isSignedIn()) currentPrefs.autoSyncEnabled else false,
            syncEmail = activeEmail ?: payload.profile.syncEmail,
            notificationsEnabled = currentPrefs.notificationsEnabled,
            updatedAtMillis = System.currentTimeMillis()
        ) ?: currentPrefs

        val fuelEntities = payload.fuelLogs.map { FuelLogEntity.fromDomain(it) }
        val expenseEntities = payload.expenses.map { ExpenseEntity.fromDomain(it) }
        val maintEntities = payload.maintenance.map { MaintenanceEntity.fromDomain(it) }
        val prefEntity = VehiclePreferencesEntity.fromDomain(importedPrefs)

        when (mode) {
            ImportMode.REPLACE -> dao.replaceAllData(fuelEntities, expenseEntities, maintEntities, prefEntity)
            ImportMode.MERGE -> dao.mergeAllData(fuelEntities, expenseEntities, maintEntities, prefEntity)
        }

        if (shouldAutoMirrorToCloud()) {
            pushLocalStateToCloud(deleteMissingRemote = mode == ImportMode.REPLACE)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun exportBackupJson(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fuel = dao.getAllFuelLogs().map { it.toDomain() }
            val expenses = dao.getAllExpenses().map { it.toDomain() }
            val maintenance = dao.getAllMaintenanceTasks().map { it.toDomain() }
            val profile = dao.getVehiclePreferences()?.toDomain() ?: VehicleProfile()
            backupCodec.serialize(
                BackupPayload(
                    fuelLogs = fuel,
                    expenses = expenses,
                    maintenance = maintenance,
                    profile = profile
                )
            )
        }
    }

    suspend fun clearAllLocalData(alsoClearCloudIfSynced: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        dao.clearAllLogbookData()
        if (alsoClearCloudIfSynced && shouldAutoMirrorToCloud()) {
            pushLocalStateToCloud(deleteMissingRemote = true)
        } else {
            Result.success(Unit)
        }
    }

    /**
     * Evaluates local Guest data vs remote Firestore data right after explicit Google Sign-In.
     */
    suspend fun evaluateInitialCloudSync(userEmail: String): InitialSyncCheckResult = withContext(Dispatchers.IO) {
        val localFuel = dao.getAllFuelLogs().map { it.toDomain() }
        val localExpenses = dao.getAllExpenses().map { it.toDomain() }
        val localMaint = dao.getAllMaintenanceTasks().map { it.toDomain() }
        val localPrefs = (dao.getVehiclePreferences()?.toDomain() ?: VehicleProfile())
            .copy(syncEmail = userEmail, autoSyncEnabled = true, updatedAtMillis = System.currentTimeMillis())

        val cloudResult = cloudDataSource.fetchAllCloudData(localPrefs.notificationsEnabled)
        if (cloudResult.isFailure) {
            return@withContext InitialSyncCheckResult.Failed(
                cloudResult.exceptionOrNull()?.localizedMessage ?: "Unable to reach cloud sync."
            )
        }

        val cloudBundle = cloudResult.getOrThrow()
        val hasLocalData = localFuel.isNotEmpty() || localExpenses.isNotEmpty() || localMaint.isNotEmpty()
        val hasCloudData = cloudBundle.fuelLogs.isNotEmpty() ||
            cloudBundle.expenses.isNotEmpty() ||
            cloudBundle.maintenance.isNotEmpty()

        return@withContext when {
            !hasLocalData && !hasCloudData -> {
                dao.upsertVehiclePreferences(VehiclePreferencesEntity.fromDomain(localPrefs))
                cloudDataSource.upsertVehiclePreferences(localPrefs)
                InitialSyncCheckResult.SyncedAutomatically
            }

            hasLocalData && !hasCloudData -> {
                dao.upsertVehiclePreferences(VehiclePreferencesEntity.fromDomain(localPrefs))
                val pushResult = pushLocalStateToCloud(deleteMissingRemote = false)
                if (pushResult.isSuccess) InitialSyncCheckResult.SyncedAutomatically
                else InitialSyncCheckResult.Failed(
                    pushResult.exceptionOrNull()?.localizedMessage ?: "Failed to upload local records."
                )
            }

            !hasLocalData && hasCloudData -> {
                val resolvedProfile = (cloudBundle.profile ?: localPrefs).copy(
                    syncEmail = userEmail,
                    autoSyncEnabled = true,
                    notificationsEnabled = localPrefs.notificationsEnabled,
                    updatedAtMillis = System.currentTimeMillis()
                )
                dao.replaceAllData(
                    fuelLogs = cloudBundle.fuelLogs.map { FuelLogEntity.fromDomain(it) },
                    expenses = cloudBundle.expenses.map { ExpenseEntity.fromDomain(it) },
                    maintenance = cloudBundle.maintenance.map { MaintenanceEntity.fromDomain(it) },
                    preferences = VehiclePreferencesEntity.fromDomain(resolvedProfile)
                )
                cloudDataSource.upsertVehiclePreferences(resolvedProfile)
                InitialSyncCheckResult.SyncedAutomatically
            }

            else -> {
                InitialSyncCheckResult.NeedsResolution(
                    summary = SyncConflictSummary(
                        localFuelCount = localFuel.size,
                        localExpenseCount = localExpenses.size,
                        localMaintenanceCount = localMaint.size,
                        cloudFuelCount = cloudBundle.fuelLogs.size,
                        cloudExpenseCount = cloudBundle.expenses.size,
                        cloudMaintenanceCount = cloudBundle.maintenance.size
                    ),
                    cloudBundle = cloudBundle
                )
            }
        }
    }

    suspend fun resolveCloudSync(
        strategy: SyncResolutionStrategy,
        cloudBundle: CloudSnapshotBundle,
        userEmail: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val localFuel = dao.getAllFuelLogs().map { it.toDomain() }
        val localExpenses = dao.getAllExpenses().map { it.toDomain() }
        val localMaint = dao.getAllMaintenanceTasks().map { it.toDomain() }
        val localPrefs = dao.getVehiclePreferences()?.toDomain() ?: VehicleProfile()

        when (strategy) {
            SyncResolutionStrategy.PUSH_LOCAL_TO_CLOUD -> {
                val updatedPrefs = localPrefs.copy(
                    syncEmail = userEmail,
                    autoSyncEnabled = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
                dao.upsertVehiclePreferences(VehiclePreferencesEntity.fromDomain(updatedPrefs))
                pushLocalStateToCloud(deleteMissingRemote = true)
            }

            SyncResolutionStrategy.PULL_CLOUD_TO_LOCAL -> {
                val resolvedPrefs = (cloudBundle.profile ?: localPrefs).copy(
                    syncEmail = userEmail,
                    autoSyncEnabled = true,
                    notificationsEnabled = localPrefs.notificationsEnabled,
                    updatedAtMillis = System.currentTimeMillis()
                )
                dao.replaceAllData(
                    fuelLogs = cloudBundle.fuelLogs.map { FuelLogEntity.fromDomain(it) },
                    expenses = cloudBundle.expenses.map { ExpenseEntity.fromDomain(it) },
                    maintenance = cloudBundle.maintenance.map { MaintenanceEntity.fromDomain(it) },
                    preferences = VehiclePreferencesEntity.fromDomain(resolvedPrefs)
                )
                cloudDataSource.upsertVehiclePreferences(resolvedPrefs)
            }

            SyncResolutionStrategy.MERGE_BOTH -> {
                val mergedFuel = mergeByRecordKey(localFuel, cloudBundle.fuelLogs, { it.recordKey }, { it.updatedAtMillis })
                val mergedExpenses = mergeByRecordKey(localExpenses, cloudBundle.expenses, { it.recordKey }, { it.updatedAtMillis })
                val mergedMaint = mergeByRecordKey(localMaint, cloudBundle.maintenance, { it.recordKey }, { it.updatedAtMillis })
                val preferredProfile = if (cloudBundle.profile != null && cloudBundle.profile.updatedAtMillis > localPrefs.updatedAtMillis) {
                    cloudBundle.profile
                } else {
                    localPrefs
                }.copy(
                    syncEmail = userEmail,
                    autoSyncEnabled = true,
                    notificationsEnabled = localPrefs.notificationsEnabled,
                    updatedAtMillis = System.currentTimeMillis()
                )

                dao.replaceAllData(
                    fuelLogs = mergedFuel.map { FuelLogEntity.fromDomain(it) },
                    expenses = mergedExpenses.map { ExpenseEntity.fromDomain(it) },
                    maintenance = mergedMaint.map { MaintenanceEntity.fromDomain(it) },
                    preferences = VehiclePreferencesEntity.fromDomain(preferredProfile)
                )
                pushLocalStateToCloud(deleteMissingRemote = false)
            }
        }
    }

    suspend fun syncNow(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isSignedIn()) {
            return@withContext Result.failure(IllegalStateException("Sign in with Google to sync."))
        }
        val localPrefs = dao.getVehiclePreferences()?.toDomain() ?: VehicleProfile()
        val cloudResult = cloudDataSource.fetchAllCloudData(localPrefs.notificationsEnabled)
        if (cloudResult.isFailure) {
            return@withContext Result.failure(cloudResult.exceptionOrNull()!!)
        }
        val cloudBundle = cloudResult.getOrThrow()
        val email = auth.currentUser?.email.orEmpty()
        resolveCloudSync(SyncResolutionStrategy.MERGE_BOTH, cloudBundle, email)
    }

    fun startRealtimeCloudSync(uid: String, onError: (String) -> Unit) {
        stopRealtimeCloudSync()
        if (uid.isBlank() || auth.currentUser?.uid != uid) return

        realtimeSyncJob = syncScope.launch {
            combine(
                cloudDataSource.observeFuelLogs(uid),
                cloudDataSource.observeExpenses(uid),
                cloudDataSource.observeMaintenance(uid)
            ) { remoteFuel, remoteExpenses, remoteMaint ->
                Triple(remoteFuel, remoteExpenses, remoteMaint)
            }.catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Realtime cloud listener interrupted", error)
                onError(error.localizedMessage ?: "Cloud sync listener paused.")
            }.collect { (remoteFuel, remoteExpenses, remoteMaint) ->
                if (!shouldAutoMirrorToCloud()) return@collect
                if (remoteFuel.isNotEmpty() || remoteExpenses.isNotEmpty() || remoteMaint.isNotEmpty()) {
                    dao.mergeAllData(
                        fuelLogs = remoteFuel.map { FuelLogEntity.fromDomain(it) },
                        expenses = remoteExpenses.map { ExpenseEntity.fromDomain(it) },
                        maintenance = remoteMaint.map { MaintenanceEntity.fromDomain(it) },
                        preferences = null
                    )
                }
            }
        }
    }

    fun stopRealtimeCloudSync() {
        realtimeSyncJob?.cancel()
        realtimeSyncJob = null
    }

    suspend fun disableAutoSyncLocally() = withContext(Dispatchers.IO) {
        val current = dao.getVehiclePreferences()?.toDomain() ?: VehicleProfile()
        dao.upsertVehiclePreferences(
            VehiclePreferencesEntity.fromDomain(
                current.copy(autoSyncEnabled = false, updatedAtMillis = System.currentTimeMillis())
            )
        )
    }

    private suspend fun pushLocalStateToCloud(deleteMissingRemote: Boolean): Result<Unit> {
        val localFuel = dao.getAllFuelLogs().map { it.toDomain() }
        val localExpenses = dao.getAllExpenses().map { it.toDomain() }
        val localMaint = dao.getAllMaintenanceTasks().map { it.toDomain() }
        val localPrefs = dao.getVehiclePreferences()?.toDomain() ?: VehicleProfile()
        return cloudDataSource.pushBundle(
            fuelLogs = localFuel,
            expenses = localExpenses,
            maintenance = localMaint,
            profile = localPrefs,
            deleteMissingRemote = deleteMissingRemote
        )
    }

    private fun <T> mergeByRecordKey(
        local: List<T>,
        remote: List<T>,
        keySelector: (T) -> String,
        updatedAtSelector: (T) -> Long
    ): List<T> {
        val merged = LinkedHashMap<String, T>()
        local.forEach { item -> merged[keySelector(item)] = item }
        remote.forEach { item ->
            val key = keySelector(item)
            val existing = merged[key]
            if (existing == null || updatedAtSelector(item) >= updatedAtSelector(existing)) {
                merged[key] = item
            }
        }
        return merged.values.toList()
    }

    private companion object {
        const val TAG = "CarLogRepository"
    }
}
