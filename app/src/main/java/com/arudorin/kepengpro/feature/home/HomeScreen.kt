package com.arudorin.kepengpro.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Add
import com.arudorin.kepengpro.ui.theme.AuroraGradient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.DebtType
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.database.TransactionType
import com.arudorin.kepengpro.core.money.MoneyFormatter
import com.arudorin.kepengpro.core.repository.PeriodSummary
import com.arudorin.kepengpro.core.time.FinancialPeriod
import com.arudorin.kepengpro.core.ui.CategoryGlyph
import com.arudorin.kepengpro.core.ui.EmptyStateView
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.AuroraButton
import com.arudorin.kepengpro.ui.theme.AuroraMeter
import com.arudorin.kepengpro.ui.theme.GlassDivider
import com.arudorin.kepengpro.ui.theme.GlassFillHero
import com.arudorin.kepengpro.ui.theme.GlassIconButton
import com.arudorin.kepengpro.ui.theme.GlassIconTile
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
import com.arudorin.kepengpro.ui.theme.SecondaryAccent
import com.arudorin.kepengpro.ui.theme.SecondaryAccentLight
import com.arudorin.kepengpro.ui.theme.SectionLabel
import com.arudorin.kepengpro.ui.theme.ScreenHeader
import com.arudorin.kepengpro.ui.theme.StrokeAccentStrong
import com.arudorin.kepengpro.ui.theme.TacticalMint
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.WarningAmber
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

@Composable
fun HomeScreen(
    totalBalance: Long,
    isBalanceHidden: Boolean,
    onToggleBalanceHidden: () -> Unit,
    periodSummary: PeriodSummary,
    currentPeriod: FinancialPeriod,
    debts: List<DebtEntity>,
    recentTransactions: List<TransactionEntity>,
    accounts: List<AccountWithBalance>,
    categories: List<Category>,
    onAddTransaction: () -> Unit,
    onNavigateTransactions: () -> Unit,
    onNavigateDebts: () -> Unit,
    onNavigateSettings: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    totalBudget: Budget?,
    modifier: Modifier = Modifier
) {
    val totalHutang = remember(debts) {
        debts.filter { (it.type == DebtType.HUTANG.name || it.type == DebtType.CICILAN.name) && !it.isSettled }
            .sumOf { it.totalAmount - it.paidAmount }
    }
    val totalPiutang = remember(debts) {
        debts.filter { it.type == DebtType.PIUTANG.name && !it.isSettled }
            .sumOf { it.totalAmount - it.paidAmount }
    }

    val budgetUtilization = totalBudget?.let { budget ->
        if (budget.amount > 0L) {
            (periodSummary.totalExpense.toDouble() / budget.amount.toDouble() * 100.0).toInt()
        } else 0
    } ?: 0

    // Days left in the running period; never shows zero or a negative count.
    val daysRemaining = (ChronoUnit.DAYS.between(LocalDate.now(), currentPeriod.endDate).toInt() + 1)
        .coerceAtLeast(1)

    // Jatah harian: saldo minus kewajiban yang jatuh tempo bulan ini, dibagi
    // sisa hari.
    //
    // Earlier this subtracted the whole remaining debt, which is wrong: a 12jt
    // car loan does not make 12jt unavailable this month, only this month's
    // installment. Subtracting the full principal pushed the figure to zero for
    // anyone with a large long-running debt.
    //
    // Piutang is money owed *to* the user, so it is not subtracted here.
    val monthlyObligation = remember(debts) {
        debts.filter {
            (it.type == DebtType.HUTANG.name || it.type == DebtType.CICILAN.name) && !it.isSettled
        }.sumOf { debt ->
            val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
            // A fixed installment is what is actually due; without one, fall
            // back to the remaining balance rather than guessing.
            if (debt.monthlyPayment > 0L) minOf(debt.monthlyPayment, remaining) else remaining
        }
    }
    val dailyAllowance = remember(totalBalance, monthlyObligation, daysRemaining) {
        val spendable = (totalBalance - monthlyObligation).coerceAtLeast(0L)
        spendable / daysRemaining
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        val timeGreeting = LocalTime.now().let { time ->
            when {
                time.hour in 5..10 -> "Selamat pagi"
                time.hour in 11..14 -> "Selamat siang"
                time.hour in 15..18 -> "Selamat sore"
                else -> "Selamat malam"
            }
        }

        ScreenHeader(
            title = "Beranda",
            eyebrow = timeGreeting,
            actions = {
                GlassIconButton(
                    icon = if (isBalanceHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    onClick = onToggleBalanceHidden,
                    contentDescription = if (isBalanceHidden) "Tampilkan saldo" else "Sembunyikan saldo",
                    modifier = Modifier.testTag("btn_toggle_balance_hide")
                )
                GlassIconButton(
                    icon = Icons.Default.Settings,
                    onClick = onNavigateSettings,
                    contentDescription = "Pengaturan",
                    modifier = Modifier.testTag("btn_home_settings")
                )
            }
        )

        // ── Hero balance card ──────────────────────────────────────────────
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            borderColor = StrokeAccentStrong,
            glow = PrimaryAccent,
            fill = GlassFillHero
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("Total Saldo", modifier = Modifier.weight(1f), color = TextTertiary)
                    PeriodChip(label = currentPeriod.displayLabel)
                }

                Spacer(modifier = Modifier.height(9.dp))

                AuroraAmount(
                    text = if (isBalanceHidden) "••••••" else MoneyFormatter.format(totalBalance),
                    fontSize = 35,
                    gradient = true,
                    modifier = Modifier.testTag("home_total_balance")
                )

                Spacer(modifier = Modifier.height(15.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BalanceFooterCell(
                        label = "Masuk",
                        value = "+" + MoneyFormatter.format(periodSummary.totalIncome, withPrefix = false),
                        valueColor = TacticalMint,
                        modifier = Modifier.weight(1f),
                        horizontalPadding = 0.dp
                    )
                    HeroRule()
                    BalanceFooterCell(
                        label = "Keluar",
                        value = "−" + MoneyFormatter.format(periodSummary.totalExpense, withPrefix = false),
                        valueColor = NeonCrimson,
                        modifier = Modifier.weight(1f),
                        horizontalPadding = 10.dp
                    )
                    HeroRule()
                    BalanceFooterCell(
                        label = "Jatah/hari",
                        value = if (isBalanceHidden) "•••"
                        else MoneyFormatter.format(dailyAllowance, withPrefix = false),
                        valueColor = TextPrimary,
                        modifier = Modifier.weight(1f),
                        horizontalPadding = 10.dp
                    )
                }
            }
        }

        // ── Hutang / Piutang pair ──────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigateDebts() },
                cornerRadius = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(13.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hutang",
                            fontSize = 10.5.sp,
                            color = TextTertiary
                        )
                        Icon(
                            imageVector = Icons.Default.CreditCard,
                            contentDescription = null,
                            tint = NeonCrimson.copy(alpha = 0.75f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    AuroraAmount(
                        text = MoneyFormatter.format(totalHutang),
                        fontSize = 15,
                        color = Color(0xFFFCA5A5)
                    )
                }
            }
            GlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigateDebts() },
                cornerRadius = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(13.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Piutang",
                            fontSize = 10.5.sp,
                            color = TextTertiary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = TacticalMint.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    AuroraAmount(
                        text = MoneyFormatter.format(totalPiutang),
                        fontSize = 15,
                        color = Color(0xFF5EEAD4)
                    )
                }
            }
        }

        // ── Budget card ────────────────────────────────────────────────────
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 15.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Anggaran bulan ini",
                            fontSize = 10.5.sp,
                            color = TextTertiary
                        )
                        AuroraAmount(
                            text = MoneyFormatter.format(periodSummary.totalExpense),
                            fontSize = 19
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "$budgetUtilization% terpakai",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (budgetUtilization <= 100) WarningAmber else NeonCrimson
                        )
                        if (totalBudget != null) {
                            Text(
                                text = "dari ${MoneyFormatter.format(totalBudget.amount)}",
                                fontSize = 10.sp,
                                color = TextTertiary
                            )
                        }
                    }
                }
                if (totalBudget != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    AuroraMeter(
                        progress = budgetUtilization / 100f,
                        isOver = budgetUtilization > 100
                    )
                }
            }
        }

        // ── Recent transactions ────────────────────────────────────────────
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 15.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transaksi terbaru",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Lihat semua",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryAccentHover,
                        modifier = Modifier
                            .clickable { onNavigateTransactions() }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                    )
                }

                if (recentTransactions.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        EmptyStateView(
                            icon = Icons.Default.Wallet,
                            title = "Belum ada transaksi",
                            subtitle = "Tambahkan transaksi pertama Anda"
                        )
                        AuroraButton(
                            text = "Tambah Transaksi",
                            onClick = onAddTransaction
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                } else {
                    recentTransactions.forEachIndexed { index, transaction ->
                        if (index > 0) {
                            GlassDivider()
                        }
                        val category = transaction.categoryId?.let { catId ->
                            categories.find { it.id == catId }
                        }
                        val sourceAccount = accounts.find { it.id == transaction.accountId }
                        val destAccount = transaction.toAccountId?.let { toId ->
                            accounts.find { it.id == toId }
                        }
                        RecentTransactionRow(
                            transaction = transaction,
                            category = category,
                            sourceAccountName = sourceAccount?.name,
                            destAccountName = destAccount?.name,
                            onClick = { onEditTransaction(transaction) }
                        )
                    }
                }
            }
        }
    }

    // Quick add — the mockup puts this on Beranda, and it saves a trip through
    // the Transaksi tab for the most common action in the app.
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 18.dp, bottom = 22.dp)
            .size(58.dp)
            .shadow(12.dp, RoundedCornerShape(19.dp), ambientColor = PrimaryAccent, spotColor = PrimaryAccent)
            .clip(RoundedCornerShape(19.dp))
            .background(AuroraGradient)
            .clickable(onClick = onAddTransaction)
            .testTag("fab_home_add_transaction"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Tambah Transaksi",
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
    }
}

/** Cyan-tinted pill showing the running financial period. */
@Composable
private fun PeriodChip(label: String) {
    val shape = RoundedCornerShape(9999.dp)
    Text(
        text = label,
        modifier = Modifier
            .background(SecondaryAccent.copy(alpha = 0.10f), shape)
            .border(1.dp, SecondaryAccent.copy(alpha = 0.28f), shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = SecondaryAccentLight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun BalanceFooterCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 0.dp
) {
    Column(
        modifier = modifier.padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            color = TextTertiary
        )
        AuroraAmount(
            text = value,
            fontSize = 14,
            color = valueColor
        )
    }
}

/**
 * Full-height separator between hero footer cells.
 *
 * It has to fill the row's height: a fixed 30dp bar started at the top of the
 * row and read as a stray line beside the label rather than a divider.
 */
@Composable
private fun HeroRule() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(Color.White.copy(alpha = 0.08f))
    )
}

/** Dense transaction row tailored to the Home card. */
@Composable
private fun RecentTransactionRow(
    transaction: TransactionEntity,
    category: Category?,
    sourceAccountName: String?,
    destAccountName: String?,
    onClick: () -> Unit
) {
    val isIncome = transaction.type == TransactionType.INCOME.name
    val isTransfer = transaction.type == TransactionType.TRANSFER.name

    val title = when {
        isTransfer -> "Transfer"
        !transaction.note.isNullOrBlank() -> transaction.note
        else -> category?.name ?: "Tanpa Kategori"
    }

    val subline = when {
        isTransfer -> listOfNotNull(sourceAccountName, destAccountName)
            .joinToString(" → ")
            .ifBlank { "Transfer" }
        else -> listOfNotNull(category?.name, sourceAccountName)
            .joinToString(" · ")
            .ifBlank { "Tanpa Kategori" }
    }

    val amountColor = when {
        isTransfer -> SecondaryAccentLight
        isIncome -> Color(0xFF5EEAD4)
        else -> Color(0xFFFCA5A5)
    }
    val amountPrefix = when {
        isTransfer -> ""
        isIncome -> "+"
        else -> "−"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            isTransfer -> GlassIconTile(
                icon = Icons.Default.SwapHoriz,
                tint = SecondaryAccentLight,
                size = 42.dp,
                iconSize = 20.dp
            )
            isIncome -> GlassIconTile(
                icon = Icons.Default.ArrowUpward,
                tint = TacticalMint,
                size = 42.dp,
                iconSize = 20.dp
            )
            else -> CategoryGlyph(
                iconName = category?.icon,
                kind = transaction.type,
                colorHex = category?.colorHex,
                size = 42.dp
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1
            )
            Text(
                text = subline,
                fontSize = 10.sp,
                color = TextTertiary,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        AuroraAmount(
            text = "$amountPrefix${MoneyFormatter.format(transaction.amount, withPrefix = false)}",
            fontSize = 13,
            color = amountColor
        )
    }
}
