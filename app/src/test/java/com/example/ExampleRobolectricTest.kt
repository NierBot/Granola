package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.WardaRepository
import com.example.data.local.WardaDatabase
import com.example.domain.AppLanguage
import com.example.domain.StockActionResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: WardaDatabase
    private lateinit var repo: WardaRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, WardaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = WardaRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun appName_isWardaCrunshy() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Warda's Crunshy", appName)
    }

    @Test
    fun transactionSafeStockDeductionAndRestoration_isIdempotent() = runBlocking {
        repo.ensureInitialized()

        val orders = repo.ordersFlow.first()
        val targetOrder = orders.first { it.orderCode == "#W-103" }
        assertFalse(targetOrder.stockDeducted)

        val componentsBefore = repo.componentsFlow.first().associateBy { it.name }
        val honeyBefore = componentsBefore.getValue("Wildflower Honey").quantityOnHand

        // First deduction succeeds
        val deduct1 = repo.deductStockForOrder(targetOrder.id, allowNegative = false)
        assertTrue(deduct1 is StockActionResult.Success)

        val componentsAfterDeduct = repo.componentsFlow.first().associateBy { it.name }
        val honeyAfterDeduct = componentsAfterDeduct.getValue("Wildflower Honey").quantityOnHand
        assertTrue(honeyAfterDeduct < honeyBefore)

        // Duplicate deduction is idempotent (no double deduction)
        val deduct2 = repo.deductStockForOrder(targetOrder.id, allowNegative = false)
        assertTrue(deduct2 is StockActionResult.Success)
        val honeyAfterDuplicate = repo.componentsFlow.first().associateBy { it.name }
            .getValue("Wildflower Honey").quantityOnHand
        assertEquals(honeyAfterDeduct, honeyAfterDuplicate)

        // Restore brings stock back to exact original quantity
        val restore1 = repo.restoreStockForOrder(targetOrder.id)
        assertTrue(restore1 is StockActionResult.Success)
        val honeyAfterRestore = repo.componentsFlow.first().associateBy { it.name }
            .getValue("Wildflower Honey").quantityOnHand
        assertEquals(honeyBefore, honeyAfterRestore)
    }

    @Test
    fun languageAndClearSampleData_persistsAcrossCalls() = runBlocking {
        repo.ensureInitialized()
        repo.setLanguage(AppLanguage.AR)
        assertEquals(AppLanguage.AR, repo.settingsFlow.first().language)

        repo.clearAllSampleData()
        assertTrue(repo.ordersFlow.first().isEmpty())
        assertTrue(repo.componentsFlow.first().isEmpty())
        assertEquals(AppLanguage.AR, repo.settingsFlow.first().language)
    }
}
