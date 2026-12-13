package com.carlog.garage.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlog.garage.domain.analytics.EvaluatedMaintenance
import com.carlog.garage.domain.analytics.ReminderUrgency
import com.carlog.garage.domain.model.MaintenanceSchedule
import com.carlog.garage.ui.components.EfficiencyTrendChartCard
import com.carlog.garage.ui.components.MonthlySpendChartCard
import com.carlog.garage.ui.state.CarLogDestination
import com.carlog.garage.ui.state.CarLogUiState
import com.carlog.garage.ui.theme.CarLogThemeExtras
import com.carlog.garage.ui.theme.TelemetryTextStyles
import com.carlog.garage.ui.util.Formatters
import com.example.R

@Composable
fun OverviewScreen(
    uiState: CarLogUiState,
    onImportJsonClick: () -> Unit,
    onAddFuelClick: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onAddMaintenanceClick: () -> Unit,
    onCompleteMaintenanceClick: (MaintenanceSchedule) -> Unit,
    onNavigate: (CarLogDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = uiState.profile
    val telemetry = uiState.telemetry
    val urgentTasks = uiState.evaluatedMaintenance.filter {
        it.urgency == ReminderUrgency.OVERDUE || it.urgency == ReminderUrgency.DUE_SOON
    }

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
            item(key = "vehicle_hero") {
                VehicleHeroCard(
                    uiState = uiState,
                    onCloudStatusClick = { onNavigate(CarLogDestination.SETTINGS) }
                )
            }

            if (uiState.isEmptyLogbook) {
                item(key = "empty_onboarding") {
                    EmptyLogbookOnboardingCard(
                        onImportJsonClick = onImportJsonClick,
                        onAddFuelClick = onAddFuelClick,
                        onAddExpenseClick = onAddExpenseClick,
                        onAddMaintenanceClick = onAddMaintenanceClick
                    )
                }
            } else {
                item(key = "telemetry_deck") {
                    TelemetryKpiDeck(uiState = uiState)
                }

                if (urgentTasks.isNotEmpty()) {
                    item(key = "urgent_maintenance") {
                        AttentionNeededSection(
                            urgentTasks = urgentTasks,
                            onCompleteClick = onCompleteMaintenanceClick,
                            onViewAllClick = { onNavigate(CarLogDestination.MAINTENANCE) }
                        )
                    }
                }

                item(key = "efficiency_chart") {
                    EfficiencyTrendChartCard(
                        points = telemetry.efficiencyTrend,
                        averageEfficiency = telemetry.averageEfficiency,
                        bestEfficiency = telemetry.bestEfficiency,
                        worstEfficiency = telemetry.worstEfficiency,
                        distanceUnit = profile.distanceUnit,
                        fuelUnit = profile.fuelUnit
                    )
                }

                item(key = "monthly_spend_chart") {
                    MonthlySpendChartCard(
                        months = telemetry.monthlySpend,
                        currencySymbol = profile.currencySymbol
                    )
                }

                if (uiState.fuelMetrics.isNotEmpty()) {
                    item(key = "recent_fills") {
                        RecentFillsPreviewCard(
                            uiState = uiState,
                            onViewAllClick = { onNavigate(CarLogDestination.FUEL) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleHeroCard(
    uiState: CarLogUiState,
    onCloudStatusClick: () -> Unit
) {
    val profile = uiState.profile
    val telemetry = uiState.telemetry
    val cloud = uiState.cloudAccount
    val gradStart = CarLogThemeExtras.colors.heroGradientStart
    val gradEnd = CarLogThemeExtras.colors.heroGradientEnd

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
        ) {
            // Subtle instrument dial arcs in background
            Canvas(modifier = Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.92f, size.height * 0.25f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.minDimension * 0.65f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.04f),
                    radius = size.minDimension * 0.95f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsCar,
                                contentDescription = "Active vehicle",
                                tint = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = profile.vehicleName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${uiState.fuelMetrics.size} fills • ${uiState.expenses.size} expenses",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onCloudStatusClick)
                            .testTag("hero_cloud_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (cloud.isSignedIn) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    cloud.isSignedIn && profile.autoSyncEnabled -> stringResource(R.string.cloud_synced_badge)
                                    cloud.isSignedIn -> stringResource(R.string.cloud_connected_badge)
                                    else -> stringResource(R.string.guest_mode_badge)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "CURRENT ODOMETER",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                        Text(
                            text = telemetry.latestOdometer?.let {
                                Formatters.odometer(it, profile.distanceUnit)
                            } ?: "— ${profile.distanceUnit.shortLabel}",
                            style = TelemetryTextStyles.HeroMetric,
                            color = Color.White
                        )
                    }

                    if (telemetry.trackedDistance > 0.0) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "TRACKED",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                            Text(
                                text = "+${Formatters.odometer(telemetry.trackedDistance, profile.distanceUnit)}",
                                style = TelemetryTextStyles.InlineValue,
                                color = Color(0xFF93C5FD)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLogbookOnboardingCard(
    onImportJsonClick: () -> Unit,
    onAddFuelClick: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onAddMaintenanceClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Text(
                text = stringResource(R.string.empty_logbook_title),
                style = MaterialTheme.typography.headlineSmall
            )

            Text(
                text = stringResource(R.string.empty_logbook_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onImportJsonClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_import_json_button")
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_import_json))
            }

            FilledTonalButton(
                onClick = onAddFuelClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_log_fuel_button")
            ) {
                Icon(Icons.Filled.LocalGasStation, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_log_first_fill))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onAddExpenseClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Expense")
                }
                OutlinedButton(
                    onClick = onAddMaintenanceClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reminder")
                }
            }
        }
    }
}

@Composable
private fun TelemetryKpiDeck(uiState: CarLogUiState) {
    val profile = uiState.profile
    val t = uiState.telemetry
    val effUnit = Formatters.efficiencyUnit(profile.distanceUnit, profile.fuelUnit)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiMetricCard(
                title = "Avg Efficiency",
                value = t.averageEfficiency?.let { Formatters.efficiencyShort(it) } ?: "—",
                unit = effUnit,
                subtitle = t.latestEfficiency?.let { "Last ${Formatters.efficiencyShort(it)} $effUnit" }
                    ?: "Needs 2 full fills",
                icon = Icons.Filled.Speed,
                accentColor = CarLogThemeExtras.colors.positiveAccent,
                containerTint = CarLogThemeExtras.colors.positiveContainer,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                title = "Cost / ${profile.distanceUnit.shortLabel}",
                value = t.costPerDistance?.let {
                    Formatters.currency(it, profile.currencySymbol, true)
                } ?: "—",
                unit = "/${profile.distanceUnit.shortLabel}",
                subtitle = "Fuel + expenses",
                icon = Icons.Filled.Route,
                accentColor = MaterialTheme.colorScheme.primary,
                containerTint = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiMetricCard(
                title = "Total Spend",
                value = Formatters.currency(t.totalRunningCost, profile.currencySymbol),
                unit = "",
                subtitle = "Fuel ${Formatters.compactCurrency(t.totalFuelCost, profile.currencySymbol)} • Other ${Formatters.compactCurrency(t.totalExpenseCost, profile.currencySymbol)}",
                icon = Icons.Filled.AccountBalanceWallet,
                accentColor = CarLogThemeExtras.colors.fuelAccent,
                containerTint = CarLogThemeExtras.colors.fuelContainer,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                title = "Fuel Rate",
                value = t.latestPricePerUnit?.let {
                    Formatters.currency(it, profile.currencySymbol, true)
                } ?: "—",
                unit = "/${profile.fuelUnit.shortLabel}",
                subtitle = "Total ${Formatters.fuelVolume(t.totalFuelVolume, profile.fuelUnit)}",
                icon = Icons.Filled.LocalGasStation,
                accentColor = MaterialTheme.colorScheme.tertiary,
                containerTint = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    unit: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    containerTint: Color,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(containerTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = value,
                    style = TelemetryTextStyles.CardMetric,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (unit.isNotBlank()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AttentionNeededSection(
    urgentTasks: List<EvaluatedMaintenance>,
    onCompleteClick: (MaintenanceSchedule) -> Unit,
    onViewAllClick: () -> Unit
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Service Attention",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                TextButton(onClick = onViewAllClick) {
                    Text("View All")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            urgentTasks.take(3).forEach { evaluated ->
                val isOverdue = evaluated.urgency == ReminderUrgency.OVERDUE
                val badgeBg = if (isOverdue) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    CarLogThemeExtras.colors.warningContainer
                }
                val badgeFg = if (isOverdue) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    CarLogThemeExtras.colors.onWarningContainer
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = evaluated.schedule.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = badgeBg,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = evaluated.statusLabel,
                                        style = TelemetryTextStyles.CompactBadge,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        FilledTonalButton(
                            onClick = { onCompleteClick(evaluated.schedule) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Done")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentFillsPreviewCard(
    uiState: CarLogUiState,
    onViewAllClick: () -> Unit
) {
    val profile = uiState.profile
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
                    text = "Recent Fill-Ups",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onViewAllClick) {
                    Text("Fuel Log")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            uiState.fuelMetrics.take(3).forEach { metric ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = metric.entry.notes.ifBlank { "Fuel Fill-Up" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.dateMedium(metric.entry.loggedAtMillis)} • ${Formatters.odometer(metric.entry.odometer, profile.distanceUnit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.currency(metric.entry.pricePaid, profile.currencySymbol),
                            style = TelemetryTextStyles.InlineValue,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = metric.efficiency?.let {
                                Formatters.efficiency(it, profile.distanceUnit, profile.fuelUnit)
                            } ?: Formatters.fuelVolume(metric.entry.fuelAdded, profile.fuelUnit),
                            style = TelemetryTextStyles.CompactBadge,
                            color = if (metric.efficiency != null) {
                                CarLogThemeExtras.colors.positiveAccent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}
