package com.carlog.garage.ui.state

import com.carlog.garage.data.remote.CloudSnapshotBundle
import com.carlog.garage.data.remote.FuelFormDraft
import com.carlog.garage.domain.analytics.EvaluatedMaintenance
import com.carlog.garage.domain.analytics.FuelEntryMetrics
import com.carlog.garage.domain.analytics.VehicleTelemetrySummary
import com.carlog.garage.domain.model.BackupPayload
import com.carlog.garage.domain.model.CloudAccountState
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.SyncConflictSummary
import com.carlog.garage.domain.model.VehicleProfile

enum class CarLogDestination {
    OVERVIEW,
    FUEL,
    EXPENSES,
    MAINTENANCE,
    SETTINGS
}

enum class FuelFilterMode {
    ALL,
    FULL_TANK,
    PARTIAL
}

enum class FuelScanMode {
    POPUP_REVIEW,
    QUICK_AUTO_SUBMIT
}

data class FuelScanSessionState(
    val sessionId: Long = 0L,
    val active: Boolean = false,
    val mode: FuelScanMode = FuelScanMode.POPUP_REVIEW,
    val cameraVisible: Boolean = false,
    val draft: FuelFormDraft = FuelFormDraft(),
    val inFlightCount: Int = 0,
    val capturedCount: Int = 0,
    val completedCount: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val autoSubmittedEntry: FuelEntry? = null,
    val fallbackToPopup: Boolean = false
) {
    val hasAllRequiredFields: Boolean
        get() = draft.hasAllRequiredFields

    val isScanning: Boolean
        get() = inFlightCount > 0
}

data class PendingSyncResolution(
    val summary: SyncConflictSummary,
    val cloudBundle: CloudSnapshotBundle,
    val userEmail: String
)

data class CarLogUiState(
    val isLoading: Boolean = true,
    val profile: VehicleProfile = VehicleProfile(),
    val fuelMetrics: List<FuelEntryMetrics> = emptyList(),
    val expenses: List<ExpenseEntry> = emptyList(),
    val evaluatedMaintenance: List<EvaluatedMaintenance> = emptyList(),
    val telemetry: VehicleTelemetrySummary = VehicleTelemetrySummary(
        latestOdometer = null,
        trackedDistance = 0.0,
        averageEfficiency = null,
        bestEfficiency = null,
        worstEfficiency = null,
        latestEfficiency = null,
        totalFuelCost = 0.0,
        totalFuelVolume = 0.0,
        totalExpenseCost = 0.0,
        totalRunningCost = 0.0,
        costPerDistance = null,
        latestPricePerUnit = null,
        averagePricePerUnit = null,
        efficiencyTrend = emptyList(),
        monthlySpend = emptyList(),
        categoryBreakdown = emptyList()
    ),
    val cloudAccount: CloudAccountState = CloudAccountState(),
    val pendingImportPreview: BackupPayload? = null,
    val pendingSyncResolution: PendingSyncResolution? = null,
    val busyOperation: Boolean = false
) {
    val isEmptyLogbook: Boolean
        get() = fuelMetrics.isEmpty() && expenses.isEmpty() && evaluatedMaintenance.isEmpty()

    val rawMaintenanceSchedules: List<MaintenanceSchedule>
        get() = evaluatedMaintenance.map { it.schedule }
}
