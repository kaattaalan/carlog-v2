package com.carlog.garage.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carlog.garage.domain.model.DistanceUnit
import com.carlog.garage.domain.model.FuelUnit
import com.carlog.garage.domain.model.VehicleProfile
import com.carlog.garage.ui.state.CarLogUiState
import com.carlog.garage.ui.theme.TelemetryTextStyles
import com.carlog.garage.ui.util.Formatters
import com.example.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: CarLogUiState,
    onSaveProfile: (VehicleProfile) -> Unit,
    onImportJsonClick: () -> Unit,
    onExportJsonClick: () -> Unit,
    onSignInGoogleClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onPinQuickFuelShortcut: () -> Unit,
    onLaunchQuickFuelScan: () -> Unit,
    onRequestClearData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = uiState.profile
    val cloud = uiState.cloudAccount

    var vehicleName by remember(profile.vehicleName) { mutableStateOf(profile.vehicleName) }
    var currencySymbol by remember(profile.currencySymbol) { mutableStateOf(profile.currencySymbol) }
    var distanceUnit by remember(profile.distanceUnit) { mutableStateOf(profile.distanceUnit) }
    var fuelUnit by remember(profile.fuelUnit) { mutableStateOf(profile.fuelUnit) }

    val profileDirty = vehicleName.trim() != profile.vehicleName ||
        currencySymbol.trim() != profile.currencySymbol ||
        distanceUnit != profile.distanceUnit ||
        fuelUnit != profile.fuelUnit

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "cloud_sync_card") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (cloud.isSignedIn) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = if (cloud.isSignedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text(
                                    text = if (cloud.isSignedIn) "Cloud Sync Connected" else stringResource(R.string.cloud_guest_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (cloud.isSignedIn) {
                                        cloud.email.orEmpty().ifBlank { "Google Account" }
                                    } else {
                                        "Optional • Sign in only if you want cloud sync"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!cloud.isSignedIn) {
                            Text(
                                text = stringResource(R.string.cloud_guest_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = onSignInGoogleClick,
                                enabled = !cloud.syncing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("google_sign_in_button")
                            ) {
                                if (cloud.syncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Connecting...")
                                } else {
                                    Text(stringResource(R.string.action_sign_in_google))
                                }
                            }
                        } else {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Automatic Cloud Sync",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = cloud.lastSyncedAtMillis?.let {
                                            "Last synced ${Formatters.dateTimeShort(it)}"
                                        } ?: "Mirror changes automatically to Firestore",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = profile.autoSyncEnabled,
                                    onCheckedChange = { enabled ->
                                        onSaveProfile(
                                            profile.copy(
                                                autoSyncEnabled = enabled,
                                                syncEmail = cloud.email.orEmpty()
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("auto_sync_switch")
                                )
                            }

                            cloud.syncError?.let { errorMsg ->
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = errorMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onSyncNowClick,
                                    enabled = !cloud.syncing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sync_now_button")
                                ) {
                                    if (cloud.syncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_sync_now))
                                }

                                OutlinedButton(
                                    onClick = onSignOutClick,
                                    enabled = !cloud.syncing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("google_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_sign_out))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "backup_restore_card") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "JSON Backup & Restore",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Import or export your entire logbook (fuelLogs, expenses, maintenance, preferences) in portable JSON format. Works fully in Guest Mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onImportJsonClick,
                                enabled = !uiState.busyOperation,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_import_json_button")
                            ) {
                                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Import JSON")
                            }

                            FilledTonalButton(
                                onClick = onExportJsonClick,
                                enabled = !uiState.busyOperation,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_export_json_button")
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export JSON")
                            }
                        }
                    }
                }
            }

            item(key = "vehicle_profile_card") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsCar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Vehicle & Units",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        OutlinedTextField(
                            value = vehicleName,
                            onValueChange = { vehicleName = it.take(80) },
                            label = { Text("Vehicle Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_vehicle_name_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Currency Symbol",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf("₹", "$", "€", "£").forEach { symbol ->
                                    FilterChip(
                                        selected = currencySymbol == symbol,
                                        onClick = { currencySymbol = symbol },
                                        label = { Text(symbol, style = TelemetryTextStyles.InlineValue) }
                                    )
                                }
                                OutlinedTextField(
                                    value = currencySymbol,
                                    onValueChange = { currencySymbol = it.take(6) },
                                    singleLine = true,
                                    label = { Text("Custom") },
                                    modifier = Modifier.width(88.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Distance Unit",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                DistanceUnit.entries.forEachIndexed { index, unit ->
                                    SegmentedButton(
                                        selected = distanceUnit == unit,
                                        onClick = { distanceUnit = unit },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = DistanceUnit.entries.size
                                        )
                                    ) {
                                        Text(if (unit == DistanceUnit.KM) "Kilometers (km)" else "Miles (mi)")
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Fuel Unit",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                FuelUnit.entries.forEachIndexed { index, unit ->
                                    SegmentedButton(
                                        selected = fuelUnit == unit,
                                        onClick = { fuelUnit = unit },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = FuelUnit.entries.size
                                        )
                                    ) {
                                        Text(if (unit == FuelUnit.LITERS) "Liters (L)" else "Gallons (gal)")
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onSaveProfile(
                                    profile.copy(
                                        vehicleName = vehicleName.trim().ifBlank { "My Car" },
                                        currencySymbol = currencySymbol.trim().ifBlank { "₹" },
                                        distanceUnit = distanceUnit,
                                        fuelUnit = fuelUnit
                                    )
                                )
                            },
                            enabled = profileDirty,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_save_profile_button")
                        ) {
                            Text("Save Vehicle Preferences")
                        }
                    }
                }
            }

            item(key = "quick_fuel_shortcut_card") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_quick_shortcut_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_quick_shortcut_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onPinQuickFuelShortcut,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_pin_shortcut_button")
                            ) {
                                Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_pin_shortcut_action))
                            }
                            OutlinedButton(
                                onClick = onLaunchQuickFuelScan,
                                modifier = Modifier.testTag("settings_launch_quick_scan_button")
                            ) {
                                Text("Try Now")
                            }
                        }
                    }
                }
            }

            item(key = "notifications_card") {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Maintenance Alerts",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Notify when odometer or calendar reminders become due.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = profile.notificationsEnabled,
                            onCheckedChange = onToggleNotifications,
                            modifier = Modifier.testTag("settings_notifications_switch")
                        )
                    }
                }
            }

            item(key = "clear_data_card") {
                OutlinedButton(
                    onClick = onRequestClearData,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_clear_logbook_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear All Logbook Data")
                }
            }
        }
    }
}
