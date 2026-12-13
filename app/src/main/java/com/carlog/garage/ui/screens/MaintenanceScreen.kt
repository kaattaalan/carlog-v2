package com.carlog.garage.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlog.garage.domain.analytics.EvaluatedMaintenance
import com.carlog.garage.domain.analytics.ReminderUrgency
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.domain.model.MaintenanceTaskType
import com.carlog.garage.domain.model.VehicleProfile
import com.carlog.garage.ui.state.CarLogUiState
import com.carlog.garage.ui.theme.CarLogThemeExtras
import com.carlog.garage.ui.theme.TelemetryTextStyles
import com.carlog.garage.ui.util.Formatters
import com.example.R

@Composable
fun MaintenanceScreen(
    uiState: CarLogUiState,
    onAddMaintenanceClick: () -> Unit,
    onEditMaintenanceClick: (MaintenanceSchedule) -> Unit,
    onCompleteMaintenanceClick: (MaintenanceSchedule) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = uiState.profile
    val evaluated = uiState.evaluatedMaintenance
    val urgent = evaluated.filter {
        it.urgency == ReminderUrgency.OVERDUE || it.urgency == ReminderUrgency.DUE_SOON
    }
    val upcoming = evaluated.filter { it.urgency == ReminderUrgency.UPCOMING }
    val completed = evaluated.filter { it.urgency == ReminderUrgency.COMPLETED }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "maintenance_overview_bar") {
                MaintenanceStatusBar(
                    overdueCount = evaluated.count { it.urgency == ReminderUrgency.OVERDUE },
                    dueSoonCount = evaluated.count { it.urgency == ReminderUrgency.DUE_SOON },
                    upcomingCount = upcoming.size,
                    latestOdometer = uiState.telemetry.latestOdometer,
                    profile = profile
                )
            }

            if (evaluated.isEmpty()) {
                item(key = "maintenance_empty") {
                    EmptySectionCard(
                        icon = Icons.Filled.Build,
                        title = stringResource(R.string.empty_maintenance_title),
                        body = stringResource(R.string.empty_maintenance_body),
                        actionLabel = stringResource(R.string.action_add_reminder),
                        onActionClick = onAddMaintenanceClick
                    )
                }
            } else {
                if (urgent.isNotEmpty()) {
                    item(key = "header_urgent") {
                        SectionTitleLabel("Needs Attention (${urgent.size})")
                    }
                    items(urgent, key = { it.schedule.recordKey }) { item ->
                        MaintenanceCard(
                            evaluated = item,
                            profile = profile,
                            onEditClick = { onEditMaintenanceClick(item.schedule) },
                            onCompleteClick = { onCompleteMaintenanceClick(item.schedule) }
                        )
                    }
                }

                if (upcoming.isNotEmpty()) {
                    item(key = "header_upcoming") {
                        SectionTitleLabel("Upcoming Schedule (${upcoming.size})")
                    }
                    items(upcoming, key = { it.schedule.recordKey }) { item ->
                        MaintenanceCard(
                            evaluated = item,
                            profile = profile,
                            onEditClick = { onEditMaintenanceClick(item.schedule) },
                            onCompleteClick = { onCompleteMaintenanceClick(item.schedule) }
                        )
                    }
                }

                if (completed.isNotEmpty()) {
                    item(key = "header_completed") {
                        SectionTitleLabel("Completed (${completed.size})")
                    }
                    items(completed, key = { it.schedule.recordKey }) { item ->
                        MaintenanceCard(
                            evaluated = item,
                            profile = profile,
                            onEditClick = { onEditMaintenanceClick(item.schedule) },
                            onCompleteClick = null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaintenanceStatusBar(
    overdueCount: Int,
    dueSoonCount: Int,
    upcomingCount: Int,
    latestOdometer: Double?,
    profile: VehicleProfile
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Service Schedule",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = latestOdometer?.let {
                        "Odo: ${Formatters.odometer(it, profile.distanceUnit)}"
                    } ?: "No odometer logged",
                    style = TelemetryTextStyles.CompactBadge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    label = "$overdueCount Overdue",
                    containerColor = if (overdueCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (overdueCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    label = "$dueSoonCount Due Soon",
                    containerColor = if (dueSoonCount > 0) CarLogThemeExtras.colors.warningContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (dueSoonCount > 0) CarLogThemeExtras.colors.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    label = "$upcomingCount On Track",
                    containerColor = CarLogThemeExtras.colors.positiveContainer,
                    contentColor = CarLogThemeExtras.colors.onPositiveContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionTitleLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
    )
}

@Composable
private fun MaintenanceCard(
    evaluated: EvaluatedMaintenance,
    profile: VehicleProfile,
    onEditClick: () -> Unit,
    onCompleteClick: (() -> Unit)?
) {
    val task = evaluated.schedule
    val (statusBg, statusFg, barColor) = when (evaluated.urgency) {
        ReminderUrgency.OVERDUE -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error
        )

        ReminderUrgency.DUE_SOON -> Triple(
            CarLogThemeExtras.colors.warningContainer,
            CarLogThemeExtras.colors.onWarningContainer,
            CarLogThemeExtras.colors.warningAccent
        )

        ReminderUrgency.UPCOMING -> Triple(
            CarLogThemeExtras.colors.positiveContainer,
            CarLogThemeExtras.colors.onPositiveContainer,
            CarLogThemeExtras.colors.positiveAccent
        )

        ReminderUrgency.COMPLETED -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.outline
        )
    }

    val targetLabel = when (task.taskType) {
        MaintenanceTaskType.DISTANCE ->
            "Due at ${Formatters.odometer(task.dueOdometer ?: 0.0, profile.distanceUnit)}"

        MaintenanceTaskType.TIME ->
            "Due on ${task.startDate ?: "Unscheduled"}"
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onEditClick)
            .testTag("maintenance_item_${task.recordKey}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (task.taskType == MaintenanceTaskType.DISTANCE) {
                                Icons.Filled.Speed
                            } else {
                                Icons.Filled.CalendarMonth
                            },
                            contentDescription = null,
                            tint = statusFg
                        )
                    }
                    Column {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = targetLabel,
                            style = TelemetryTextStyles.CompactBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = evaluated.statusLabel,
                        style = TelemetryTextStyles.CompactBadge,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (evaluated.urgency != ReminderUrgency.COMPLETED) {
                LinearProgressIndicator(
                    progress = { evaluated.progressFraction },
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = evaluated.repeatSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (onCompleteClick != null) {
                    FilledTonalButton(
                        onClick = onCompleteClick,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("complete_task_${task.recordKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_complete))
                    }
                }
            }
        }
    }
}
