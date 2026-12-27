package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Sunday consignment economics for resold gorditas:
 * - Supplier cost: $14.00 per sold piece (consignment: leftover pieces are NOT paid).
 * - Owner profit:  $8.00 per sold piece (minus any manual rounding discounts).
 * - Customer price: $22.00 per piece ($14 cost + $8 profit).
 *
 * On Sundays, the income saved in `/transactions` stores ONLY the owner's profit
 * (not the total customer sale amount).
 */
data class SundayConsignmentBreakdown(
    val soldPieces: Long,
    val leftoverPieces: Long,
    val totalSaleAmount: Double,
    val supplierPayableAmount: Double,
    val myProfitAmount: Double,
    val manualDiscountAmount: Double = 0.0
)

object SundayConsignmentCalculator {
    const val COST_PER_PIECE = 14.0
    const val PROFIT_PER_PIECE = 8.0
    const val SALE_PRICE_PER_PIECE = 22.0

    fun isSunday(dateMillis: Long): Boolean {
        if (dateMillis <= 0L) return false
        val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    }

    fun isSundayDateKey(dateKey: String): Boolean {
        if (dateKey.isBlank()) return false
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return false
            val cal = Calendar.getInstance().apply { time = parsed }
            cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        }.getOrDefault(false)
    }

    fun calculate(
        soldPieces: Long,
        leftoverPieces: Long = 0L,
        manualDiscountAmount: Double = 0.0,
        actualSaleRevenue: Double? = null
    ): SundayConsignmentBreakdown {
        val safeSold = soldPieces.coerceAtLeast(0L)
        val safeLeftover = leftoverPieces.coerceAtLeast(0L)
        val safeDiscount = manualDiscountAmount.coerceAtLeast(0.0)

        val supplierPayable = round2(safeSold * COST_PER_PIECE)
        val myProfit = round2((safeSold * PROFIT_PER_PIECE - safeDiscount).coerceAtLeast(0.0))
        val grossSale = round2(
            (actualSaleRevenue ?: (safeSold * SALE_PRICE_PER_PIECE - safeDiscount)).coerceAtLeast(0.0)
        )

        return SundayConsignmentBreakdown(
            soldPieces = safeSold,
            leftoverPieces = safeLeftover,
            totalSaleAmount = grossSale,
            supplierPayableAmount = supplierPayable,
            myProfitAmount = myProfit,
            manualDiscountAmount = safeDiscount
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
