package com.example

import com.example.domain.FinanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun orderFinancials_exactMillimesMath() {
        val fin = FinanceCalculator.calculateOrderFinancials(
            subtotalMillimes = 220_000L,
            packCostMillimes = 98_000L,
            clientFeeMillimes = 25_000L,
            courierCostMillimes = 25_000L,
            discountMillimes = 10_000L
        )
        assertEquals(235_000L, fin.totalClientPaysMillimes)
        assertEquals(123_000L, fin.totalCostsMillimes)
        assertEquals(112_000L, fin.netProfitMillimes)
    }

    @Test
    fun leftoverCalculation_exactPacksAndRemainingStock() {
        val row = FinanceCalculator.calculateLeftoverRow(
            perPackQty = 180,
            batchSize = 4,
            packSize = 5000,
            packPriceMillimes = 115_000L,
            currentStock = 4200
        )
        assertEquals(720, row.usedQty)
        assertEquals(1, row.packsOpened)
        assertEquals(4280, row.leftoverInOpenedPack)
        assertEquals(3480, row.remainingStock)
        assertFalse(row.isShortage)
        assertEquals(16_560L, row.lineCostMillimes)
    }

    @Test
    fun leftoverCalculation_detectsShortage() {
        val row = FinanceCalculator.calculateLeftoverRow(
            perPackQty = 70,
            batchSize = 7,
            packSize = 1000,
            packPriceMillimes = 120_000L,
            currentStock = 450
        )
        assertEquals(490, row.usedQty)
        assertEquals(-40, row.remainingStock)
        assertTrue(row.isShortage)
    }
}
