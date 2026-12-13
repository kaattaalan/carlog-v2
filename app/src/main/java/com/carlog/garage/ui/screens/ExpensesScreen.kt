package com.carlog.garage.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CarRepair
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.ui.components.ExpenseCategoryBreakdownCard
import com.carlog.garage.ui.state.CarLogUiState
import com.carlog.garage.ui.theme.TelemetryTextStyles
import com.carlog.garage.ui.util.Formatters
import com.example.R

@Composable
fun ExpensesScreen(
    uiState: CarLogUiState,
    onAddExpenseClick: () -> Unit,
    onEditExpenseClick: (ExpenseEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = uiState.profile
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(uiState.expenses) {
        uiState.expenses.map { it.category }.distinct().sorted()
    }
    val filteredExpenses = remember(uiState.expenses, selectedCategory) {
        if (selectedCategory == null) uiState.expenses
        else uiState.expenses.filter { it.category.equals(selectedCategory, ignoreCase = true) }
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
            item(key = "expense_total_header") {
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
                        Column {
                            Text(
                                text = "Non-Fuel Vehicle Expenses",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.currency(uiState.telemetry.totalExpenseCost, profile.currencySymbol),
                                style = TelemetryTextStyles.HeroMetric,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${uiState.expenses.size} entries",
                            style = TelemetryTextStyles.CompactBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (uiState.telemetry.categoryBreakdown.isNotEmpty()) {
                item(key = "category_breakdown") {
                    ExpenseCategoryBreakdownCard(
                        categories = uiState.telemetry.categoryBreakdown,
                        currencySymbol = profile.currencySymbol
                    )
                }
            }

            if (availableCategories.size > 1) {
                item(key = "category_filter_row") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("All") }
                            )
                        }
                        items(availableCategories) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    selectedCategory = if (selectedCategory == category) null else category
                                },
                                label = { Text(category) }
                            )
                        }
                    }
                }
            }

            if (uiState.expenses.isEmpty()) {
                item(key = "expenses_empty") {
                    EmptySectionCard(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = stringResource(R.string.empty_expenses_title),
                        body = stringResource(R.string.empty_expenses_body),
                        actionLabel = stringResource(R.string.action_add_expense),
                        onActionClick = onAddExpenseClick
                    )
                }
            } else {
                items(
                    items = filteredExpenses,
                    key = { it.recordKey }
                ) { entry ->
                    ExpenseRowCard(
                        entry = entry,
                        currencySymbol = profile.currencySymbol,
                        onClick = { onEditExpenseClick(entry) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseRowCard(
    entry: ExpenseEntry,
    currencySymbol: String,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("expense_item_${entry.recordKey}"),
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIconFor(entry.category),
                    contentDescription = entry.category,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.notes.ifBlank { entry.category },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.category} • ${Formatters.dateMedium(entry.loggedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = Formatters.currency(entry.amount, currencySymbol),
                style = TelemetryTextStyles.CardMetric,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun categoryIconFor(category: String): ImageVector {
    return when (category.lowercase()) {
        "repair" -> Icons.Filled.CarRepair
        "service" -> Icons.Filled.Build
        "insurance" -> Icons.Filled.Security
        "wash" -> Icons.Filled.LocalCarWash
        "toll" -> Icons.Filled.Toll
        "parking" -> Icons.Filled.LocalParking
        "accessories" -> Icons.Filled.ShoppingBag
        else -> Icons.AutoMirrored.Filled.ReceiptLong
    }
}
