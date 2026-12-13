package com.carlog.garage.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carlog.garage.data.remote.FuelFormDraft
import com.carlog.garage.domain.analytics.MaintenanceEvaluator
import com.carlog.garage.domain.model.ExpenseCategoryPreset
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.MaintenanceTaskType
import com.carlog.garage.domain.model.RepeatTimeUnit
import com.carlog.garage.domain.model.VehicleProfile
import com.carlog.garage.ui.state.FuelScanMode
import com.carlog.garage.ui.state.FuelScanSessionState
import com.carlog.garage.ui.theme.TelemetryTextStyles
import com.carlog.garage.ui.util.Formatters
import com.example.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuelEntrySheet(
    existing: FuelEntry?,
    latestOdometer: Double?,
    profile: VehicleProfile,
    scanSession: FuelScanSessionState,
    onOpenCamera: (FuelFormDraft) -> Unit,
    onSyncDraft: (FuelFormDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: (FuelEntry) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialSessionDraft = if (scanSession.active && scanSession.mode == FuelScanMode.POPUP_REVIEW) {
        scanSession.draft
    } else {
        null
    }

    var odometerText by remember(existing) {
        mutableStateOf(
            initialSessionDraft?.odometerText
                ?: existing?.odometer?.let { formatEditableNumber(it) }.orEmpty()
        )
    }
    var fuelText by remember(existing) {
        mutableStateOf(
            initialSessionDraft?.fuelText
                ?: existing?.fuelAdded?.let { formatEditableNumber(it) }.orEmpty()
        )
    }
    var priceText by remember(existing) {
        mutableStateOf(
            initialSessionDraft?.priceText
                ?: existing?.pricePaid?.let { formatEditableNumber(it) }.orEmpty()
        )
    }
    var notesText by remember(existing) {
        mutableStateOf(initialSessionDraft?.notesText ?: existing?.notes.orEmpty())
    }
    var fullTank by remember(existing) {
        mutableStateOf(initialSessionDraft?.fullTank ?: existing?.fullTank ?: true)
    }
    var loggedAtMillis by remember(existing) {
        mutableLongStateOf(
            initialSessionDraft?.loggedAtMillis
                ?: existing?.loggedAtMillis
                ?: System.currentTimeMillis()
        )
    }
    var dateCustomizedByUser by remember(existing) {
        mutableStateOf(initialSessionDraft?.dateCustomizedByUser ?: (existing != null))
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun currentDraft(): FuelFormDraft = FuelFormDraft(
        odometerText = odometerText,
        fuelText = fuelText,
        priceText = priceText,
        notesText = notesText,
        fullTank = fullTank,
        loggedAtMillis = loggedAtMillis,
        dateCustomizedByUser = dateCustomizedByUser
    )

    // Live-apply values returned by background multi-shot scans into empty popup fields
    LaunchedEffect(scanSession.draft, scanSession.completedCount) {
        if (scanSession.active && scanSession.mode == FuelScanMode.POPUP_REVIEW) {
            val scanned = scanSession.draft
            if (odometerText.isBlank() && scanned.odometerText.isNotBlank()) {
                odometerText = scanned.odometerText
                validationError = null
            }
            if (fuelText.isBlank() && scanned.fuelText.isNotBlank()) {
                fuelText = scanned.fuelText
                validationError = null
            }
            if (priceText.isBlank() && scanned.priceText.isNotBlank()) {
                priceText = scanned.priceText
                validationError = null
            }
            if (notesText.isBlank() && scanned.notesText.isNotBlank()) {
                notesText = scanned.notesText
            }
            if (!dateCustomizedByUser && scanned.loggedAtMillis != loggedAtMillis && scanned.loggedAtMillis > 0L) {
                loggedAtMillis = scanned.loggedAtMillis
            }
        }
    }

    val parsedFuel = fuelText.toDoubleOrNull()
    val parsedPrice = priceText.toDoubleOrNull()
    val liveUnitPrice = if (parsedFuel != null && parsedFuel > 0.0 && parsedPrice != null && parsedPrice >= 0.0) {
        parsedPrice / parsedFuel
    } else null

    val popupSessionActive = scanSession.active && scanSession.mode == FuelScanMode.POPUP_REVIEW
    val inFlightCount = if (popupSessionActive) scanSession.inFlightCount else 0
    val scanStatus = if (popupSessionActive) scanSession.statusMessage else null
    val scanError = if (popupSessionActive) scanSession.errorMessage else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Log Fuel Fill-Up" else "Edit Fuel Fill-Up",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = { onOpenCamera(currentDraft()) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fuel_camera_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoCamera,
                        contentDescription = stringResource(R.string.fuel_scan_camera_cd)
                    )
                }
            }

            AnimatedVisibility(visible = inFlightCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fuel_scan_progress_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (inFlightCount == 1) {
                                stringResource(R.string.fuel_scan_reading)
                            } else {
                                "Reading $inFlightCount photos in background…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !scanError.isNullOrBlank() && inFlightCount == 0) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fuel_scan_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = scanError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onOpenCamera(currentDraft()) },
                            modifier = Modifier.testTag("fuel_scan_retry_button")
                        ) {
                            Text(
                                text = stringResource(R.string.fuel_scan_retry),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !scanStatus.isNullOrBlank() && inFlightCount == 0 && scanError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fuel_scan_success_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = scanStatus.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = odometerText,
                onValueChange = {
                    odometerText = it
                    validationError = null
                    onSyncDraft(currentDraft())
                },
                label = { Text("Odometer (${profile.distanceUnit.shortLabel})") },
                supportingText = latestOdometer?.let { last ->
                    { Text("Last recorded: ${Formatters.odometer(last, profile.distanceUnit)}") }
                },
                leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fuel_odometer_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = fuelText,
                    onValueChange = {
                        fuelText = it
                        validationError = null
                        onSyncDraft(currentDraft())
                    },
                    label = { Text("Fuel (${profile.fuelUnit.shortLabel})") },
                    leadingIcon = { Icon(Icons.Filled.LocalGasStation, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fuel_volume_input")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        validationError = null
                        onSyncDraft(currentDraft())
                    },
                    label = { Text("Total (${profile.currencySymbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fuel_price_input")
                )
            }

            if (liveUnitPrice != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Unit Rate",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "${Formatters.currency(liveUnitPrice, profile.currencySymbol, true)} / ${profile.fuelUnit.shortLabel}",
                            style = TelemetryTextStyles.InlineValue,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Full Tank Fill-Up",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Turn off for partial top-ups so efficiency rolls into the next full tank.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = fullTank,
                    onCheckedChange = {
                        fullTank = it
                        onSyncDraft(currentDraft())
                    },
                    modifier = Modifier.testTag("fuel_full_tank_switch")
                )
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fuel_date_button")
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Date: ${Formatters.dateMedium(loggedAtMillis)}")
            }

            OutlinedTextField(
                value = notesText,
                onValueChange = {
                    notesText = it.take(500)
                    onSyncDraft(currentDraft())
                },
                label = { Text("Station / Notes (optional)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fuel_notes_input")
            )

            validationError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(existing.recordKey) },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("fuel_delete_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete fuel log")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val odo = odometerText.toDoubleOrNull()
                        val fuel = fuelText.toDoubleOrNull()
                        val price = priceText.toDoubleOrNull()
                        when {
                            odo == null || odo < 0.0 || odo > 10_000_000.0 -> {
                                validationError = "Enter a valid odometer reading."
                            }

                            fuel == null || fuel <= 0.0 || fuel > 10_000.0 -> {
                                validationError = "Enter a valid fuel quantity greater than zero."
                            }

                            price == null || price < 0.0 || price > 10_000_000.0 -> {
                                validationError = "Enter a valid total price paid."
                            }

                            else -> {
                                val updated = existing?.copy(
                                    odometer = odo,
                                    fuelAdded = fuel,
                                    pricePaid = price,
                                    loggedAtMillis = loggedAtMillis,
                                    notes = notesText.trim(),
                                    fullTank = fullTank,
                                    updatedAtMillis = System.currentTimeMillis()
                                ) ?: FuelEntry(
                                    odometer = odo,
                                    fuelAdded = fuel,
                                    pricePaid = price,
                                    loggedAtMillis = loggedAtMillis,
                                    notes = notesText.trim(),
                                    fullTank = fullTank
                                )
                                onSave(updated)
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("fuel_save_button")
                ) {
                    Text(if (existing == null) "Save Fill-Up" else "Update")
                }
            }
        }
    }

    if (showDatePicker) {
        SimpleDatePickerModal(
            initialMillis = loggedAtMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { selected ->
                loggedAtMillis = selected
                dateCustomizedByUser = true
                onSyncDraft(currentDraft())
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseEntrySheet(
    existing: ExpenseEntry?,
    profile: VehicleProfile,
    onDismiss: () -> Unit,
    onSave: (ExpenseEntry) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember(existing) {
        mutableStateOf(existing?.amount?.let { formatEditableNumber(it) }.orEmpty())
    }
    var selectedCategory by remember(existing) {
        mutableStateOf(existing?.category ?: ExpenseCategoryPreset.REPAIR.label)
    }
    var notesText by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var loggedAtMillis by remember(existing) {
        mutableLongStateOf(existing?.loggedAtMillis ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Add Vehicle Expense" else "Edit Expense",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; validationError = null },
                label = { Text("Amount (${profile.currencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input")
            )

            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ExpenseCategoryPreset.allLabels.forEach { category ->
                    FilterChip(
                        selected = selectedCategory.equals(category, ignoreCase = true),
                        onClick = { selectedCategory = category },
                        label = { Text(category) }
                    )
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_date_button")
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Date: ${Formatters.dateMedium(loggedAtMillis)}")
            }

            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it.take(500) },
                label = { Text("Description / Notes") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_notes_input")
            )

            validationError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(existing.recordKey) },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("expense_delete_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete expense")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val amount = amountText.toDoubleOrNull()
                        if (amount == null || amount <= 0.0 || amount > 100_000_000.0) {
                            validationError = "Enter an amount greater than zero."
                            return@Button
                        }
                        val updated = existing?.copy(
                            amount = amount,
                            category = selectedCategory,
                            notes = notesText.trim(),
                            loggedAtMillis = loggedAtMillis,
                            updatedAtMillis = System.currentTimeMillis()
                        ) ?: ExpenseEntry(
                            amount = amount,
                            category = selectedCategory,
                            notes = notesText.trim(),
                            loggedAtMillis = loggedAtMillis
                        )
                        onSave(updated)
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("expense_save_button")
                ) {
                    Text(if (existing == null) "Save Expense" else "Update")
                }
            }
        }
    }

    if (showDatePicker) {
        SimpleDatePickerModal(
            initialMillis = loggedAtMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { selected ->
                loggedAtMillis = selected
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaintenanceEntrySheet(
    existing: MaintenanceSchedule?,
    latestOdometer: Double?,
    profile: VehicleProfile,
    onDismiss: () -> Unit,
    onSave: (MaintenanceSchedule) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleText by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var taskType by remember(existing) {
        mutableStateOf(existing?.taskType ?: MaintenanceTaskType.DISTANCE)
    }
    var dueOdometerText by remember(existing) {
        mutableStateOf(
            existing?.dueOdometer?.let { formatEditableNumber(it) }
                ?: latestOdometer?.let { formatEditableNumber(it + 10_000.0) }.orEmpty()
        )
    }
    var repeatDistanceText by remember(existing) {
        mutableStateOf(existing?.repeatDistance?.let { formatEditableNumber(it) } ?: "10000")
    }
    var startDateIso by remember(existing) {
        mutableStateOf(
            existing?.startDate ?: MaintenanceEvaluator.formatIsoDate(System.currentTimeMillis())
        )
    }
    var repeatIntervalText by remember(existing) {
        mutableStateOf(existing?.repeatInterval?.toString() ?: "1")
    }
    var repeatUnit by remember(existing) {
        mutableStateOf(existing?.repeatUnit ?: RepeatTimeUnit.YEARS)
    }
    var notesText by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Add Maintenance Reminder" else "Edit Reminder",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it.take(120); validationError = null },
                label = { Text("Task Title (e.g. Periodic Service, Insurance)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("maintenance_title_input")
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = taskType == MaintenanceTaskType.DISTANCE,
                    onClick = { taskType = MaintenanceTaskType.DISTANCE; validationError = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("maintenance_type_distance")
                ) {
                    Text("Distance (${profile.distanceUnit.shortLabel})")
                }
                SegmentedButton(
                    selected = taskType == MaintenanceTaskType.TIME,
                    onClick = { taskType = MaintenanceTaskType.TIME; validationError = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("maintenance_type_time")
                ) {
                    Text("Calendar Date")
                }
            }

            if (taskType == MaintenanceTaskType.DISTANCE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = dueOdometerText,
                        onValueChange = { dueOdometerText = it; validationError = null },
                        label = { Text("Due at (${profile.distanceUnit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("maintenance_due_odo_input")
                    )
                    OutlinedTextField(
                        value = repeatDistanceText,
                        onValueChange = { repeatDistanceText = it; validationError = null },
                        label = { Text("Repeat every") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("maintenance_repeat_dist_input")
                    )
                }
            } else {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("maintenance_date_button")
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Due Date: $startDateIso")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = repeatIntervalText,
                        onValueChange = { repeatIntervalText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Repeat") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.6f)
                            .testTag("maintenance_repeat_interval_input")
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1.4f)) {
                        RepeatTimeUnit.entries.forEachIndexed { idx, unit ->
                            SegmentedButton(
                                selected = repeatUnit == unit,
                                onClick = { repeatUnit = unit },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = RepeatTimeUnit.entries.size
                                )
                            ) {
                                Text(unit.pluralLabel.replaceFirstChar { it.uppercase() })
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it.take(500) },
                label = { Text("Service Notes / Policy No. (optional)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("maintenance_notes_input")
            )

            validationError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(existing.recordKey) },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("maintenance_delete_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete reminder")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmedTitle = titleText.trim()
                        if (trimmedTitle.isEmpty()) {
                            validationError = "Enter a reminder title."
                            return@Button
                        }

                        if (taskType == MaintenanceTaskType.DISTANCE) {
                            val dueOdo = dueOdometerText.toDoubleOrNull()
                            val repeatDist = repeatDistanceText.toDoubleOrNull() ?: 0.0
                            if (dueOdo == null || dueOdo < 0.0 || dueOdo > 10_000_000.0) {
                                validationError = "Enter a valid due odometer reading."
                                return@Button
                            }
                            val updated = existing?.copy(
                                title = trimmedTitle,
                                taskType = MaintenanceTaskType.DISTANCE,
                                notes = notesText.trim(),
                                dueOdometer = dueOdo,
                                repeatDistance = repeatDist.coerceIn(0.0, 1_000_000.0),
                                startDate = null,
                                repeatInterval = null,
                                repeatUnit = null,
                                updatedAtMillis = System.currentTimeMillis()
                            ) ?: MaintenanceSchedule(
                                title = trimmedTitle,
                                taskType = MaintenanceTaskType.DISTANCE,
                                notes = notesText.trim(),
                                dueOdometer = dueOdo,
                                repeatDistance = repeatDist.coerceIn(0.0, 1_000_000.0)
                            )
                            onSave(updated)
                        } else {
                            if (MaintenanceEvaluator.parseIsoDateToStartOfDay(startDateIso) == null) {
                                validationError = "Select a valid due date."
                                return@Button
                            }
                            val interval = (repeatIntervalText.toIntOrNull() ?: 0).coerceIn(0, 1000)
                            val updated = existing?.copy(
                                title = trimmedTitle,
                                taskType = MaintenanceTaskType.TIME,
                                notes = notesText.trim(),
                                dueOdometer = null,
                                repeatDistance = null,
                                startDate = startDateIso,
                                repeatInterval = interval,
                                repeatUnit = if (interval > 0) repeatUnit else null,
                                updatedAtMillis = System.currentTimeMillis()
                            ) ?: MaintenanceSchedule(
                                title = trimmedTitle,
                                taskType = MaintenanceTaskType.TIME,
                                notes = notesText.trim(),
                                startDate = startDateIso,
                                repeatInterval = interval,
                                repeatUnit = if (interval > 0) repeatUnit else null
                            )
                            onSave(updated)
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("maintenance_save_button")
                ) {
                    Text(if (existing == null) "Save Reminder" else "Update")
                }
            }
        }
    }

    if (showDatePicker) {
        val currentMillis = MaintenanceEvaluator.parseIsoDateToStartOfDay(startDateIso)
            ?: System.currentTimeMillis()
        SimpleDatePickerModal(
            initialMillis = currentMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { millis ->
                startDateIso = MaintenanceEvaluator.formatIsoDate(millis)
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompleteMaintenanceSheet(
    schedule: MaintenanceSchedule,
    latestOdometer: Double?,
    profile: VehicleProfile,
    onDismiss: () -> Unit,
    onConfirm: (
        rollForward: Boolean,
        optionalCost: Double?,
        expenseCategory: String,
        expenseNotes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isRecurring = remember(schedule) { MaintenanceEvaluator.isRecurring(schedule) }
    var rollForward by remember(schedule) { mutableStateOf(isRecurring) }
    var logExpense by remember { mutableStateOf(false) }
    var costText by remember { mutableStateOf("") }
    var notesText by remember(schedule) { mutableStateOf(schedule.title) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val nextPreview = remember(schedule, latestOdometer) {
        if (!isRecurring) null
        else MaintenanceEvaluator.rollForwardSchedule(schedule, latestOdometer)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Complete \"${schedule.title}\"",
                style = MaterialTheme.typography.headlineSmall
            )

            if (isRecurring && nextPreview != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Schedule Next Cycle",
                            style = MaterialTheme.typography.titleSmall
                        )
                        val nextTarget = when (nextPreview.taskType) {
                            MaintenanceTaskType.DISTANCE ->
                                "Next due at ${Formatters.odometer(nextPreview.dueOdometer ?: 0.0, profile.distanceUnit)}"

                            MaintenanceTaskType.TIME ->
                                "Next due on ${nextPreview.startDate.orEmpty()}"
                        }
                        Text(
                            text = nextTarget,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = rollForward,
                        onCheckedChange = { rollForward = it },
                        modifier = Modifier.testTag("complete_roll_forward_switch")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Also Record Expense",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Add the service or renewal bill directly to your expense ledger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = logExpense,
                    onCheckedChange = { logExpense = it; validationError = null },
                    modifier = Modifier.testTag("complete_log_expense_switch")
                )
            }

            if (logExpense) {
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it; validationError = null },
                    label = { Text("Amount Paid (${profile.currencySymbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("complete_expense_cost_input")
                )
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it.take(500) },
                    label = { Text("Expense Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            validationError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val parsedCost = if (logExpense) costText.toDoubleOrNull() else null
                        if (logExpense && (parsedCost == null || parsedCost <= 0.0)) {
                            validationError = "Enter a valid expense amount or disable expense logging."
                            return@Button
                        }
                        val category = when {
                            schedule.title.contains("insurance", ignoreCase = true) ->
                                ExpenseCategoryPreset.INSURANCE.label

                            schedule.title.contains("puc", ignoreCase = true) ->
                                ExpenseCategoryPreset.PUC_TAX.label

                            else -> ExpenseCategoryPreset.SERVICE.label
                        }
                        onConfirm(rollForward, parsedCost, category, notesText.trim())
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("complete_confirm_button")
                ) {
                    Text(if (rollForward && isRecurring) "Complete & Schedule" else "Mark Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleDatePickerModal(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onConfirm(state.selectedDateMillis ?: initialMillis)
            }) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = state)
    }
}

private fun formatEditableNumber(value: Double): String {
    return if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        value.toString()
    }
}
