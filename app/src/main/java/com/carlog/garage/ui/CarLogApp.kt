package com.carlog.garage.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.ui.components.CompleteMaintenanceSheet
import com.carlog.garage.ui.components.ConfirmClearLogbookDialog
import com.carlog.garage.ui.components.ExpenseEntrySheet
import com.carlog.garage.ui.components.FuelEntrySheet
import com.carlog.garage.ui.components.FuelMultiShotCameraDialog
import com.carlog.garage.ui.components.ImportBackupPreviewDialog
import com.carlog.garage.ui.components.MaintenanceEntrySheet
import com.carlog.garage.ui.components.SyncConflictResolutionDialog
import com.carlog.garage.ui.screens.ExpensesScreen
import com.carlog.garage.ui.screens.FuelLogScreen
import com.carlog.garage.ui.screens.MaintenanceScreen
import com.carlog.garage.ui.screens.OverviewScreen
import com.carlog.garage.ui.screens.SettingsScreen
import com.carlog.garage.ui.state.CarLogDestination
import com.carlog.garage.ui.state.CarLogViewModel
import com.carlog.garage.ui.util.Formatters
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class NavItemSpec(
    val destination: CarLogDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val CarLogNavItems = listOf(
    NavItemSpec(
        destination = CarLogDestination.OVERVIEW,
        labelRes = R.string.nav_overview,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_overview"
    ),
    NavItemSpec(
        destination = CarLogDestination.FUEL,
        labelRes = R.string.nav_fuel,
        selectedIcon = Icons.Filled.LocalGasStation,
        unselectedIcon = Icons.Outlined.LocalGasStation,
        testTag = "nav_fuel"
    ),
    NavItemSpec(
        destination = CarLogDestination.EXPENSES,
        labelRes = R.string.nav_expenses,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_expenses"
    ),
    NavItemSpec(
        destination = CarLogDestination.MAINTENANCE,
        labelRes = R.string.nav_service,
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
        testTag = "nav_service"
    ),
    NavItemSpec(
        destination = CarLogDestination.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarLogApp(
    quickFuelTriggerToken: Int = 0,
    viewModel: CarLogViewModel = viewModel(factory = CarLogViewModel.Factory)
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scanSession by viewModel.scanSession.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentDestination by rememberSaveable { mutableStateOf(CarLogDestination.OVERVIEW) }
    var fabExpanded by remember { mutableStateOf(false) }

    var showFuelSheet by remember { mutableStateOf(false) }
    var editingFuel by remember { mutableStateOf<FuelEntry?>(null) }

    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntry?>(null) }

    var showMaintenanceSheet by remember { mutableStateOf(false) }
    var editingMaintenance by remember { mutableStateOf<MaintenanceSchedule?>(null) }
    var completingMaintenance by remember { mutableStateOf<MaintenanceSchedule?>(null) }

    var showClearDialog by remember { mutableStateOf(false) }
    var pendingCameraAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val cameraPermissionDeniedMsg = stringResource(R.string.fuel_scan_camera_permission_denied)

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingCameraAction
        pendingCameraAction = null
        if (granted) {
            action?.invoke()
        } else {
            viewModel.notifyMessage(cameraPermissionDeniedMsg)
        }
    }

    val runWithCameraPermission: (() -> Unit) -> Unit = { action ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            action()
        } else {
            pendingCameraAction = action
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(quickFuelTriggerToken) {
        if (quickFuelTriggerToken > 0) {
            fabExpanded = false
            showFuelSheet = false
            showExpenseSheet = false
            showMaintenanceSheet = false
            runWithCameraPermission { viewModel.startQuickFuelScan() }
        }
    }

    LaunchedEffect(scanSession.autoSubmittedEntry) {
        val savedEntry = scanSession.autoSubmittedEntry ?: return@LaunchedEffect
        viewModel.consumeAutoSubmittedEntry()
        val profile = uiState.profile
        val summary = "Saved: ${Formatters.odometer(savedEntry.odometer, profile.distanceUnit)} • " +
            "${Formatters.fuelVolume(savedEntry.fuelAdded, profile.fuelUnit)} • " +
            Formatters.currency(savedEntry.pricePaid, profile.currencySymbol)
        val result = snackbarHostState.showSnackbar(
            message = summary,
            actionLabel = "Edit",
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            editingFuel = savedEntry
            showFuelSheet = true
        }
    }

    LaunchedEffect(scanSession.fallbackToPopup) {
        if (scanSession.fallbackToPopup) {
            viewModel.consumeFallbackToPopup()
            editingFuel = null
            showFuelSheet = true
        }
    }

    // Return to Overview when pressing system Back from secondary destinations
    BackHandler(enabled = currentDestination != CarLogDestination.OVERVIEW) {
        fabExpanded = false
        currentDestination = CarLogDestination.OVERVIEW
    }

    // Zero-permission Storage Access Framework JSON Import launcher
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: throw IllegalStateException("Unable to read selected file.")
                    }
                }
                readResult.onSuccess { text ->
                    viewModel.inspectBackupJson(text)
                }.onFailure { error ->
                    viewModel.notifyMessage(error.localizedMessage ?: "Failed to read backup file.")
                }
            }
        }
    }

    // Zero-permission Storage Access Framework JSON Export launcher
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val jsonResult = viewModel.generateBackupJson()
                jsonResult.onSuccess { json ->
                    val writeResult = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                                writer.write(json)
                            } ?: throw IllegalStateException("Unable to open output file.")
                        }
                    }
                    if (writeResult.isSuccess) {
                        viewModel.notifyMessage("Backup JSON exported successfully")
                    } else {
                        viewModel.notifyMessage(
                            writeResult.exceptionOrNull()?.localizedMessage ?: "Export failed."
                        )
                    }
                }.onFailure { error ->
                    viewModel.notifyMessage(error.localizedMessage ?: "Could not generate backup JSON.")
                }
            }
        }
    }

    // Runtime POST_NOTIFICATIONS launcher for Android 13+ when enabling reminders
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setNotificationsEnabled(true, appContext)
        } else {
            viewModel.setNotificationsEnabled(false, appContext)
            viewModel.notifyMessage("Notification permission denied. Reminders remain visible in-app.")
        }
    }

    val launchImportPicker = {
        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }
    val launchExportPicker = {
        exportLauncher.launch(Formatters.backupFilename(uiState.profile.vehicleName))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Spacer(modifier = Modifier.size(12.dp))
                    CarLogNavItems.forEach { item ->
                        val selected = currentDestination == item.destination
                        val label = stringResource(item.labelRes)
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                fabExpanded = false
                                currentDestination = item.destination
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = label
                                )
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    val title = when (currentDestination) {
                        CarLogDestination.OVERVIEW -> stringResource(R.string.app_name)
                        CarLogDestination.FUEL -> stringResource(R.string.nav_fuel)
                        CarLogDestination.EXPENSES -> stringResource(R.string.nav_expenses)
                        CarLogDestination.MAINTENANCE -> stringResource(R.string.nav_service)
                        CarLogDestination.SETTINGS -> stringResource(R.string.nav_settings)
                    }
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            CarLogNavItems.forEach { item ->
                                val selected = currentDestination == item.destination
                                val label = stringResource(item.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        fabExpanded = false
                                        currentDestination = item.destination
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    when (currentDestination) {
                        CarLogDestination.OVERVIEW -> {
                            OverviewSpeedDialFab(
                                expanded = fabExpanded,
                                onToggle = { fabExpanded = !fabExpanded },
                                onAddFuel = {
                                    fabExpanded = false
                                    editingFuel = null
                                    showFuelSheet = true
                                },
                                onAddExpense = {
                                    fabExpanded = false
                                    editingExpense = null
                                    showExpenseSheet = true
                                },
                                onAddReminder = {
                                    fabExpanded = false
                                    editingMaintenance = null
                                    showMaintenanceSheet = true
                                }
                            )
                        }

                        CarLogDestination.FUEL -> {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    editingFuel = null
                                    showFuelSheet = true
                                },
                                icon = { Icon(Icons.Filled.LocalGasStation, contentDescription = null) },
                                text = { Text(stringResource(R.string.action_add_fuel)) },
                                modifier = Modifier.testTag("fab_add_fuel")
                            )
                        }

                        CarLogDestination.EXPENSES -> {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    editingExpense = null
                                    showExpenseSheet = true
                                },
                                icon = { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null) },
                                text = { Text(stringResource(R.string.action_add_expense)) },
                                modifier = Modifier.testTag("fab_add_expense")
                            )
                        }

                        CarLogDestination.MAINTENANCE -> {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    editingMaintenance = null
                                    showMaintenanceSheet = true
                                },
                                icon = { Icon(Icons.Filled.Build, contentDescription = null) },
                                text = { Text(stringResource(R.string.action_add_reminder)) },
                                modifier = Modifier.testTag("fab_add_reminder")
                            )
                        }

                        CarLogDestination.SETTINGS -> Unit
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Crossfade(
                        targetState = currentDestination,
                        animationSpec = spring(),
                        label = "carlog_tab_crossfade"
                    ) { destination ->
                        when (destination) {
                            CarLogDestination.OVERVIEW -> {
                                OverviewScreen(
                                    uiState = uiState,
                                    onImportJsonClick = launchImportPicker,
                                    onAddFuelClick = {
                                        editingFuel = null
                                        showFuelSheet = true
                                    },
                                    onAddExpenseClick = {
                                        editingExpense = null
                                        showExpenseSheet = true
                                    },
                                    onAddMaintenanceClick = {
                                        editingMaintenance = null
                                        showMaintenanceSheet = true
                                    },
                                    onCompleteMaintenanceClick = { schedule ->
                                        completingMaintenance = schedule
                                    },
                                    onNavigate = { target ->
                                        fabExpanded = false
                                        currentDestination = target
                                    }
                                )
                            }

                            CarLogDestination.FUEL -> {
                                FuelLogScreen(
                                    uiState = uiState,
                                    onAddFuelClick = {
                                        editingFuel = null
                                        showFuelSheet = true
                                    },
                                    onEditFuelClick = { entry ->
                                        editingFuel = entry
                                        showFuelSheet = true
                                    }
                                )
                            }

                            CarLogDestination.EXPENSES -> {
                                ExpensesScreen(
                                    uiState = uiState,
                                    onAddExpenseClick = {
                                        editingExpense = null
                                        showExpenseSheet = true
                                    },
                                    onEditExpenseClick = { entry ->
                                        editingExpense = entry
                                        showExpenseSheet = true
                                    }
                                )
                            }

                            CarLogDestination.MAINTENANCE -> {
                                MaintenanceScreen(
                                    uiState = uiState,
                                    onAddMaintenanceClick = {
                                        editingMaintenance = null
                                        showMaintenanceSheet = true
                                    },
                                    onEditMaintenanceClick = { schedule ->
                                        editingMaintenance = schedule
                                        showMaintenanceSheet = true
                                    },
                                    onCompleteMaintenanceClick = { schedule ->
                                        completingMaintenance = schedule
                                    }
                                )
                            }

                            CarLogDestination.SETTINGS -> {
                                SettingsScreen(
                                    uiState = uiState,
                                    onSaveProfile = { updated ->
                                        viewModel.saveVehicleProfile(updated)
                                    },
                                    onImportJsonClick = launchImportPicker,
                                    onExportJsonClick = launchExportPicker,
                                    onSignInGoogleClick = {
                                        val activity = context.findActivity()
                                        if (activity != null) {
                                            viewModel.signInWithGoogleForCloudSync(activity)
                                        } else {
                                            viewModel.notifyMessage("Unable to start Google Sign-In from current window.")
                                        }
                                    },
                                    onSyncNowClick = { viewModel.syncNow() },
                                    onSignOutClick = { viewModel.signOutToGuestMode(appContext) },
                                    onToggleNotifications = { enabled ->
                                        if (!enabled) {
                                            viewModel.setNotificationsEnabled(false, appContext)
                                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.setNotificationsEnabled(true, appContext)
                                        }
                                    },
                                    onPinQuickFuelShortcut = {
                                        pinQuickFuelShortcut(
                                            context = context,
                                            onFeedback = { msg -> viewModel.notifyMessage(msg) }
                                        )
                                    },
                                    onLaunchQuickFuelScan = {
                                        runWithCameraPermission { viewModel.startQuickFuelScan() }
                                    },
                                    onRequestClearData = { showClearDialog = true }
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        if (scanSession.cameraVisible) {
            FuelMultiShotCameraDialog(
                session = scanSession,
                profile = uiState.profile,
                onFrameCaptured = { bitmap -> viewModel.enqueueCapturedFrame(bitmap, appContext) },
                onCaptureError = { msg -> viewModel.reportCameraError(msg) },
                onDone = { viewModel.finishCameraCapture(appContext) },
                onCancel = { viewModel.cancelCameraSession() }
            )
        }
    }

    if (showFuelSheet && !scanSession.cameraVisible) {
        FuelEntrySheet(
            existing = editingFuel,
            latestOdometer = uiState.telemetry.latestOdometer,
            profile = uiState.profile,
            scanSession = scanSession,
            onOpenCamera = { currentDraft ->
                runWithCameraPermission { viewModel.openPopupCamera(currentDraft) }
            },
            onSyncDraft = { updatedDraft ->
                viewModel.syncPopupDraft(updatedDraft)
            },
            onDismiss = {
                viewModel.clearScanSession()
                showFuelSheet = false
            },
            onSave = { entry ->
                viewModel.clearScanSession()
                viewModel.saveFuelEntry(entry, appContext)
                showFuelSheet = false
            },
            onDelete = { recordKey ->
                viewModel.clearScanSession()
                viewModel.deleteFuelEntry(recordKey)
                showFuelSheet = false
            }
        )
    }

    if (showExpenseSheet) {
        ExpenseEntrySheet(
            existing = editingExpense,
            profile = uiState.profile,
            onDismiss = { showExpenseSheet = false },
            onSave = { entry ->
                viewModel.saveExpense(entry)
                showExpenseSheet = false
            },
            onDelete = { recordKey ->
                viewModel.deleteExpense(recordKey)
                showExpenseSheet = false
            }
        )
    }

    if (showMaintenanceSheet) {
        MaintenanceEntrySheet(
            existing = editingMaintenance,
            latestOdometer = uiState.telemetry.latestOdometer,
            profile = uiState.profile,
            onDismiss = { showMaintenanceSheet = false },
            onSave = { schedule ->
                viewModel.saveMaintenance(schedule, appContext)
                showMaintenanceSheet = false
            },
            onDelete = { recordKey ->
                viewModel.deleteMaintenance(recordKey)
                showMaintenanceSheet = false
            }
        )
    }

    completingMaintenance?.let { task ->
        CompleteMaintenanceSheet(
            schedule = task,
            latestOdometer = uiState.telemetry.latestOdometer,
            profile = uiState.profile,
            onDismiss = { completingMaintenance = null },
            onConfirm = { rollForward, cost, category, notes ->
                viewModel.completeMaintenance(
                    schedule = task,
                    rollForwardIfRecurring = rollForward,
                    optionalCost = cost,
                    optionalExpenseCategory = category,
                    optionalExpenseNotes = notes
                )
                completingMaintenance = null
            }
        )
    }

    uiState.pendingImportPreview?.let { previewPayload ->
        ImportBackupPreviewDialog(
            payload = previewPayload,
            hasExistingData = !uiState.isEmptyLogbook,
            onDismiss = { viewModel.dismissImportPreview() },
            onConfirm = { mode ->
                viewModel.confirmImportBackup(mode, appContext)
            }
        )
    }

    uiState.pendingSyncResolution?.let { pending ->
        SyncConflictResolutionDialog(
            summary = pending.summary,
            userEmail = pending.userEmail,
            onDismiss = { viewModel.dismissSyncResolution() },
            onResolve = { strategy ->
                viewModel.resolveCloudSyncConflict(strategy)
            }
        )
    }

    if (showClearDialog) {
        ConfirmClearLogbookDialog(
            isCloudSyncActive = uiState.cloudAccount.isSignedIn && uiState.profile.autoSyncEnabled,
            onDismiss = { showClearDialog = false },
            onConfirm = { alsoClearCloud ->
                showClearDialog = false
                viewModel.clearLocalLogbook(alsoClearCloud)
            }
        )
    }
}

@Composable
private fun OverviewSpeedDialFab(
    expanded: Boolean,
    onToggle: () -> Unit,
    onAddFuel: () -> Unit,
    onAddExpense: () -> Unit,
    onAddReminder: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpeedDialMiniAction(
                    label = "Reminder",
                    icon = Icons.Filled.Build,
                    onClick = onAddReminder,
                    tag = "quick_add_reminder"
                )
                SpeedDialMiniAction(
                    label = "Expense",
                    icon = Icons.Filled.AccountBalanceWallet,
                    onClick = onAddExpense,
                    tag = "quick_add_expense"
                )
                SpeedDialMiniAction(
                    label = "Fuel Fill-Up",
                    icon = Icons.Filled.LocalGasStation,
                    onClick = onAddFuel,
                    tag = "quick_add_fuel"
                )
            }
        }

        FloatingActionButton(
            onClick = onToggle,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("overview_quick_fab")
        ) {
            Icon(
                imageVector = if (expanded) Icons.Filled.Close else Icons.Filled.Add,
                contentDescription = if (expanded) "Close quick actions" else "Add log entry"
            )
        }
    }
}

@Composable
private fun SpeedDialMiniAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = MaterialTheme.shapes.small,
            shadowElevation = 2.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.testTag(tag)
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun pinQuickFuelShortcut(
    context: Context,
    onFeedback: (String) -> Unit
) {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
        onFeedback("Long-press the CarLog app icon on your home screen to use Quick Fuel Log.")
        return
    }
    val launchIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_QUICK_FUEL_SCAN
    }
    val shortcut = ShortcutInfoCompat.Builder(context, "quick_fuel_scan_pinned")
        .setShortLabel(context.getString(R.string.shortcut_quick_fuel_short))
        .setLongLabel(context.getString(R.string.shortcut_quick_fuel_long))
        .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_quick_fuel))
        .setIntent(launchIntent)
        .build()
    val requested = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    if (requested) {
        onFeedback("Quick Fuel Log shortcut requested on your home screen.")
    } else {
        onFeedback("Could not pin shortcut on this launcher.")
    }
}
