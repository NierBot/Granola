package com.example.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Financial & production math helper in MAD using BigDecimal and integer millimes (1 MAD = 1000 millimes)
 * to avoid IEEE-754 floating-point precision drift across order totals, pack costs, and inventory math.
 */
object FinanceCalculator {
    const val MILLIMES_PER_MAD = 1000L
    private val BD_1000 = BigDecimal(MILLIMES_PER_MAD)
    private val MC = MathContext(12, RoundingMode.HALF_UP)

    fun madToMillimes(mad: BigDecimal): Long =
        mad.multiply(BD_1000).setScale(0, RoundingMode.HALF_UP).longValueExact()

    fun parseMadInputToMillimes(input: String): Long? {
        val cleaned = input.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        return runCatching {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            madToMillimes(bd)
        }.getOrNull()
    }

    fun millimesToBigDecimal(millimes: Long): BigDecimal =
        BigDecimal(millimes).divide(BD_1000, 4, RoundingMode.HALF_UP)

    fun formatMad(millimes: Long, decimals: Int = 0, showPlus: Boolean = false): String {
        val bd = BigDecimal(millimes).divide(BD_1000, decimals, RoundingMode.HALF_UP)
        val sign = when {
            showPlus && millimes > 0 -> "+"
            else -> ""
        }
        val formatted = if (decimals == 0) {
            String.format(java.util.Locale.US, "%,d", bd.toLong())
        } else {
            bd.setScale(decimals, RoundingMode.HALF_UP).toPlainString()
        }
        return "$sign$formatted"
    }

    fun formatMadCompact(millimes: Long, showPlus: Boolean = false): String {
        val bd = BigDecimal(millimes).divide(BD_1000, 2, RoundingMode.HALF_UP).stripTrailingZeros()
        val scale = bd.scale().coerceAtLeast(0)
        return if (scale == 0) {
            formatMad(millimes, decimals = 0, showPlus = showPlus)
        } else {
            formatMad(millimes, decimals = scale.coerceAtMost(2), showPlus = showPlus)
        }
    }

    /**
     * Exact unit cost per gram/ml/piece in BigDecimal MAD (e.g. 115 MAD / 5000g = 0.023 MAD/g).
     */
    fun componentUnitCostMad(packPriceMillimes: Long, packSize: Int): BigDecimal {
        if (packSize <= 0) return BigDecimal.ZERO
        val priceMad = millimesToBigDecimal(packPriceMillimes)
        return priceMad.divide(BigDecimal(packSize), 6, RoundingMode.HALF_UP)
    }

    fun componentLineCostMillimes(
        quantityUsed: Int,
        packPriceMillimes: Long,
        packSize: Int
    ): Long {
        if (packSize <= 0 || quantityUsed <= 0) return 0L
        val cost = BigDecimal(packPriceMillimes)
            .multiply(BigDecimal(quantityUsed), MC)
            .divide(BigDecimal(packSize), 0, RoundingMode.HALF_UP)
        return cost.longValueExact()
    }

    data class OrderFinancials(
        val totalClientPaysMillimes: Long,
        val totalCostsMillimes: Long,
        val netProfitMillimes: Long
    )

    fun calculateOrderFinancials(
        subtotalMillimes: Long,
        packCostMillimes: Long,
        clientFeeMillimes: Long,
        courierCostMillimes: Long,
        discountMillimes: Long
    ): OrderFinancials {
        val totalClientPays = maxOf(0L, subtotalMillimes + clientFeeMillimes - discountMillimes)
        val totalCosts = packCostMillimes + courierCostMillimes
        val netProfit = totalClientPays - totalCosts
        return OrderFinancials(
            totalClientPaysMillimes = totalClientPays,
            totalCostsMillimes = totalCosts,
            netProfitMillimes = netProfit
        )
    }

    data class LeftoverRowCalc(
        val usedQty: Int,
        val packsOpened: Int,
        val leftoverInOpenedPack: Int,
        val remainingStock: Int,
        val lineCostMillimes: Long,
        val isShortage: Boolean
    )

    fun calculateLeftoverRow(
        perPackQty: Int,
        batchSize: Int,
        packSize: Int,
        packPriceMillimes: Long,
        currentStock: Int
    ): LeftoverRowCalc {
        val used = perPackQty * batchSize
        val safePackSize = packSize.coerceAtLeast(1)
        val packsOpened = if (used == 0) 0 else ceil(used.toDouble() / safePackSize.toDouble()).toInt()
        val leftoverInPack = (packsOpened * safePackSize) - used
        val remStock = currentStock - used
        val lineCost = componentLineCostMillimes(used, packPriceMillimes, safePackSize)
        return LeftoverRowCalc(
            usedQty = used,
            packsOpened = packsOpened,
            leftoverInOpenedPack = leftoverInPack,
            remainingStock = remStock,
            lineCostMillimes = lineCost,
            isShortage = remStock < 0
        )
    }

    fun calculateMaxBuildable(items: List<Pair<Int, Int>>): Int {
        // Pair<stockOnHand, requiredPerUnit>
        if (items.isEmpty()) return 0
        var minBuildable = Int.MAX_VALUE
        for ((stock, req) in items) {
            if (req <= 0) continue
            val canMake = floor(stock.coerceAtLeast(0).toDouble() / req.toDouble()).toInt()
            if (canMake < minBuildable) minBuildable = canMake
        }
        return if (minBuildable == Int.MAX_VALUE) 0 else minBuildable
    }

    fun calculateMarginPercent(sellPriceMillimes: Long, unitCostMillimes: Long): BigDecimal {
        if (sellPriceMillimes <= 0L) return BigDecimal.ZERO
        val profit = BigDecimal(sellPriceMillimes - unitCostMillimes)
        return profit
            .multiply(BigDecimal(100), MC)
            .divide(BigDecimal(sellPriceMillimes), 1, RoundingMode.HALF_UP)
    }
}
