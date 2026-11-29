package com.example.util

import com.example.data.model.BillingBreakdown
import com.example.data.model.BusinessSettings
import com.example.data.model.ParkingEntry
import com.example.data.model.PricingPlan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

object BillingEngine {
    fun findPlan(plans: List<PricingPlan>, vehicleType: String): PricingPlan {
        val active = plans.filter { it.active }
        return active.firstOrNull { it.vehicleType == vehicleType }
            ?: if (vehicleType == "Bus" || vehicleType == "Truck") {
                active.firstOrNull { it.vehicleType == "Commercial Vehicle" }
            } else {
                null
            }
            ?: active.firstOrNull { it.vehicleType == "Four Wheeler" }
            ?: active.firstOrNull()
            ?: PricingPlan(name = "Standard Fallback", vehicleType = vehicleType)
    }

    fun calculate(
        entry: ParkingEntry,
        plans: List<PricingPlan>,
        settings: BusinessSettings,
        customExitMillis: Long? = null,
        discount: Long = 0L
    ): BillingBreakdown {
        val plan = findPlan(plans, entry.vehicleType)
        val entryTs = entry.entryTimestampMillis
        val exitTs = customExitMillis ?: System.currentTimeMillis()
        val diffMs = max(0L, exitTs - entryTs)
        val totalMinutes = diffMs / 60000L

        var baseCharge = 0L
        var additionalCharges = 0L
        var overnightCharge = 0L
        var billableHours = 0L

        when (entry.parkingType) {
            "Daily Parking" -> {
                val days = max(1L, ceil(totalMinutes / 1440.0).toLong())
                billableHours = days * 24L
                val rate = if (plan.dailyRate > 0) plan.dailyRate else max(plan.maxDailyCharge, 200L)
                baseCharge = rate * days
            }
            "Monthly Parking" -> {
                billableHours = max(1L, ceil(totalMinutes / 60.0).toLong())
                baseCharge = if (plan.monthlyRate > 0) plan.monthlyRate else 3000L
            }
            else -> {
                val grace = plan.graceMinutes
                if (totalMinutes <= grace && totalMinutes >= 0L) {
                    billableHours = 0L
                    baseCharge = 0L
                } else {
                    billableHours = if (plan.roundUpHour) {
                        max(1L, ceil(totalMinutes / 60.0).toLong())
                    } else {
                        max(1L, (totalMinutes / 60.0).roundToLong())
                    }
                    baseCharge = plan.firstHourRate
                    if (billableHours > 1L) {
                        additionalCharges = (billableHours - 1L) * plan.additionalHourRate
                    }
                    val subtotal = baseCharge + additionalCharges
                    val days = max(1L, ceil(billableHours / 24.0).toLong())
                    val maxCap = (if (plan.maxDailyCharge > 0) plan.maxDailyCharge else 999999L) * days
                    if (subtotal > maxCap) {
                        baseCharge = maxCap
                        additionalCharges = 0L
                    }
                }
            }
        }

        val dayFmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        if (dayFmt.format(Date(entryTs)) != dayFmt.format(Date(exitTs)) &&
            totalMinutes >= 360L &&
            entry.parkingType == "Hourly Parking"
        ) {
            overnightCharge = plan.overnightCharge
        }

        val safeDiscount = max(0L, discount)
        val gross = max(0L, baseCharge + additionalCharges + overnightCharge - safeDiscount)
        val taxAmount = ((gross * settings.taxPercent) / 100.0).roundToLong()
        val finalAmount = max(0L, gross + taxAmount)

        return BillingBreakdown(
            plan = plan,
            entryMillis = entryTs,
            exitMillis = exitTs,
            totalMinutes = totalMinutes,
            billableHours = billableHours,
            baseCharge = baseCharge,
            additionalCharges = additionalCharges,
            overnightCharge = overnightCharge,
            discount = safeDiscount,
            taxAmount = taxAmount,
            finalAmount = finalAmount
        )
    }

    fun formatDuration(mins: Long): String {
        if (mins < 1L) return "Just entered"
        val d = mins / 1440L
        val h = (mins % 1440L) / 60L
        val m = mins % 60L
        return buildList {
            if (d > 0) add("${d}d")
            if (h > 0) add("${h}h")
            add("${m}m")
        }.joinToString(" ")
    }

    fun formatDateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "—"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun formatTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "—"
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))
    }
}
