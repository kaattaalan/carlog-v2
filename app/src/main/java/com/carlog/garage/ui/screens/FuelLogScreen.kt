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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlog.garage.domain.analytics.FuelEntryMetrics
import com.carlog.garage.domain.model.FuelEntry
import com.carlog.garage.domain.model.VehicleProfile
import com.carlog.garage.ui.state.CarLogUiState
import com.carlog.garage.ui.state.FuelFilterMode
import com.carlog.garage.ui.theme.CarLogThemeExtras
import com.carlog.garage.ui.theme.TelemetryTextStyles
import com.carlog.garage.ui.util.Formatters
import com.example.R

@Composable
fun FuelLogScreen(
    uiState: CarLogUiState,
    onAddFuelClick: () -> Unit,
    onEditFuelClick: (FuelEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(FuelFilterMode.ALL) }

    val filteredMetrics = remember(uiState.fuelMetrics, searchQuery, filterMode) {
        uiState.fuelMetrics.filter { item ->
            val matchesFilter = when (filterMode) {
                FuelFilterMode.ALL -> true
                FuelFilterMode.FULL_TANK -> item.entry.fullTank
                FuelFilterMode.PARTIAL -> !item.entry.fullTank
            }
            val matchesQuery = searchQuery.isBlank() ||
                item.entry.notes.contains(searchQuery, ignoreCase = true) ||
                item.entry.odometer.toLong().toString().contains(searchQuery)
            matchesFilter && matchesQuery
        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "fuel_summary_strip") {
                FuelSummaryStrip(uiState = uiState)
            }

            if (uiState.fuelMetrics.isNotEmpty()) {
                item(key = "fuel_search_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search station or odometer...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fuel_search_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = filterMode == FuelFilterMode.ALL,
                                onClick = { filterMode = FuelFilterMode.ALL },
                                label = { Text("All (${uiState.fuelMetrics.size})") }
                            )
                            FilterChip(
                                selected = filterMode == FuelFilterMode.FULL_TANK,
                                onClick = { filterMode = FuelFilterMode.FULL_TANK },
                                label = { Text("Full Tank") }
                            )
                            FilterChip(
                                selected = filterMode == FuelFilterMode.PARTIAL,
                                onClick = { filterMode = FuelFilterMode.PARTIAL },
                                label = { Text("Partial") }
                            )
                        }
                    }
                }
            }

            if (uiState.fuelMetrics.isEmpty()) {
                item(key = "fuel_empty") {
                    EmptySectionCard(
                        icon = Icons.Filled.LocalGasStation,
                        title = stringResource(R.string.empty_fuel_title),
                        body = stringResource(R.string.empty_fuel_body),
                        actionLabel = stringResource(R.string.action_add_fuel),
                        onActionClick = onAddFuelClick
                    )
                }
            } else if (filteredMetrics.isEmpty()) {
                item(key = "fuel_no_match") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No fill-ups match your filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                items(
                    items = filteredMetrics,
                    key = { it.entry.recordKey }
                ) { metric ->
                    FuelLogItemCard(
                        metric = metric,
                        profile = uiState.profile,
                        onClick = { onEditFuelClick(metric.entry) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FuelSummaryStrip(uiState: CarLogUiState) {
    val profile = uiState.profile
    val t = uiState.telemetry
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
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SummaryMetricColumn(
                label = "Fuel Spend",
                value = Formatters.currency(t.totalFuelCost, profile.currencySymbol)
            )
            SummaryMetricColumn(
                label = "Volume",
                value = Formatters.fuelVolume(t.totalFuelVolume, profile.fuelUnit)
            )
            SummaryMetricColumn(
                label = "Avg Rate",
                value = t.averagePricePerUnit?.let {
                    "${Formatters.currency(it, profile.currencySymbol, true)}/${profile.fuelUnit.shortLabel}"
                } ?: "—"
            )
        }
    }
}

@Composable
private fun SummaryMetricColumn(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TelemetryTextStyles.InlineValue,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FuelLogItemCard(
    metric: FuelEntryMetrics,
    profile: VehicleProfile,
    onClick: () -> Unit
) {
    val entry = metric.entry
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("fuel_item_${entry.recordKey}"),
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = entry.notes.ifBlank { "Fuel Fill-Up" },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!entry.fullTank) {
                            Surface(
                                color = CarLogThemeExtras.colors.warningContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Partial",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CarLogThemeExtras.colors.onWarningContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = Formatters.dateMedium(entry.loggedAtMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.currency(entry.pricePaid, profile.currencySymbol),
                        style = TelemetryTextStyles.CardMetric,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${Formatters.currency(metric.pricePerUnit, profile.currencySymbol, true)}/${profile.fuelUnit.shortLabel}",
                        style = TelemetryTextStyles.CompactBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.odometer(entry.odometer, profile.distanceUnit),
                    style = TelemetryTextStyles.CompactBadge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                metric.distanceSincePrevious?.let { delta ->
                    Text(
                        text = "+${Formatters.odometer(delta, profile.distanceUnit)}",
                        style = TelemetryTextStyles.CompactBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = Formatters.fuelVolume(entry.fuelAdded, profile.fuelUnit),
                    style = TelemetryTextStyles.CompactBadge,
                    color = CarLogThemeExtras.colors.fuelAccent
                )

                if (metric.efficiency != null) {
                    Surface(
                        color = CarLogThemeExtras.colors.positiveContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        val suffix = if (metric.includedPartialFillCount > 0) "*" else ""
                        Text(
                            text = "${Formatters.efficiency(metric.efficiency, profile.distanceUnit, profile.fuelUnit)}$suffix",
                            style = TelemetryTextStyles.CompactBadge,
                            color = CarLogThemeExtras.colors.onPositiveContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmptySectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    onActionClick: () -> Unit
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(onClick = onActionClick) {
                Text(actionLabel)
            }
        }
    }
}
