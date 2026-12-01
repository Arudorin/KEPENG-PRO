package com.arudorin.kepengpro.feature.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.CategorySpend
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.money.MoneyFormatter
import com.arudorin.kepengpro.core.money.MoneyParser
import com.arudorin.kepengpro.core.time.FinancialPeriod
import com.arudorin.kepengpro.core.ui.CategoryGlyph
import com.arudorin.kepengpro.core.ui.EmptyStateView
import com.arudorin.kepengpro.feature.debt.AddDebtWizard
import com.arudorin.kepengpro.feature.debt.DebtFilter
import com.arudorin.kepengpro.feature.debt.DebtFilterChips
import com.arudorin.kepengpro.feature.debt.DebtItemCard
import com.arudorin.kepengpro.feature.debt.PaymentDialog
import com.arudorin.kepengpro.feature.debt.calculateDebtTotals
import com.arudorin.kepengpro.feature.debt.filterDebts
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.AuroraButton
import com.arudorin.kepengpro.ui.theme.AuroraGradient
import com.arudorin.kepengpro.ui.theme.AuroraMeter
import com.arudorin.kepengpro.ui.theme.GlassFillHero
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
import com.arudorin.kepengpro.ui.theme.ScreenHeader
import com.arudorin.kepengpro.ui.theme.SectionLabel
import com.arudorin.kepengpro.ui.theme.StrokeAccentStrong
import com.arudorin.kepengpro.ui.theme.StrokeSubtle
import com.arudorin.kepengpro.ui.theme.SurfaceContainerHigh
import com.arudorin.kepengpro.ui.theme.TacticalMint
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.WarningAmber
import com.arudorin.kepengpro.ui.theme.accentFill
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

/** Dua mode internal tab "Anggaran & Kewajiban". */
enum class BudgetSection(val label: String) {
    BUDGET("Anggaran"),
    DEBT("Hutang/Piutang/Cicilan")
}

/**
 * Tab gabungan "Anggaran & Kewajiban".
 *
 * Satu layar, satu FAB, dua mode:
 *  - [BudgetSection.BUDGET]  -> anggaran total + anggaran per kategori untuk periode aktif.
 *  - [BudgetSection.DEBT]    -> daftar hutang, piutang, dan cicilan (data tetap di Room).
 *
 * Ringkasan total kewajiban selalu tampil di header agar kedua mode punya konteks yang sama.
 */
@Composable
fun BudgetScreen(
    currentPeriod: FinancialPeriod,
    budgets: List<Budget>,
    totalBudget: Budget?,
    totalSpent: Long,
    categorySpends: List<CategorySpend>,
    categories: List<Category>,
    debts: List<DebtEntity>,
    accounts: List<AccountWithBalance>,
    selectedSection: BudgetSection,
    onSectionSelected: (BudgetSection) -> Unit,
    onUpsertBudget: (Budget) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onCopyFromPrevious: () -> Unit,
    onAddDebt: (DebtEntity) -> Unit,
    onDeleteDebt: (String) -> Unit,
    onRecordPayment: (debt: DebtEntity, paymentAmount: Long, accountId: String, note: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val section = selectedSection

    var showBudgetDialog by remember { mutableStateOf(false) }
    var selectedCategoryForBudget by remember { mutableStateOf<Category?>(null) }
    var initialAmountForBudget by remember { mutableStateOf(0L) }
    var isTotalBudgetSetting by remember { mutableStateOf(false) }

    var isAddingDebt by remember { mutableStateOf(false) }
    var debtToPay by remember { mutableStateOf<DebtEntity?>(null) }
    var debtFilter by remember { mutableStateOf(DebtFilter.ALL) }

    val expenseCategories = remember(categories) {
        categories.filter { it.kind == "EXPENSE" && !it.isSystem && !it.isArchived }
    }

    val debtTotals = remember(debts) { calculateDebtTotals(debts) }
    val filteredDebts = remember(debts, debtFilter) { filterDebts(debts, debtFilter) }

    // Wizard kewajiban memakai layar penuh sendiri; tab gabungan disembunyikan sementara.
    if (isAddingDebt) {
        AddDebtWizard(
            accounts = accounts,
            onDismiss = { isAddingDebt = false },
            onConfirm = { newDebt ->
                onAddDebt(newDebt)
                isAddingDebt = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Kewajiban '${newDebt.title}' berhasil ditambahkan!")
                }
            }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        floatingActionButton = {
            val fabShape = RoundedCornerShape(19.dp)
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(12.dp, fabShape, ambientColor = PrimaryAccent, spotColor = PrimaryAccent)
                    .clip(fabShape)
                    .background(AuroraGradient)
                    .clickable {
                        when (section) {
                            BudgetSection.BUDGET -> {
                                isTotalBudgetSetting = false
                                selectedCategoryForBudget = expenseCategories.firstOrNull()
                                initialAmountForBudget = 0L
                                showBudgetDialog = true
                            }
                            BudgetSection.DEBT -> isAddingDebt = true
                        }
                    }
                    .testTag(
                        if (section == BudgetSection.BUDGET) "fab_add_budget" else "fab_add_debt"
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = if (section == BudgetSection.BUDGET) {
                        "Tambah Anggaran"
                    } else {
                        "Tambah Kewajiban"
                    },
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp)
        ) {
            // Header. Mockup 06 punya tombol "+" di kanan, tetapi FAB adalah satu-satunya
            // pintu tambah (dan test bergantung pada fab_add_budget/fab_add_debt), jadi
            // sesuai spec aksi header dilepas dan FAB yang dipertahankan.
            ScreenHeader(
                title = "Anggaran & Kewajiban",
                eyebrow = currentPeriod.displayLabel
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Segmented control internal — tepat di bawah header seperti mockup 06.
            BudgetSectionSelector(
                selected = section,
                onSelect = onSectionSelected
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Ringkasan total kewajiban (hutang + piutang + cicilan), memberi
            // konteks yang sama untuk kedua mode tab.
            ObligationSummaryCard(
                hutang = debtTotals.hutang,
                piutang = debtTotals.piutang,
                cicilan = debtTotals.cicilan,
                total = debtTotals.total
            )

            Spacer(modifier = Modifier.height(14.dp))

            when (section) {
                BudgetSection.BUDGET -> BudgetSectionContent(
                    currentPeriod = currentPeriod,
                    budgets = budgets,
                    totalBudget = totalBudget,
                    totalSpent = totalSpent,
                    categorySpends = categorySpends,
                    categories = categories,
                    onEditTotalBudget = {
                        isTotalBudgetSetting = true
                        selectedCategoryForBudget = null
                        initialAmountForBudget = totalBudget?.amount ?: 0L
                        showBudgetDialog = true
                    },
                    onEditCategoryBudget = { category, amount ->
                        isTotalBudgetSetting = false
                        selectedCategoryForBudget = category
                        initialAmountForBudget = amount
                        showBudgetDialog = true
                    },
                    onDeleteBudget = onDeleteBudget,
                    onCopyFromPrevious = onCopyFromPrevious
                )

                BudgetSection.DEBT -> DebtSectionContent(
                    debts = filteredDebts,
                    selectedFilter = debtFilter,
                    onFilterSelected = { debtFilter = it },
                    onPay = { debtToPay = it },
                    onDelete = { debt ->
                        onDeleteDebt(debt.id)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Catatan kewajiban berhasil dihapus.")
                        }
                    }
                )
            }
        }

        // Budget Dialog (for Total or Category)
        if (showBudgetDialog) {
            BudgetFormDialog(
                isTotal = isTotalBudgetSetting,
                selectedCategory = selectedCategoryForBudget,
                availableCategories = expenseCategories,
                initialAmount = initialAmountForBudget,
                onDismiss = { showBudgetDialog = false },
                onConfirm = { catId, amount ->
                    val budget = Budget(
                        id = UUID.randomUUID().toString(),
                        periodKey = currentPeriod.key,
                        categoryId = catId,
                        amount = amount
                    )
                    onUpsertBudget(budget)
                    showBudgetDialog = false
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Anggaran berhasil disimpan!")
                    }
                }
            )
        }

        // Record Payment Dialog (mode kewajiban)
        debtToPay?.let { debt ->
            PaymentDialog(
                debt = debt,
                accounts = accounts,
                onDismiss = { debtToPay = null },
                onConfirm = { amount, accountId, note ->
                    onRecordPayment(debt, amount, accountId, note)
                    debtToPay = null
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Pembayaran berhasil dicatat dan memotong saldo akun!")
                    }
                }
            )
        }
    }
}

/**
 * Selector internal tab. Visualnya disamakan dengan `AuroraSegmentedControl`
 * (track 14dp, isi `accentFill()`), tetapi dipertahankan sebagai implementasi
 * lokal karena `testTag` per segmen (`segment_budget` / `segment_debt`) harus
 * tetap menempel pada node yang bisa diklik.
 */
@Composable
private fun BudgetSectionSelector(
    selected: BudgetSection,
    onSelect: (BudgetSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val track = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(track)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, StrokeSubtle, track)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BudgetSection.entries.forEach { entry ->
            val isSelected = entry == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .then(if (isSelected) Modifier.background(accentFill()) else Modifier)
                    .then(
                        if (isSelected) Modifier.border(1.dp, StrokeAccentStrong, RoundedCornerShape(11.dp))
                        else Modifier
                    )
                    .clickable { onSelect(entry) }
                    .padding(vertical = 9.dp)
                    .testTag(if (entry == BudgetSection.BUDGET) "segment_budget" else "segment_debt"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    // Mockup memakai label pendek "Kewajiban"; label enum penuh
                    // ("Hutang/Piutang/Cicilan") tidak muat di setengah lebar.
                    text = if (entry == BudgetSection.BUDGET) entry.label else "Kewajiban",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) TextPrimary else TextTertiary,
                    fontFamily = PlusJakartaSans,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ObligationSummaryCard(
    hutang: Long,
    piutang: Long,
    cicilan: Long,
    total: Long,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            SectionLabel("Total kewajiban")
            Spacer(modifier = Modifier.height(5.dp))
            AuroraAmount(
                text = MoneyFormatter.format(total),
                fontSize = 22
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SummaryStat(
                    label = "Hutang",
                    value = MoneyFormatter.format(hutang),
                    color = NeonCrimson,
                    modifier = Modifier.weight(1f)
                )
                SummaryStat(
                    label = "Cicilan",
                    value = MoneyFormatter.format(cicilan),
                    color = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
                SummaryStat(
                    label = "Piutang",
                    value = MoneyFormatter.format(piutang),
                    color = TacticalMint,
                    modifier = Modifier.weight(1f),
                    alignEnd = true
                )
            }
        }
    }
}

@Composable
private fun SummaryStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        SectionLabel(label)
        Spacer(modifier = Modifier.height(2.dp))
        AuroraAmount(
            text = value,
            fontSize = 13,
            color = color
        )
    }
}

@Composable
private fun BudgetSectionContent(
    currentPeriod: FinancialPeriod,
    budgets: List<Budget>,
    totalBudget: Budget?,
    totalSpent: Long,
    categorySpends: List<CategorySpend>,
    categories: List<Category>,
    onEditTotalBudget: () -> Unit,
    onEditCategoryBudget: (Category?, Long) -> Unit,
    onDeleteBudget: (String) -> Unit,
    // Parameter baru diberi default agar signature lama tetap kompatibel.
    onCopyFromPrevious: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Hero: anggaran total periode
        TotalBudgetHero(
            totalBudget = totalBudget,
            totalSpent = totalSpent,
            periodKey = currentPeriod.key,
            onEditTotalBudget = onEditTotalBudget
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Header daftar kategori + aksi salin periode sebelumnya
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Teks dipertahankan apa adanya (test lama memeriksa label ini) dengan
            // tipografi yang sama seperti `SectionLabel`.
            Text(
                text = "Anggaran Per Kategori",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.09.sp,
                color = TextTertiary
            )
            Text(
                text = "Salin bulan lalu",
                color = PrimaryAccentHover,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCopyFromPrevious)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("btn_copy_budget")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val categoryBudgets = remember(budgets) {
            budgets.filter { it.categoryId != null }
        }

        if (categoryBudgets.isEmpty()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyStateView(
                    title = "Belum Ada Anggaran Kategori",
                    subtitle = "Tekan tombol + untuk menambahkan batas anggaran per kategori seperti Makan, Belanja, atau Transportasi.",
                    modifier = Modifier.weight(1f)
                )
                AuroraButton(
                    text = "Tambah Anggaran",
                    onClick = { onEditCategoryBudget(null, 0L) },
                    modifier = Modifier
                        .padding(horizontal = 32.dp)
                        .padding(bottom = 96.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(categoryBudgets, key = { it.id }) { bgt ->
                    val category = categories.find { it.id == bgt.categoryId }
                    val spent = categorySpends.find { it.categoryId == bgt.categoryId }?.totalAmount ?: 0L
                    val limit = bgt.amount
                    val isOver = spent > limit
                    val ratio = if (limit > 0) (spent.toFloat() / limit.toFloat()) else 0f

                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditCategoryBudget(category, limit) },
                        cornerRadius = 16.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryGlyph(
                                    iconName = category?.icon,
                                    kind = "EXPENSE",
                                    colorHex = category?.colorHex,
                                    size = 26.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = category?.name ?: "Kategori",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = PlusJakartaSans,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AuroraAmount(
                                    text = "${MoneyFormatter.format(spent, withPrefix = false)} / " +
                                        MoneyFormatter.format(limit, withPrefix = false),
                                    fontSize = 12,
                                    color = if (isOver) NeonCrimson else TextSecondary
                                )
                                IconButton(
                                    onClick = { onDeleteBudget(bgt.id) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Hapus",
                                        tint = TextTertiary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(11.dp))

                            AuroraMeter(
                                progress = ratio,
                                isOver = isOver,
                                height = 6.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalBudgetHero(
    totalBudget: Budget?,
    totalSpent: Long,
    periodKey: String,
    onEditTotalBudget: () -> Unit
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        borderColor = StrokeAccentStrong,
        glow = PrimaryAccent,
        fill = GlassFillHero
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 17.dp)) {
            if (totalBudget != null && totalBudget.amount > 0) {
                val total = totalBudget.amount
                val spent = totalSpent
                val remaining = total - spent
                val ratio = spent.toFloat() / total.toFloat()
                val percentage = ((spent.toDouble() / total.toDouble()) * 100).toInt()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("Total anggaran", color = TextSecondary)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ubah",
                            color = PrimaryAccentHover,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onEditTotalBudget)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "$percentage%",
                            color = WarningAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = PlusJakartaSans
                        )
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))

                AuroraAmount(
                    text = MoneyFormatter.format(total),
                    fontSize = 27
                )

                Spacer(modifier = Modifier.height(12.dp))

                AuroraMeter(
                    progress = ratio,
                    isOver = spent > total
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Terpakai ${MoneyFormatter.format(spent)}",
                        fontSize = 10.5.sp,
                        color = TextTertiary
                    )
                    Text(
                        text = if (remaining >= 0) {
                            "Sisa ${MoneyFormatter.format(remaining)}"
                        } else {
                            "Over-budget ${MoneyFormatter.format(abs(remaining))}"
                        },
                        fontSize = 10.5.sp,
                        color = TextTertiary
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("Total anggaran", color = TextSecondary)
                    Text(
                        text = "+ Buat",
                        color = PrimaryAccentHover,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onEditTotalBudget)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Belum ada anggaran total untuk periode $periodKey. " +
                        "Buat anggaran untuk melacak batasan pengeluaran Anda.",
                    fontSize = 11.sp,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun DebtSectionContent(
    debts: List<DebtEntity>,
    selectedFilter: DebtFilter,
    onFilterSelected: (DebtFilter) -> Unit,
    onPay: (DebtEntity) -> Unit,
    onDelete: (DebtEntity) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DebtFilterChips(
            selectedFilter = selectedFilter,
            onFilterSelected = onFilterSelected
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (debts.isEmpty()) {
            EmptyStateView(
                title = "Tidak Ada Catatan",
                subtitle = "Tekan tombol + untuk mencatat hutang, piutang, atau cicilan Anda.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .testTag("debt_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(debts, key = { it.id }) { debt ->
                    DebtItemCard(
                        debt = debt,
                        onPay = { onPay(debt) },
                        onDelete = { onDelete(debt) }
                    )
                }
            }
        }
    }
}

@Composable
fun BudgetFormDialog(
    isTotal: Boolean,
    selectedCategory: Category?,
    availableCategories: List<Category>,
    initialAmount: Long,
    onDismiss: () -> Unit,
    onConfirm: (categoryId: String?, amount: Long) -> Unit
) {
    var amountText by remember { mutableStateOf(if (initialAmount > 0) initialAmount.toString() else "") }
    var currentCategory by remember { mutableStateOf(selectedCategory ?: availableCategories.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = if (isTotal) "Atur Anggaran Total" else "Atur Anggaran Kategori",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isTotal) {
                    SectionLabel("Pilih kategori")

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    ) {
                        items(availableCategories) { cat ->
                            val isSelected = currentCategory?.id == cat.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        if (isSelected) Modifier.background(accentFill())
                                        else Modifier.background(Color.White.copy(alpha = 0.03f))
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(1.dp, StrokeAccentStrong, RoundedCornerShape(10.dp))
                                        else Modifier
                                    )
                                    .clickable { currentCategory = cat }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryGlyph(
                                    iconName = cat.icon,
                                    kind = "EXPENSE",
                                    colorHex = cat.colorHex,
                                    size = 26.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSelected) TextPrimary else TextSecondary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Batas Anggaran (Rp)", color = TextSecondary) },
                    supportingText = {
                        val parsed = MoneyParser.parse(amountText)
                        Text(MoneyFormatter.format(parsed), color = TacticalMint, fontSize = 11.sp)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = PrimaryAccent,
                        unfocusedBorderColor = StrokeSubtle,
                        focusedContainerColor = Color.White.copy(alpha = 0.045f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.045f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = MoneyParser.parse(amountText)
                    if (amount > 0) {
                        val catId = if (isTotal) null else currentCategory?.id
                        onConfirm(catId, amount)
                    }
                }
            ) {
                Text("Simpan", color = PrimaryAccentHover, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}
