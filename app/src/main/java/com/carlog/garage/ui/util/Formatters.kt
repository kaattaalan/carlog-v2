package com.carlog.garage.ui.util

import com.carlog.garage.domain.model.DistanceUnit
import com.carlog.garage.domain.model.FuelUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Formatters {

    fun currency(amount: Double, symbol: String, showDecimalsWhenWhole: Boolean = false): String {
        val isWhole = abs(amount - amount.roundToLong()) < 0.005
        return if (isWhole && !showDecimalsWhenWhole) {
            "$symbol${String.format(Locale.getDefault(), "%,d", amount.roundToLong())}"
        } else {
            "$symbol${String.format(Locale.getDefault(), "%,.2f", amount)}"
        }
    }

    fun compactCurrency(amount: Double, symbol: String): String {
        return when {
            amount >= 100_000.0 -> "$symbol${String.format(Locale.getDefault(), "%.1fL", amount / 100_000.0)}"
            amount >= 10_000.0 -> "$symbol${String.format(Locale.getDefault(), "%.1fk", amount / 1_000.0)}"
            else -> currency(amount, symbol, showDecimalsWhenWhole = false)
        }
    }

    fun odometer(value: Double, unit: DistanceUnit): String {
        val isWhole = abs(value - value.roundToLong()) < 0.05
        val formatted = if (isWhole) {
            String.format(Locale.getDefault(), "%,d", value.roundToLong())
        } else {
            String.format(Locale.getDefault(), "%,.1f", value)
        }
        return "$formatted ${unit.shortLabel}"
    }

    fun fuelVolume(value: Double, unit: FuelUnit): String {
        return "${String.format(Locale.getDefault(), "%.2f", value)} ${unit.shortLabel}"
    }

    fun efficiency(value: Double, distanceUnit: DistanceUnit, fuelUnit: FuelUnit): String {
        val unitLabel = "${distanceUnit.shortLabel}/${fuelUnit.shortLabel}"
        return "${String.format(Locale.getDefault(), "%.2f", value)} $unitLabel"
    }

    fun efficiencyShort(value: Double): String {
        return String.format(Locale.getDefault(), "%.2f", value)
    }

    fun efficiencyUnit(distanceUnit: DistanceUnit, fuelUnit: FuelUnit): String {
        return "${distanceUnit.shortLabel}/${fuelUnit.shortLabel}"
    }

    fun dateMedium(epochMillis: Long): String {
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }

    fun dateTimeShort(epochMillis: Long): String {
        val formatter = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }

    fun backupFilename(vehicleName: String, nowMillis: Long = System.currentTimeMillis()): String {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMillis))
        val slug = vehicleName.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "vehicle" }
        return "carlog_${slug}_backup_$dateStamp.json"
    }
}
