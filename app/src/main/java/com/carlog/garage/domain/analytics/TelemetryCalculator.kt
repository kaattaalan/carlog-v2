package com.carlog.garage.domain.analytics

import com.carlog.garage.domain.model.ExpenseEntry
import com.carlog.garage.domain.model.FuelEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FuelEntryMetrics(
    val entry: FuelEntry,
    val pricePerUnit: Double,
    val distanceSincePrevious: Double?,
    val efficiency: Double?,
    val includedPartialFillCount: Int
)

data class EfficiencyDataPoint(
    val timestampMillis: Long,
    val label: String,
    val efficiency: Double,
    val odometer: Double
)

data class MonthlySpendPoint(
    val monthKey: String,
    val monthLabel: String,
    val fuelCost: Double,
    val expenseCost: Double
) {
    val totalCost: Double get() = fuelCost + expenseCost
}

data class CategorySpendSummary(
    val category: String,
    val totalAmount: Double,
    val entryCount: Int,
    val shareFraction: Float
)

data class VehicleTelemetrySummary(
    val latestOdometer: Double?,
    val trackedDistance: Double,
    val averageEfficiency: Double?,
    val bestEfficiency: Double?,
    val worstEfficiency: Double?,
    val latestEfficiency: Double?,
    val totalFuelCost: Double,
    val totalFuelVolume: Double,
    val totalExpenseCost: Double,
    val totalRunningCost: Double,
    val costPerDistance: Double?,
    val latestPricePerUnit: Double?,
    val averagePricePerUnit: Double?,
    val efficiencyTrend: List<EfficiencyDataPoint>,
    val monthlySpend: List<MonthlySpendPoint>,
    val categoryBreakdown: List<CategorySpendSummary>
)

object TelemetryCalculator {

    /**
     * Computes per-entry metrics using tank-to-tank aggregation so intermediate partial top-ups
     * roll accurately into the next full-tank fill instead of producing misleading spikes.
     */
    fun computeFuelMetrics(entries: List<FuelEntry>): List<FuelEntryMetrics> {
        if (entries.isEmpty()) return emptyList()

        val chronological = entries.sortedWith(
            compareBy<FuelEntry> { it.odometer }.thenBy { it.loggedAtMillis }
        )

        val metricsByKey = LinkedHashMap<String, FuelEntryMetrics>(chronological.size)
        var lastFullOdometer: Double? = null
        var pendingFuelSinceFull = 0.0
        var pendingPartialCount = 0

        chronological.forEachIndexed { index, entry ->
            val previousEntry = chronological.getOrNull(index - 1)
            val tripDelta = previousEntry?.let { prev ->
                val delta = entry.odometer - prev.odometer
                if (delta >= 0.0) delta else null
            }
            val unitPrice = if (entry.fuelAdded > 0.0) entry.pricePaid / entry.fuelAdded else 0.0

            var segmentEfficiency: Double? = null
            var rolledPartials = 0

            if (entry.fullTank) {
                val previousFullOdo = lastFullOdometer
                if (previousFullOdo != null) {
                    val fullCycleDistance = entry.odometer - previousFullOdo
                    val fullCycleFuel = pendingFuelSinceFull + entry.fuelAdded
                    if (fullCycleDistance > 0.0 && fullCycleFuel > 0.0) {
                        val candidate = fullCycleDistance / fullCycleFuel
                        if (candidate in 1.0..99.0) {
                            segmentEfficiency = candidate
                            rolledPartials = pendingPartialCount
                        }
                    }
                }
                lastFullOdometer = entry.odometer
                pendingFuelSinceFull = 0.0
                pendingPartialCount = 0
            } else {
                if (lastFullOdometer != null) {
                    pendingFuelSinceFull += entry.fuelAdded
                    pendingPartialCount += 1
                }
            }

            metricsByKey[entry.recordKey] = FuelEntryMetrics(
                entry = entry,
                pricePerUnit = unitPrice,
                distanceSincePrevious = tripDelta,
                efficiency = segmentEfficiency,
                includedPartialFillCount = rolledPartials
            )
        }

        return entries
            .sortedWith(compareByDescending<FuelEntry> { it.loggedAtMillis }.thenByDescending { it.odometer })
            .mapNotNull { metricsByKey[it.recordKey] }
    }

    fun computeSummary(
        fuelEntries: List<FuelEntry>,
        expenses: List<ExpenseEntry>
    ): VehicleTelemetrySummary {
        val metricsDescending = computeFuelMetrics(fuelEntries)
        val chronological = fuelEntries.sortedWith(
            compareBy<FuelEntry> { it.odometer }.thenBy { it.loggedAtMillis }
        )

        val latestOdometer = chronological.lastOrNull()?.odometer
        val firstOdometer = chronological.firstOrNull()?.odometer
        val trackedDistance = if (latestOdometer != null && firstOdometer != null) {
            (latestOdometer - firstOdometer).coerceAtLeast(0.0)
        } else {
            0.0
        }

        val totalFuelCost = fuelEntries.sumOf { it.pricePaid }
        val totalFuelVolume = fuelEntries.sumOf { it.fuelAdded }
        val totalExpenseCost = expenses.sumOf { it.amount }
        val totalRunningCost = totalFuelCost + totalExpenseCost

        // Compute overall weighted tank-to-tank efficiency between first full fill and last full fill
        val fullEntries = chronological.filter { it.fullTank }
        val weightedAvgEfficiency = if (fullEntries.size >= 2) {
            val firstFull = fullEntries.first()
            val lastFull = fullEntries.last()
            val distance = lastFull.odometer - firstFull.odometer
            val fuelBetween = chronological
                .filter { it.odometer > firstFull.odometer && it.odometer <= lastFull.odometer }
                .sumOf { it.fuelAdded }
            if (distance > 0.0 && fuelBetween > 0.0) distance / fuelBetween else null
        } else {
            null
        }

        val segmentEfficiencies = metricsDescending.mapNotNull { it.efficiency }
        val averageEfficiency = weightedAvgEfficiency ?: segmentEfficiencies.takeIf { it.isNotEmpty() }?.average()
        val bestEfficiency = segmentEfficiencies.maxOrNull()
        val worstEfficiency = segmentEfficiencies.minOrNull()
        val latestEfficiency = segmentEfficiencies.firstOrNull()

        val costPerDistance = if (trackedDistance > 0.0) {
            // Exclude initial baseline fill cost when computing per-km fuel+expense rate
            val baselineFuelCost = chronological.firstOrNull()?.pricePaid ?: 0.0
            val runningSinceBaseline = (totalFuelCost - baselineFuelCost).coerceAtLeast(0.0) + totalExpenseCost
            if (runningSinceBaseline > 0.0) runningSinceBaseline / trackedDistance else totalRunningCost / trackedDistance
        } else {
            null
        }

        val latestPricePerUnit = metricsDescending.firstOrNull()?.pricePerUnit?.takeIf { it > 0.0 }
        val averagePricePerUnit = if (totalFuelVolume > 0.0) totalFuelCost / totalFuelVolume else null

        val shortDateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        val efficiencyTrend = metricsDescending
            .reversed()
            .filter { it.efficiency != null }
            .takeLast(14)
            .map { metric ->
                EfficiencyDataPoint(
                    timestampMillis = metric.entry.loggedAtMillis,
                    label = shortDateFmt.format(Date(metric.entry.loggedAtMillis)),
                    efficiency = metric.efficiency!!,
                    odometer = metric.entry.odometer
                )
            }

        val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthLabelFmt = SimpleDateFormat("MMM yy", Locale.getDefault())
        val fuelByMonth = mutableMapOf<String, Double>()
        val expenseByMonth = mutableMapOf<String, Double>()
        val monthLabels = mutableMapOf<String, String>()

        fuelEntries.forEach { entry ->
            val date = Date(entry.loggedAtMillis)
            val key = monthKeyFmt.format(date)
            fuelByMonth[key] = (fuelByMonth[key] ?: 0.0) + entry.pricePaid
            monthLabels.putIfAbsent(key, monthLabelFmt.format(date))
        }
        expenses.forEach { entry ->
            val date = Date(entry.loggedAtMillis)
            val key = monthKeyFmt.format(date)
            expenseByMonth[key] = (expenseByMonth[key] ?: 0.0) + entry.amount
            monthLabels.putIfAbsent(key, monthLabelFmt.format(date))
        }

        val monthlySpend = (fuelByMonth.keys + expenseByMonth.keys)
            .sorted()
            .takeLast(6)
            .map { key ->
                MonthlySpendPoint(
                    monthKey = key,
                    monthLabel = monthLabels[key] ?: key,
                    fuelCost = fuelByMonth[key] ?: 0.0,
                    expenseCost = expenseByMonth[key] ?: 0.0
                )
            }

        val categoryBreakdown = if (totalExpenseCost > 0.0) {
            expenses
                .groupBy { it.category.ifBlank { "Other" } }
                .map { (category, list) ->
                    val sum = list.sumOf { it.amount }
                    CategorySpendSummary(
                        category = category,
                        totalAmount = sum,
                        entryCount = list.size,
                        shareFraction = (sum / totalExpenseCost).toFloat().coerceIn(0f, 1f)
                    )
                }
                .sortedByDescending { it.totalAmount }
        } else {
            emptyList()
        }

        return VehicleTelemetrySummary(
            latestOdometer = latestOdometer,
            trackedDistance = trackedDistance,
            averageEfficiency = averageEfficiency,
            bestEfficiency = bestEfficiency,
            worstEfficiency = worstEfficiency,
            latestEfficiency = latestEfficiency,
            totalFuelCost = totalFuelCost,
            totalFuelVolume = totalFuelVolume,
            totalExpenseCost = totalExpenseCost,
            totalRunningCost = totalRunningCost,
            costPerDistance = costPerDistance,
            latestPricePerUnit = latestPricePerUnit,
            averagePricePerUnit = averagePricePerUnit,
            efficiencyTrend = efficiencyTrend,
            monthlySpend = monthlySpend,
            categoryBreakdown = categoryBreakdown
        )
    }

    /**
     * Infers full-tank vs partial top-up status when importing backup logs that do not carry
     * an explicit fullTank boolean.
     */
    fun inferFullTankFlags(rawEntries: List<FuelEntry>): List<FuelEntry> {
        if (rawEntries.isEmpty()) return emptyList()
        val sortedVolumes = rawEntries.map { it.fuelAdded }.sorted()
        val referenceFull = sortedVolumes[(sortedVolumes.size * 0.75).toInt().coerceAtMost(sortedVolumes.lastIndex)]
        val threshold = referenceFull * 0.45

        return rawEntries.map { entry ->
            val noteLower = entry.notes.lowercase(Locale.ROOT)
            val explicitlyFull = noteLower.contains("full")
            val explicitlyPartial = noteLower.contains("partial")
            val inferredFull = when {
                explicitlyFull -> true
                explicitlyPartial -> false
                referenceFull >= 15.0 && entry.fuelAdded < threshold -> false
                else -> true
            }
            entry.copy(fullTank = inferredFull)
        }
    }
}
