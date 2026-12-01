package com.arudorin.kepengpro

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.DebtType
import com.arudorin.kepengpro.core.time.PeriodResolver
import com.arudorin.kepengpro.feature.budget.BudgetScreen
import com.arudorin.kepengpro.feature.budget.BudgetSection
import com.arudorin.kepengpro.ui.theme.KepengTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class BudgetScreenMergeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val period = PeriodResolver.resolve(LocalDate.of(2026, 11, 15), 1)

    private fun render(
        section: BudgetSection = BudgetSection.BUDGET,
        onSectionSelected: (BudgetSection) -> Unit = {},
        debts: List<DebtEntity> = emptyList()
    ) {
        composeRule.setContent {
            KepengTheme {
                BudgetScreen(
                    currentPeriod = period,
                    budgets = emptyList<Budget>(),
                    totalBudget = null,
                    totalSpent = 0L,
                    categorySpends = emptyList(),
                    categories = emptyList(),
                    debts = debts,
                    accounts = emptyList(),
                    selectedSection = section,
                    onSectionSelected = onSectionSelected,
                    onUpsertBudget = {},
                    onDeleteBudget = {},
                    onCopyFromPrevious = {},
                    onAddDebt = {},
                    onDeleteDebt = {},
                    onRecordPayment = { _, _, _, _ -> }
                )
            }
        }
    }

    private val sampleDebt = DebtEntity(
        id = "d1",
        title = "Cicilan Motor",
        type = DebtType.CICILAN.name,
        totalAmount = 12_000_000L,
        paidAmount = 2_000_000L
    )

    @Test
    fun `merged screen shows title, obligation summary and both segments`() {
        render()

        composeRule.onNodeWithText("Anggaran & Kewajiban").assertIsDisplayed()
        composeRule.onNodeWithText("TOTAL KEWAJIBAN").assertIsDisplayed()
        composeRule.onNodeWithTag("segment_budget").assertIsDisplayed()
        composeRule.onNodeWithTag("segment_debt").assertIsDisplayed()
    }

    @Test
    fun `budget segment shows category budget section and budget fab`() {
        render(section = BudgetSection.BUDGET)

        composeRule.onNodeWithText("Anggaran Per Kategori").assertIsDisplayed()
        composeRule.onNodeWithTag("fab_add_budget").assertIsDisplayed()
    }

    @Test
    fun `debt segment lists obligations and swaps the fab target`() {
        render(section = BudgetSection.DEBT, debts = listOf(sampleDebt))

        composeRule.onNodeWithText("Cicilan Motor").assertIsDisplayed()
        composeRule.onNodeWithTag("fab_add_debt").assertIsDisplayed()
        composeRule.onNodeWithText("Anggaran Per Kategori").assertDoesNotExist()
    }

    @Test
    fun `tapping the debt segment reports the section change`() {
        var selected: BudgetSection? = null
        render(onSectionSelected = { selected = it })

        composeRule.onNodeWithTag("segment_debt").performClick()

        assertEquals(BudgetSection.DEBT, selected)
    }

    @Test
    fun `summary reflects outstanding debt total`() {
        render(debts = listOf(sampleDebt))

        // Sisa cicilan 12.000.000 - 2.000.000 = 10.000.000, tampil di total dan baris cicilan.
        composeRule.onAllNodesWithText("Rp 10.000.000").assertCountEquals(2)
    }
}
