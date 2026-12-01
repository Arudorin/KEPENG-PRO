package com.arudorin.kepengpro

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.DebtType
import com.arudorin.kepengpro.feature.debt.DebtFilter
import com.arudorin.kepengpro.feature.debt.calculateDebtTotals
import com.arudorin.kepengpro.feature.debt.filterDebts
import com.arudorin.kepengpro.navigation.MainTab
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetDebtMergeTest {

    private fun debt(
        id: String,
        type: DebtType,
        total: Long,
        paid: Long = 0L,
        settled: Boolean = false
    ) = DebtEntity(
        id = id,
        title = "Test $id",
        type = type.name,
        totalAmount = total,
        paidAmount = paid,
        isSettled = settled
    )

    private val sampleDebts = listOf(
        debt("h1", DebtType.HUTANG, total = 1_000_000L, paid = 250_000L),
        debt("h2", DebtType.HUTANG, total = 500_000L, paid = 500_000L, settled = true),
        debt("p1", DebtType.PIUTANG, total = 300_000L, paid = 100_000L),
        debt("c1", DebtType.CICILAN, total = 12_000_000L, paid = 2_000_000L),
        debt("c2", DebtType.CICILAN, total = 4_000_000L, paid = 1_000_000L)
    )

    @Test
    fun `totals only count outstanding balances of unsettled debts`() {
        val totals = calculateDebtTotals(sampleDebts)

        assertEquals(750_000L, totals.hutang)   // lunas tidak dihitung
        assertEquals(200_000L, totals.piutang)
        assertEquals(13_000_000L, totals.cicilan)
        assertEquals(13_950_000L, totals.total)
    }

    @Test
    fun `totals never go negative when overpaid`() {
        val overpaid = listOf(debt("x", DebtType.HUTANG, total = 100_000L, paid = 150_000L))

        assertEquals(0L, calculateDebtTotals(overpaid).hutang)
    }

    @Test
    fun `filter debts splits by type and ALL keeps every record`() {
        assertEquals(5, filterDebts(sampleDebts, DebtFilter.ALL).size)
        assertEquals(2, filterDebts(sampleDebts, DebtFilter.HUTANG).size)
        assertEquals(1, filterDebts(sampleDebts, DebtFilter.PIUTANG).size)
        assertEquals(2, filterDebts(sampleDebts, DebtFilter.CICILAN).size)
    }

    @Test
    fun `merged budget tab uses the Anggaran & Kewajiban label with credit card icon`() {
        assertEquals("Anggaran & Kewajiban", MainTab.BUDGET.label)
        assertEquals(Icons.Default.CreditCard, MainTab.BUDGET.icon)
    }
}
