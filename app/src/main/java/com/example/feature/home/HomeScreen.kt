package com.example.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.AccountWithBalance
import com.example.core.database.Budget
import com.example.core.database.Category
import com.example.core.database.DebtEntity
import com.example.core.database.DebtType
import com.example.core.database.TransactionEntity
import com.example.core.money.MoneyFormatter
import com.example.core.repository.PeriodSummary
import com.example.core.time.FinancialPeriod
import com.example.core.ui.EmptyStateView
import com.example.core.ui.GlassCard
import com.example.core.ui.TacticalButton
import com.example.core.ui.TacticalCard
import com.example.feature.transaction.TransactionRowItem
import com.example.ui.theme.BackgroundRoot
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TacticalMint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber
import java.time.LocalDate
import java.time.format.DateTimeFormatter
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
    val totalCicilan = remember(debts) {
        debts.filter { it.type == DebtType.CICILAN.name && !it.isSettled }
            .sumOf { it.totalAmount - it.paidAmount }
    }
    val netWorth = totalBalance - totalHutang + totalPiutang

    val budgetUtilization = totalBudget?.let { budget ->
        if (budget.amount > 0L) {
            (periodSummary.totalExpense.toDouble() / budget.amount.toDouble() * 100.0).toInt()
        } else 0
    } ?: 0

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundRoot)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total Saldo",
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = TextSecondary
                        )
                        Text(
                            text = if (isBalanceHidden) "••••••" else MoneyFormatter.format(totalBalance),
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            color = TextPrimary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onToggleBalanceHidden,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (isBalanceHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isBalanceHidden) "Tampilkan saldo" else "Sembunyikan saldo",
                                tint = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = onNavigateSettings,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Pengaturan",
                                tint = TextSecondary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TacticalCard(
                        modifier = Modifier.weight(1f).fillMaxWidth().height(80.dp).clickable { onNavigateDebts() }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Total Hutang", fontFamily = SpaceGrotesk, fontSize = 12.sp, color = TextTertiary)
                                    Text(MoneyFormatter.format(totalHutang), fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NeonCrimson)
                                }
                                Icon(Icons.Default.CreditCard, contentDescription = "", tint = NeonCrimson.copy(alpha = 0.6f), modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                    TacticalCard(
                        modifier = Modifier.weight(1f).fillMaxWidth().height(80.dp).clickable { onNavigateDebts() }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Total Piutang", fontFamily = SpaceGrotesk, fontSize = 12.sp, color = TextTertiary)
                                    Text(MoneyFormatter.format(totalPiutang), fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TacticalMint)
                                }
                                Icon(Icons.Default.ArrowForward, contentDescription = "", tint = TacticalMint.copy(alpha = 0.6f), modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Anggaran Bulan Ini", fontFamily = SpaceGrotesk, fontSize = 14.sp, color = TextSecondary)
                                Text(
                                    text = MoneyFormatter.format(periodSummary.totalExpense),
                                    fontFamily = SpaceGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = TextPrimary
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "${budgetUtilization}% digunakan",
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 12.sp,
                                    color = if (budgetUtilization > 100) NeonCrimson else TextSecondary
                                )
                                if (totalBudget != null && totalBudget.amount > 0L) {
                                    Text(
                                        text = "dari ${MoneyFormatter.format(totalBudget.amount)}",
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 11.sp,
                                        color = TextTertiary
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(SurfaceElevated)
                                .clip(RoundedCornerShape(4.dp))
                        ) {
                            if (budgetUtilization > 0 && totalBudget != null && totalBudget.amount > 0L) {
                                val progress = (budgetUtilization / 100f).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .weight(progress)
                                        .height(8.dp)
                                        .background(if (budgetUtilization > 100) NeonCrimson else TacticalMint)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Spacer(modifier = Modifier.weight(1f - progress))
                            }
                        }
                    }
                }
            }
        }

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Transaksi Terbaru", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                    TacticalButton(
                        text = "Lihat Semua",
                        onClick = onNavigateTransactions,
                        isPrimary = false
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
                        TacticalButton(
                            text = "Tambah Transaksi",
                            onClick = onAddTransaction,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentTransactions.forEach { transaction ->
                            val category = transaction.categoryId?.let { catId ->
                                categories.find { it.id == catId }
                            }
                            val sourceAccount = accounts.find { it.id == transaction.accountId }
                            val destAccount = transaction.toAccountId?.let { toId ->
                                accounts.find { it.id == toId }
                            }
                            TransactionRowItem(
                                transaction = transaction,
                                category = category,
                                sourceAccount = sourceAccount,
                                destAccount = destAccount,
                                onClick = { onEditTransaction(transaction) }
                            )
                        }
                    }
                }
            }
        }
    }
}
