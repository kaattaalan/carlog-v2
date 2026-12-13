package com.carlog.garage.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.carlog.garage.domain.model.BackupPayload
import com.carlog.garage.domain.model.ImportMode
import com.carlog.garage.domain.model.SyncConflictSummary
import com.carlog.garage.domain.model.SyncResolutionStrategy
import com.carlog.garage.ui.theme.TelemetryTextStyles

@Composable
fun ImportBackupPreviewDialog(
    payload: BackupPayload,
    hasExistingData: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (ImportMode) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import CarLog Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Backup file verified. Review what will be restored:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        payload.profile?.let { prof ->
                            SummaryRow(
                                label = "Vehicle",
                                value = "${prof.vehicleName} (${prof.currencySymbol} • ${prof.distanceUnit.shortLabel}/${prof.fuelUnit.shortLabel})"
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        SummaryRow("Fuel Logs", "${payload.fuelLogs.size}")
                        SummaryRow("Expenses", "${payload.expenses.size}")
                        SummaryRow("Maintenance Reminders", "${payload.maintenance.size}")
                    }
                }

                if (hasExistingData) {
                    Text(
                        text = "Choose Merge to keep current entries alongside this backup, or Replace to overwrite your logbook.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasExistingData) {
                    OutlinedButton(
                        onClick = { onConfirm(ImportMode.MERGE) },
                        modifier = Modifier.testTag("import_merge_button")
                    ) {
                        Text("Merge")
                    }
                }
                Button(
                    onClick = { onConfirm(ImportMode.REPLACE) },
                    modifier = Modifier.testTag("import_replace_button")
                ) {
                    Text(if (hasExistingData) "Replace" else "Import Now")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SyncConflictResolutionDialog(
    summary: SyncConflictSummary,
    userEmail: String,
    onDismiss: () -> Unit,
    onResolve: (SyncResolutionStrategy) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sync Local & Cloud Data") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Both this device and $userEmail already contain CarLog entries. How would you like to sync?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SummaryRow(
                            "On This Device",
                            "${summary.localFuelCount} fuel • ${summary.localExpenseCount} exp • ${summary.localMaintenanceCount} tasks"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SummaryRow(
                            "In Cloud Account",
                            "${summary.cloudFuelCount} fuel • ${summary.cloudExpenseCount} exp • ${summary.cloudMaintenanceCount} tasks"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = { onResolve(SyncResolutionStrategy.MERGE_BOTH) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_merge_button")
                ) {
                    Text("Merge Both (Recommended)")
                }
                OutlinedButton(
                    onClick = { onResolve(SyncResolutionStrategy.PUSH_LOCAL_TO_CLOUD) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_push_local_button")
                ) {
                    Text("Use Device Data (Overwrite Cloud)")
                }
                OutlinedButton(
                    onClick = { onResolve(SyncResolutionStrategy.PULL_CLOUD_TO_LOCAL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_pull_cloud_button")
                ) {
                    Text("Use Cloud Data (Overwrite Device)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
        }
    )
}

@Composable
fun ConfirmClearLogbookDialog(
    isCloudSyncActive: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (alsoClearCloud: Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear Logbook Data?") },
        text = {
            Text(
                text = if (isCloudSyncActive) {
                    "This removes all fuel logs, expenses, and maintenance reminders from this device and your synced cloud logbook. Export a JSON backup first if you want a copy."
                } else {
                    "This removes all fuel logs, expenses, and maintenance reminders stored on this device. Export a JSON backup first if you want a copy."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(isCloudSyncActive) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_clear_logbook_button")
            ) {
                Text("Clear All")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TelemetryTextStyles.CompactBadge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
