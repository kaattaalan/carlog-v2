package com.carlog.garage.ui.state

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlog.garage.data.local.CarLogDatabase
import com.carlog.garage.data.remote.CloudSyncDataSource
import com.carlog.garage.data.remote.FuelFormDraft
import com.carlog.garage.data.remote.FuelOcrParser
import com.carlog.garage.data.remote.FuelOcrScanner
import com.carlog.garage.data.remote.GoogleAuthManager
import com.carlog.garage.data.remote.GoogleSignInOutcome
import com.carlog.garage.data.repository.CarLogRepository
import com.carlog.garage.data.repository.InitialSyncCheckResult
import com.carlog.garage.domain.analytics.MaintenanceEvaluator
import com.carlog.garage.domain.analytics.TelemetryCalculator
import com.carlog.garage.domain.model.BackupPayload
import com.carlog.garage.domain.model.CloudAccountState
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.ImportMode
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.SyncResolutionStrategy
import com.carlog.garage.domain.model.VehicleProfile
import com.carlog.garage.notifications.MaintenanceReminderNotifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CarLogViewModel(
    private val repository: CarLogRepository,
    private val authManager: GoogleAuthManager,
    private val ocrScanner: FuelOcrScanner = FuelOcrScanner()
) : ViewModel() {

    private val _cloudAccount = MutableStateFlow(
        authManager.currentUser()?.let { user ->
            CloudAccountState(
                signedInUid = user.uid,
                email = user.email,
                displayName = user.displayName
            )
        } ?: CloudAccountState()
    )
    private val _pendingImportPreview = MutableStateFlow<BackupPayload?>(null)
    private val _pendingSyncResolution = MutableStateFlow<PendingSyncResolution?>(null)
    private val _busyOperation = MutableStateFlow(false)
    private val _scanSession = MutableStateFlow(FuelScanSessionState())
    val scanSession: StateFlow<FuelScanSessionState> = _scanSession.asStateFlow()
    private val activeScanJobs = mutableListOf<Job>()
    private var scanSessionSequence: Long = 0L

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val dataBundleFlow = combine(
        repository.vehicleProfile,
        repository.fuelLogs,
        repository.expenses,
        repository.maintenanceTasks
    ) { profile, fuelLogs, expenses, maintenance ->
        DataSnapshot(profile, fuelLogs, expenses, maintenance)
    }

    private val overlayFlow = combine(
        _cloudAccount,
        _pendingImportPreview,
        _pendingSyncResolution,
        _busyOperation
    ) { account, importPreview, syncResolution, busy ->
        OverlaySnapshot(account, importPreview, syncResolution, busy)
    }

    val uiState: StateFlow<CarLogUiState> = combine(
        dataBundleFlow,
        overlayFlow
    ) { data, overlay ->
        val fuelMetrics = TelemetryCalculator.computeFuelMetrics(data.fuelLogs)
        val telemetry = TelemetryCalculator.computeSummary(data.fuelLogs, data.expenses)
        val evaluatedMaintenance = MaintenanceEvaluator.evaluateAll(
            schedules = data.maintenance,
            currentOdometer = telemetry.latestOdometer,
            distanceUnit = data.profile.distanceUnit
        )
        CarLogUiState(
            isLoading = false,
            profile = data.profile,
            fuelMetrics = fuelMetrics,
            expenses = data.expenses,
            evaluatedMaintenance = evaluatedMaintenance,
            telemetry = telemetry,
            cloudAccount = overlay.account,
            pendingImportPreview = overlay.importPreview,
            pendingSyncResolution = overlay.syncResolution,
            busyOperation = overlay.busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CarLogUiState(isLoading = true)
    )

    init {
        observeExistingSignedInSession()
    }

    private fun observeExistingSignedInSession() {
        viewModelScope.launch {
            authManager.observeAuthUser().collect { user ->
                if (user == null) {
                    repository.stopRealtimeCloudSync()
                    _cloudAccount.value = CloudAccountState()
                } else {
                    _cloudAccount.update {
                        it.copy(
                            signedInUid = user.uid,
                            email = user.email,
                            displayName = user.displayName,
                            syncError = null
                        )
                    }
                    // Only attach realtime listener if user is already signed in AND has auto-sync enabled
                    if (uiState.value.profile.autoSyncEnabled) {
                        repository.startRealtimeCloudSync(user.uid) { errorMessage ->
                            _cloudAccount.update { it.copy(syncError = errorMessage) }
                        }
                    }
                }
            }
        }
    }

    fun saveFuelEntry(entry: FuelEntry, appContext: Context) {
        viewModelScope.launch {
            val result = repository.saveFuelEntry(entry)
            if (result.isSuccess) {
                emitMessage("Fuel log saved")
                triggerNotificationsIfEnabled(appContext)
            } else {
                emitMessage("Saved locally; cloud sync pending (${result.exceptionOrNull()?.localizedMessage ?: "offline"})")
            }
        }
    }

    fun deleteFuelEntry(recordKey: String) {
        viewModelScope.launch {
            val result = repository.deleteFuelEntry(recordKey)
            if (result.isSuccess) {
                emitMessage("Fuel log deleted")
            } else {
                emitMessage("Deleted locally; cloud sync will retry")
            }
        }
    }

    fun saveExpense(entry: ExpenseEntry) {
        viewModelScope.launch {
            val result = repository.saveExpense(entry)
            if (result.isSuccess) {
                emitMessage("Expense saved")
            } else {
                emitMessage("Saved locally; cloud sync pending")
            }
        }
    }

    fun deleteExpense(recordKey: String) {
        viewModelScope.launch {
            val result = repository.deleteExpense(recordKey)
            if (result.isSuccess) {
                emitMessage("Expense deleted")
            } else {
                emitMessage("Deleted locally; cloud sync will retry")
            }
        }
    }

    fun saveMaintenance(schedule: MaintenanceSchedule, appContext: Context) {
        viewModelScope.launch {
            val result = repository.saveMaintenance(schedule)
            if (result.isSuccess) {
                emitMessage("Reminder saved")
                triggerNotificationsIfEnabled(appContext)
            } else {
                emitMessage("Saved locally; cloud sync pending")
            }
        }
    }

    fun completeMaintenance(
        schedule: MaintenanceSchedule,
        rollForwardIfRecurring: Boolean,
        optionalCost: Double?,
        optionalExpenseCategory: String,
        optionalExpenseNotes: String
    ) {
        viewModelScope.launch {
            val latestOdo = uiState.value.telemetry.latestOdometer
            val result = repository.completeMaintenance(
                schedule = schedule,
                rollForwardIfRecurring = rollForwardIfRecurring,
                currentOdometer = latestOdo,
                optionalCost = optionalCost,
                optionalExpenseCategory = optionalExpenseCategory,
                optionalExpenseNotes = optionalExpenseNotes
            )
            val actionLabel = if (rollForwardIfRecurring && MaintenanceEvaluator.isRecurring(schedule)) {
                "Completed & scheduled next cycle"
            } else {
                "Marked completed"
            }
            if (result.isSuccess) {
                emitMessage(actionLabel)
            } else {
                emitMessage("$actionLabel locally; cloud sync pending")
            }
        }
    }

    fun deleteMaintenance(recordKey: String) {
        viewModelScope.launch {
            val result = repository.deleteMaintenance(recordKey)
            if (result.isSuccess) {
                emitMessage("Reminder removed")
            } else {
                emitMessage("Removed locally; cloud sync will retry")
            }
        }
    }

    fun saveVehicleProfile(profile: VehicleProfile) {
        viewModelScope.launch {
            val result = repository.saveVehicleProfile(profile)
            val uid = _cloudAccount.value.signedInUid
            if (uid != null && profile.autoSyncEnabled) {
                repository.startRealtimeCloudSync(uid) { errorMessage ->
                    _cloudAccount.update { it.copy(syncError = errorMessage) }
                }
            } else {
                repository.stopRealtimeCloudSync()
            }
            if (result.isSuccess) {
                emitMessage("Vehicle settings updated")
            } else {
                emitMessage("Settings saved locally")
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean, appContext: Context) {
        viewModelScope.launch {
            val updated = uiState.value.profile.copy(notificationsEnabled = enabled)
            repository.saveVehicleProfile(updated)
            if (enabled) {
                MaintenanceReminderNotifier.ensureChannel(appContext)
                MaintenanceReminderNotifier.notifyIfNeeded(
                    context = appContext,
                    vehicleName = updated.vehicleName,
                    evaluatedTasks = uiState.value.evaluatedMaintenance
                )
                emitMessage("Maintenance alerts enabled")
            } else {
                emitMessage("Maintenance alerts muted")
            }
        }
    }

    fun inspectBackupJson(jsonText: String) {
        viewModelScope.launch {
            _busyOperation.value = true
            val parsed = repository.parseBackupJson(jsonText)
            _busyOperation.value = false
            parsed.onSuccess { payload ->
                _pendingImportPreview.value = payload
            }.onFailure { error ->
                emitMessage(error.localizedMessage ?: "Could not parse backup JSON file.")
            }
        }
    }

    fun dismissImportPreview() {
        _pendingImportPreview.value = null
    }

    fun confirmImportBackup(mode: ImportMode, appContext: Context) {
        val payload = _pendingImportPreview.value ?: return
        _pendingImportPreview.value = null
        viewModelScope.launch {
            _busyOperation.value = true
            val result = repository.importBackup(payload, mode)
            _busyOperation.value = false
            if (result.isSuccess) {
                val totalCount = payload.fuelLogs.size + payload.expenses.size + payload.maintenance.size
                emitMessage("Imported $totalCount records (${payload.profile?.vehicleName ?: uiState.value.profile.vehicleName})")
                triggerNotificationsIfEnabled(appContext)
            } else {
                emitMessage("Imported locally; cloud sync will retry later")
            }
        }
    }

    suspend fun generateBackupJson(): Result<String> {
        return repository.exportBackupJson()
    }

    fun clearLocalLogbook(alsoClearCloud: Boolean) {
        viewModelScope.launch {
            _busyOperation.value = true
            val result = repository.clearAllLocalData(alsoClearCloud)
            _busyOperation.value = false
            if (result.isSuccess) {
                emitMessage("Logbook cleared")
            } else {
                emitMessage("Cleared locally; cloud sync error")
            }
        }
    }

    /**
     * Explicit opt-in Google Sign-In triggered only when the user taps Sign in with Google.
     */
    fun signInWithGoogleForCloudSync(activity: Activity) {
        viewModelScope.launch {
            _cloudAccount.update { it.copy(syncing = true, syncError = null) }
            when (val outcome = authManager.signInWithGoogle(activity)) {
                is GoogleSignInOutcome.Cancelled -> {
                    _cloudAccount.update { it.copy(syncing = false) }
                    emitMessage("Sign-in cancelled. Staying in Guest Mode.")
                }

                is GoogleSignInOutcome.Failure -> {
                    _cloudAccount.update { it.copy(syncing = false, syncError = outcome.message) }
                    emitMessage(outcome.message)
                }

                is GoogleSignInOutcome.Success -> {
                    val user = outcome.user
                    val email = user.email.orEmpty()
                    _cloudAccount.update {
                        it.copy(
                            signedInUid = user.uid,
                            email = email,
                            displayName = user.displayName,
                            syncing = true,
                            syncError = null
                        )
                    }
                    when (val check = repository.evaluateInitialCloudSync(email)) {
                        is InitialSyncCheckResult.SyncedAutomatically -> {
                            _cloudAccount.update {
                                it.copy(
                                    syncing = false,
                                    lastSyncedAtMillis = System.currentTimeMillis(),
                                    syncError = null
                                )
                            }
                            repository.startRealtimeCloudSync(user.uid) { errorMessage ->
                                _cloudAccount.update { it.copy(syncError = errorMessage) }
                            }
                            emitMessage("Cloud sync connected for $email")
                        }

                        is InitialSyncCheckResult.NeedsResolution -> {
                            _cloudAccount.update { it.copy(syncing = false) }
                            _pendingSyncResolution.value = PendingSyncResolution(
                                summary = check.summary,
                                cloudBundle = check.cloudBundle,
                                userEmail = email
                            )
                        }

                        is InitialSyncCheckResult.Failed -> {
                            _cloudAccount.update { it.copy(syncing = false, syncError = check.message) }
                            emitMessage("Signed in, but initial sync failed: ${check.message}")
                        }
                    }
                }
            }
        }
    }

    fun resolveCloudSyncConflict(strategy: SyncResolutionStrategy) {
        val pending = _pendingSyncResolution.value ?: return
        _pendingSyncResolution.value = null
        val uid = _cloudAccount.value.signedInUid ?: return

        viewModelScope.launch {
            _cloudAccount.update { it.copy(syncing = true, syncError = null) }
            val result = repository.resolveCloudSync(strategy, pending.cloudBundle, pending.userEmail)
            if (result.isSuccess) {
                _cloudAccount.update {
                    it.copy(
                        syncing = false,
                        lastSyncedAtMillis = System.currentTimeMillis(),
                        syncError = null
                    )
                }
                repository.startRealtimeCloudSync(uid) { errorMessage ->
                    _cloudAccount.update { it.copy(syncError = errorMessage) }
                }
                emitMessage("Cloud sync completed")
            } else {
                val msg = result.exceptionOrNull()?.localizedMessage ?: "Cloud sync failed."
                _cloudAccount.update { it.copy(syncing = false, syncError = msg) }
                emitMessage(msg)
            }
        }
    }

    fun dismissSyncResolution() {
        _pendingSyncResolution.value = null
    }

    fun syncNow() {
        if (!_cloudAccount.value.isSignedIn) {
            emitMessage("Sign in with Google to sync with the cloud.")
            return
        }
        viewModelScope.launch {
            _cloudAccount.update { it.copy(syncing = true, syncError = null) }
            val result = repository.syncNow()
            if (result.isSuccess) {
                _cloudAccount.update {
                    it.copy(
                        syncing = false,
                        lastSyncedAtMillis = System.currentTimeMillis(),
                        syncError = null
                    )
                }
                emitMessage("Cloud sync up to date")
            } else {
                val msg = result.exceptionOrNull()?.localizedMessage ?: "Sync failed."
                _cloudAccount.update { it.copy(syncing = false, syncError = msg) }
                emitMessage(msg)
            }
        }
    }

    fun signOutToGuestMode(context: Context) {
        viewModelScope.launch {
            _cloudAccount.update { it.copy(syncing = true) }
            authManager.signOut(context) {
                repository.stopRealtimeCloudSync()
                repository.disableAutoSyncLocally()
            }
            _pendingSyncResolution.value = null
            _cloudAccount.value = CloudAccountState()
            emitMessage("Signed out. Switched back to Guest Mode with local data intact.")
        }
    }

    fun openPopupCamera(currentDraft: FuelFormDraft) {
        val existing = _scanSession.value
        if (existing.active && existing.mode == FuelScanMode.POPUP_REVIEW && existing.inFlightCount > 0) {
            _scanSession.update {
                it.copy(
                    cameraVisible = true,
                    draft = currentDraft,
                    errorMessage = null
                )
            }
            return
        }
        cancelAllScanJobs()
        val nextId = ++scanSessionSequence
        _scanSession.value = FuelScanSessionState(
            sessionId = nextId,
            active = true,
            mode = FuelScanMode.POPUP_REVIEW,
            cameraVisible = true,
            draft = currentDraft
        )
    }

    fun startQuickFuelScan() {
        cancelAllScanJobs()
        val nextId = ++scanSessionSequence
        _scanSession.value = FuelScanSessionState(
            sessionId = nextId,
            active = true,
            mode = FuelScanMode.QUICK_AUTO_SUBMIT,
            cameraVisible = true,
            draft = FuelFormDraft(loggedAtMillis = System.currentTimeMillis())
        )
    }

    fun syncPopupDraft(updatedDraft: FuelFormDraft) {
        _scanSession.update { state ->
            if (state.active) state.copy(draft = updatedDraft) else state
        }
    }

    fun enqueueCapturedFrame(bitmap: Bitmap, appContext: Context) {
        val current = _scanSession.value
        if (!current.active) {
            if (!bitmap.isRecycled) bitmap.recycle()
            return
        }
        val targetSessionId = current.sessionId
        val activeProfile = uiState.value.profile

        _scanSession.update { state ->
            if (state.sessionId != targetSessionId || !state.active) return@update state
            state.copy(
                capturedCount = state.capturedCount + 1,
                inFlightCount = state.inFlightCount + 1,
                errorMessage = null
            )
        }

        val job = viewModelScope.launch {
            try {
                val result = ocrScanner.scanFuelImage(bitmap, activeProfile)
                var shouldAutoSubmit = false
                var autoSubmitDraft: FuelFormDraft? = null
                var emitEmptyQuickNotice = false

                _scanSession.update { state ->
                    if (state.sessionId != targetSessionId || !state.active) {
                        return@update state
                    }
                    val nextInFlight = (state.inFlightCount - 1).coerceAtLeast(0)
                    result.fold(
                        onSuccess = { extraction ->
                            if (!extraction.hasAnyValue) {
                                val nextState = state.copy(
                                    inFlightCount = nextInFlight,
                                    completedCount = state.completedCount + 1,
                                    errorMessage = if (state.draft.hasAnyContent) {
                                        null
                                    } else {
                                        "No fuel or odometer values found. Try a closer photo."
                                    }
                                )
                                handlePostScanQuickFallback(nextState) {
                                    emitEmptyQuickNotice = true
                                }
                            } else {
                                val merged = FuelOcrParser.mergeIntoDraft(state.draft, extraction)
                                val allReady = merged.updatedDraft.hasAllRequiredFields
                                val status = if (merged.filledFieldLabels.isNotEmpty()) {
                                    "Filled ${merged.filledFieldLabels.joinToString(", ")} (${extraction.detectedSource.displayLabel})"
                                } else {
                                    "Kept existing values (${extraction.detectedSource.displayLabel})"
                                }
                                val nextState = state.copy(
                                    draft = merged.updatedDraft,
                                    inFlightCount = nextInFlight,
                                    completedCount = state.completedCount + 1,
                                    cameraVisible = if (allReady) false else state.cameraVisible,
                                    statusMessage = status,
                                    errorMessage = null
                                )
                                if (nextState.mode == FuelScanMode.QUICK_AUTO_SUBMIT &&
                                    allReady &&
                                    nextState.autoSubmittedEntry == null
                                ) {
                                    shouldAutoSubmit = true
                                    autoSubmitDraft = merged.updatedDraft
                                    nextState.copy(active = false, cameraVisible = false, inFlightCount = 0)
                                } else {
                                    handlePostScanQuickFallback(nextState) {
                                        emitEmptyQuickNotice = true
                                    }
                                }
                            }
                        },
                        onFailure = { error ->
                            val msg = error.localizedMessage?.takeIf { it.isNotBlank() }
                                ?: "Unable to read photo. Please try again."
                            val nextState = state.copy(
                                inFlightCount = nextInFlight,
                                errorMessage = msg
                            )
                            handlePostScanQuickFallback(nextState) {
                                emitEmptyQuickNotice = true
                            }
                        }
                    )
                }

                if (shouldAutoSubmit && autoSubmitDraft != null) {
                    cancelAllScanJobs()
                    commitQuickAutoSubmit(autoSubmitDraft, appContext)
                } else if (emitEmptyQuickNotice) {
                    emitMessage("Could not read all fuel details. Try scanning again.")
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
        activeScanJobs.add(job)
        job.invokeOnCompletion { activeScanJobs.remove(job) }
    }

    fun finishCameraCapture(appContext: Context) {
        val current = _scanSession.value
        if (!current.active) return

        if (current.mode == FuelScanMode.POPUP_REVIEW) {
            // Keep any in-flight scans running so they continue live-filling the popup.
            _scanSession.update { it.copy(cameraVisible = false) }
            return
        }

        // QUICK_AUTO_SUBMIT mode
        if (current.hasAllRequiredFields) {
            cancelAllScanJobs()
            val draftToSave = current.draft
            _scanSession.update { it.copy(active = false, cameraVisible = false, inFlightCount = 0) }
            viewModelScope.launch { commitQuickAutoSubmit(draftToSave, appContext) }
        } else if (current.inFlightCount > 0) {
            _scanSession.update { it.copy(cameraVisible = false) }
            val count = current.inFlightCount
            emitMessage("Finishing $count photo${if (count == 1) "" else "s"} in background…")
        } else if (current.draft.hasAnyContent) {
            _scanSession.update {
                it.copy(
                    cameraVisible = false,
                    mode = FuelScanMode.POPUP_REVIEW,
                    fallbackToPopup = true
                )
            }
        } else {
            clearScanSession()
        }
    }

    fun cancelCameraSession() {
        val current = _scanSession.value
        cancelAllScanJobs()
        if (current.mode == FuelScanMode.POPUP_REVIEW) {
            _scanSession.update {
                it.copy(
                    cameraVisible = false,
                    inFlightCount = 0
                )
            }
        } else {
            _scanSession.value = FuelScanSessionState()
        }
    }

    fun reportCameraError(message: String) {
        _scanSession.update { it.copy(errorMessage = message) }
    }

    fun consumeAutoSubmittedEntry() {
        _scanSession.update { it.copy(autoSubmittedEntry = null) }
    }

    fun consumeFallbackToPopup() {
        _scanSession.update { it.copy(fallbackToPopup = false) }
    }

    fun clearScanSession() {
        cancelAllScanJobs()
        _scanSession.value = FuelScanSessionState()
    }

    private fun handlePostScanQuickFallback(
        state: FuelScanSessionState,
        onEmptyFinish: () -> Unit
    ): FuelScanSessionState {
        if (state.mode != FuelScanMode.QUICK_AUTO_SUBMIT ||
            state.cameraVisible ||
            state.inFlightCount > 0 ||
            state.autoSubmittedEntry != null
        ) {
            return state
        }
        return if (state.draft.hasAnyContent) {
            state.copy(
                mode = FuelScanMode.POPUP_REVIEW,
                fallbackToPopup = true
            )
        } else {
            onEmptyFinish()
            FuelScanSessionState()
        }
    }

    private suspend fun commitQuickAutoSubmit(draft: FuelFormDraft, appContext: Context) {
        val entry = FuelOcrParser.buildFuelEntryOrNull(
            draft = draft,
            nowMillis = System.currentTimeMillis()
        ) ?: return
        val result = repository.saveFuelEntry(entry)
        if (result.isSuccess) {
            triggerNotificationsIfEnabled(appContext)
        }
        _scanSession.update {
            it.copy(
                active = false,
                cameraVisible = false,
                inFlightCount = 0,
                autoSubmittedEntry = entry
            )
        }
    }

    private fun cancelAllScanJobs() {
        activeScanJobs.toList().forEach { it.cancel() }
        activeScanJobs.clear()
    }

    fun notifyMessage(message: String) {
        emitMessage(message)
    }

    private fun triggerNotificationsIfEnabled(appContext: Context) {
        val state = uiState.value
        if (state.profile.notificationsEnabled) {
            MaintenanceReminderNotifier.notifyIfNeeded(
                context = appContext,
                vehicleName = state.profile.vehicleName,
                evaluatedTasks = state.evaluatedMaintenance
            )
        }
    }

    private fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        cancelAllScanJobs()
        repository.stopRealtimeCloudSync()
    }

    private data class DataSnapshot(
        val profile: VehicleProfile,
        val fuelLogs: List<FuelEntry>,
        val expenses: List<ExpenseEntry>,
        val maintenance: List<MaintenanceSchedule>
    )

    private data class OverlaySnapshot(
        val account: CloudAccountState,
        val importPreview: BackupPayload?,
        val syncResolution: PendingSyncResolution?,
        val busy: Boolean
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "Application missing from CreationExtras"
                }
                val database = CarLogDatabase.getInstance(app)
                val cloudDataSource = CloudSyncDataSource(app)
                val repository = CarLogRepository(
                    dao = database.carLogDao(),
                    cloudDataSource = cloudDataSource
                )
                CarLogViewModel(
                    repository = repository,
                    authManager = GoogleAuthManager()
                )
            }
        }
    }
}
