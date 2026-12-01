package com.arudorin.kepengpro.feature.report

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.CategorySpend
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.time.DateUtils
import com.arudorin.kepengpro.core.database.TransactionType
import com.arudorin.kepengpro.core.export.ReportPdfExporter
import com.arudorin.kepengpro.core.export.ReportPdfModel
import com.arudorin.kepengpro.core.money.MoneyFormatter
import com.arudorin.kepengpro.core.repository.PeriodSummary
import com.arudorin.kepengpro.core.time.FinancialPeriod
import com.arudorin.kepengpro.core.ui.CategoryGlyph
import com.arudorin.kepengpro.core.ui.EmptyStateView
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.AuroraMeter
import com.arudorin.kepengpro.ui.theme.BorderAccent
import com.arudorin.kepengpro.ui.theme.ErrorRed
import com.arudorin.kepengpro.ui.theme.GlassChip
import com.arudorin.kepengpro.ui.theme.GlassDivider
import com.arudorin.kepengpro.ui.theme.GlassFillHero
import com.arudorin.kepengpro.ui.theme.GlassIconButton
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.ScreenHeader
import com.arudorin.kepengpro.ui.theme.SecondaryAccent
import com.arudorin.kepengpro.ui.theme.SecondaryAccentLight
import com.arudorin.kepengpro.ui.theme.SectionLabel
import com.arudorin.kepengpro.ui.theme.TacticalMint
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Donut / legend palette, in the order arcs are drawn. */
private val DonutPalette = listOf(ErrorRed, PrimaryAccent, SecondaryAccent, TacticalMint)

private val IdLocale = Locale("id", "ID")

/** One bucket of the cash-flow chart: income + expense for a slice of the period. */
private data class FlowBucket(
    val label: String,
    val income: Long,
    val expense: Long,
    val isCurrent: Boolean
)

/** Compact figure for the centre of the donut ("3,7jt") — mirrors the mockup. */
private fun compactAmount(amount: Long): String {
    val value = kotlin.math.abs(amount)
    return when {
        value >= 1_000_000_000L -> String.format(IdLocale, "%.1fM", value / 1_000_000_000.0)
        value >= 1_000_000L -> String.format(IdLocale, "%.1fjt", value / 1_000_000.0)
        value >= 1_000L -> String.format(IdLocale, "%.0frb", value / 1_000.0)
        else -> value.toString()
    }
}

@Composable
fun ReportScreen(
    currentPeriod: FinancialPeriod,
    periodSummary: PeriodSummary,
    categorySpends: List<CategorySpend>,
    categories: List<Category>,
    allPeriodTransactions: List<TransactionEntity>,
    accounts: List<AccountWithBalance>,
    totalBalance: Long,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onCategoryDrillDown: (Category) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val totalIncome = periodSummary.totalIncome
    val totalExpense = periodSummary.totalExpense
    val netBalance = periodSummary.netBalance

    // Savings rate calculation
    val savingsRate = remember(totalIncome, netBalance) {
        if (totalIncome > 0) {
            ((netBalance.toDouble() / totalIncome.toDouble()) * 100).toInt()
        } else {
            0
        }
    }

    val sortedCategorySpends = remember(categorySpends) {
        categorySpends.sortedByDescending { it.totalAmount }
    }

    // Period span, pace and per-day flows — all derived from the period's own transactions.
    val periodDays = remember(currentPeriod) {
        maxOf(1, ChronoUnit.DAYS.between(currentPeriod.startDate, currentPeriod.endDate).toInt() + 1)
    }
    val elapsedDays = remember(currentPeriod, periodDays) {
        val today = LocalDate.now()
        when {
            today.isBefore(currentPeriod.startDate) -> 1
            today.isAfter(currentPeriod.endDate) -> periodDays
            else -> (ChronoUnit.DAYS.between(currentPeriod.startDate, today).toInt() + 1).coerceIn(1, periodDays)
        }
    }
    // One denominator for both the on-screen stat and the exported PDF, so the
    // figure a user reads matches the figure in the report they download.
    val avgExpensePerDay = totalExpense / maxOf(1, elapsedDays)

    val dailyFlows = remember(allPeriodTransactions, currentPeriod, periodDays) {
        val byDay = allPeriodTransactions.groupBy { it.date }
        (0 until periodDays).map { index ->
            val day = currentPeriod.startDate.plusDays(index.toLong())
            val dayTxs = byDay[day.toEpochDay().toInt()].orEmpty()
            DayFlow(
                day = day,
                expense = dayTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
            )
        }
    }
    val busiestDay = remember(dailyFlows) { dailyFlows.maxByOrNull { it.expense }?.takeIf { it.expense > 0 } }
    val activeDayCount = remember(dailyFlows) { dailyFlows.count { it.expense > 0 } }
    val shortDayFormatter = remember { DateTimeFormatter.ofPattern("d MMM", IdLocale) }

    // Header title is the period label ("Agustus 2026"); the switcher shows the date span.
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM", IdLocale) }
    val periodRangeLabel = remember(currentPeriod) {
        if (currentPeriod.startDate.month == currentPeriod.endDate.month) {
            "${currentPeriod.startDate.dayOfMonth} – ${currentPeriod.endDate.dayOfMonth} " +
                currentPeriod.endDate.format(monthFormatter)
        } else {
            "${currentPeriod.startDate.format(shortDayFormatter)} – ${currentPeriod.endDate.format(shortDayFormatter)}"
        }
    }

    // Only this period's transactions reach the screen, so the chart is the period split into
    // up to six real slices — never invented monthly history.
    val flowBuckets = remember(allPeriodTransactions, currentPeriod, periodDays) {
        val bucketCount = periodDays.coerceIn(1, 6)
        val today = LocalDate.now()
        (0 until bucketCount).map { index ->
            val fromIndex = index * periodDays / bucketCount
            val toIndex = (index + 1) * periodDays / bucketCount - 1
            val from = currentPeriod.startDate.plusDays(fromIndex.toLong())
            val to = currentPeriod.startDate.plusDays(toIndex.toLong())
            val fromEpoch = from.toEpochDay().toInt()
            val toEpoch = to.toEpochDay().toInt()
            val slice = allPeriodTransactions.filter { it.date in fromEpoch..toEpoch }
            FlowBucket(
                label = from.dayOfMonth.toString(),
                income = slice.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount },
                expense = slice.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount },
                isCurrent = !today.isBefore(from) && !today.isAfter(to)
            )
        }
    }
    val maxFlow = remember(flowBuckets) {
        maxOf(1L, flowBuckets.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0L)
    }
    val hasFlow = remember(flowBuckets) { flowBuckets.any { it.income > 0 || it.expense > 0 } }

    val topSpends = remember(sortedCategorySpends) { sortedCategorySpends.take(4) }

    val exportReport: () -> Unit = {
        val model = ReportPdfModel(
            periodLabel = currentPeriod.displayLabel,
            periodStartLabel = shortDayFormatter.format(currentPeriod.startDate),
            periodEndLabel = shortDayFormatter.format(currentPeriod.endDate),
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = netBalance,
            savingsRatioPercent = savingsRate,
            avgExpensePerDay = avgExpensePerDay,
            activeDays = activeDayCount,
            elapsedDays = elapsedDays,
            busiestDayLabel = busiestDay?.let { shortDayFormatter.format(it.day) },
            busiestDayAmount = busiestDay?.expense ?: 0L,
            categories = sortedCategorySpends.map { spend ->
                val name = categories.find { it.id == spend.categoryId }?.name ?: "Lainnya"
                ReportPdfModel.CategoryLine(
                    name = name,
                    amount = spend.totalAmount,
                    percent = if (totalExpense > 0) {
                        ((spend.totalAmount.toDouble() / totalExpense) * 100).toInt()
                    } else 0
                )
            },
            dailyExpenses = dailyFlows.map { flow ->
                ReportPdfModel.DayBar(
                    dayOfMonth = flow.day.dayOfMonth,
                    amount = flow.expense
                )
            },
            balanceTotal = totalBalance,
            balances = accounts.map { acc ->
                ReportPdfModel.AccountLine(
                    name = acc.name,
                    amount = acc.currentBalance,
                    includeInTotal = acc.includeInTotal
                )
            },
            transactions = allPeriodTransactions
                .sortedWith(compareByDescending<TransactionEntity> { it.date }.thenByDescending { it.createdAt })
                .map { tx ->
                    val category = categories.find { it.id == tx.categoryId }
                    val source = accounts.find { it.id == tx.accountId }
                    val dest = tx.toAccountId?.let { id -> accounts.find { it.id == id } }
                    val isTransfer = tx.type == TransactionType.TRANSFER.name
                    ReportPdfModel.TransactionLine(
                        dateLabel = shortDayFormatter.format(DateUtils.fromEpochDay(tx.date)),
                        dateEpochDay = tx.date,
                        title = when {
                            isTransfer -> "Transfer ${source?.name ?: "?"} → ${dest?.name ?: "?"}"
                            else -> category?.name ?: tx.note ?: "Tanpa kategori"
                        },
                        subtitle = buildList {
                            if (!tx.note.isNullOrBlank() && category != null) add(tx.note!!)
                            add(source?.name ?: "Akun")
                        }.joinToString(" · "),
                        amount = tx.amount,
                        isIncome = tx.type == TransactionType.INCOME.name,
                        isTransfer = isTransfer
                    )
                }
        )
        val file = ReportPdfExporter.export(context, model)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Laporan KEPENG ${currentPeriod.displayLabel}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Simpan / bagikan laporan PDF"))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header — period as the title, export as the trailing action.
        item {
            ScreenHeader(
                title = currentPeriod.displayLabel,
                eyebrow = "Laporan",
                actions = {
                    GlassIconButton(
                        icon = Icons.Default.PictureAsPdf,
                        onClick = exportReport,
                        modifier = Modifier.testTag("tactical_button"),
                        contentDescription = "Ekspor laporan PDF"
                    )
                }
            )
        }

        // 2. Period switcher — one resting glass bar.
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousPeriod, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = "Periode Sebelumnya",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = periodRangeLabel,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = onNextPeriod, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Periode Berikutnya",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 3. Net worth hero — the single hero card on this screen.
        item {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                borderColor = BorderAccent,
                fill = GlassFillHero,
                glow = PrimaryAccent
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
                    SectionLabel(text = "Kekayaan bersih", color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    AuroraAmount(
                        text = MoneyFormatter.format(totalBalance),
                        fontSize = 31,
                        color = if (totalBalance < 0) NeonCrimson else TextPrimary
                    )
                    Spacer(modifier = Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // No previous-period data reaches this screen, so show the period itself
                        // rather than a fabricated change percentage.
                        GlassChip(label = currentPeriod.displayLabel)
                        if (totalIncome > 0) {
                            GlassChip(label = "Rasio tabungan $savingsRate%")
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    GlassDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        HeroMetric(
                            label = "Pemasukan",
                            value = MoneyFormatter.format(totalIncome),
                            tint = TacticalMint,
                            icon = Icons.Default.TrendingUp,
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetric(
                            label = "Pengeluaran",
                            value = MoneyFormatter.format(totalExpense),
                            tint = NeonCrimson,
                            icon = Icons.Default.TrendingDown,
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetric(
                            label = "Arus kas",
                            value = MoneyFormatter.format(netBalance),
                            tint = if (netBalance >= 0) TacticalMint else NeonCrimson,
                            icon = null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 4. Category donut + legend.
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpenseDonut(total = totalExpense, spends = topSpends)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (topSpends.isEmpty()) {
                            Text(
                                text = "Belum ada pengeluaran pada periode ini.",
                                fontSize = 11.sp,
                                color = TextTertiary
                            )
                        } else {
                            topSpends.forEachIndexed { index, spend ->
                                val category = categories.find { it.id == spend.categoryId }
                                LegendRow(
                                    color = DonutPalette[index % DonutPalette.size],
                                    name = category?.name ?: "Lainnya",
                                    amount = MoneyFormatter.format(spend.totalAmount),
                                    onClick = { category?.let { onCategoryDrillDown(it) } }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Cash-flow bars.
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel(text = "Arus kas")
                        Text(
                            text = if (periodDays >= 6) "mingguan" else "harian",
                            fontSize = 10.5.sp,
                            color = TextTertiary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (!hasFlow) {
                        Text(
                            text = "Belum ada transaksi pada periode ini.",
                            fontSize = 11.sp,
                            color = TextTertiary
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            flowBuckets.forEach { bucket ->
                                FlowBarPair(
                                    bucket = bucket,
                                    maxFlow = maxFlow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Stat pair.
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassSurface(modifier = Modifier.weight(1f), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "Rata-rata/hari", fontSize = 10.sp, color = TextTertiary)
                        Spacer(modifier = Modifier.height(3.dp))
                        AuroraAmount(text = MoneyFormatter.format(avgExpensePerDay), fontSize = 15)
                    }
                }
                GlassSurface(modifier = Modifier.weight(1f), cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "Transaksi", fontSize = 10.sp, color = TextTertiary)
                        Spacer(modifier = Modifier.height(3.dp))
                        AuroraAmount(text = allPeriodTransactions.size.toString(), fontSize = 15)
                    }
                }
            }
        }

        // 7. Category breakdown — one resting card per category.
        item {
            SectionLabel(text = "Komposisi pengeluaran per kategori")
        }

        if (sortedCategorySpends.isEmpty()) {
            item {
                EmptyStateView(
                    title = "Belum Ada Pengeluaran",
                    subtitle = "Belum ada transaksi pengeluaran yang tercatat pada periode ini.",
                    icon = Icons.Default.Assessment,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            items(sortedCategorySpends, key = { it.categoryId }) { spend ->
                val category = categories.find { it.id == spend.categoryId }
                val fraction = if (totalExpense > 0) {
                    (spend.totalAmount.toFloat() / totalExpense.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val percentage = (fraction * 100).toInt()

                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { category?.let { onCategoryDrillDown(it) } },
                    cornerRadius = 14.dp
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryGlyph(
                                    iconName = category?.icon,
                                    kind = "EXPENSE",
                                    colorHex = category?.colorHex
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = category?.name ?: "Lainnya",
                                        fontFamily = PlusJakartaSans,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$percentage% dari total pengeluaran",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = MoneyFormatter.format(spend.totalAmount),
                                    fontFamily = PlusJakartaSans,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeonCrimson,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = TextTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        AuroraMeter(progress = fraction, height = 6.dp)
                    }
                }
            }
        }

        // 8. Account balances.
        item {
            SectionLabel(text = "Sisa saldo")
        }

        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            SectionLabel(text = "Total di semua akun")
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${accounts.size} akun terpantau",
                                fontSize = 11.sp,
                                color = TextTertiary
                            )
                        }
                        AuroraAmount(
                            text = MoneyFormatter.format(totalBalance),
                            fontSize = 20,
                            color = if (totalBalance < 0) NeonCrimson else TacticalMint
                        )
                    }

                    if (accounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassDivider()
                    }

                    accounts.forEach { acc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acc.name,
                                    fontFamily = PlusJakartaSans,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (acc.includeInTotal) "Masuk total" else "Tidak dihitung",
                                    fontSize = 10.sp,
                                    color = TextTertiary
                                )
                            }
                            Text(
                                text = MoneyFormatter.format(acc.currentBalance),
                                fontFamily = PlusJakartaSans,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (acc.currentBalance < 0) NeonCrimson else TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One income/expense pair for a slice of the period. */
@Composable
private fun FlowBarPair(
    bucket: FlowBucket,
    maxFlow: Long,
    modifier: Modifier = Modifier
) {
    val barMax = 38.dp
    val expenseHeight = barMax * (bucket.expense.toFloat() / maxFlow.toFloat()).coerceIn(0f, 1f)
    val incomeHeight = barMax * (bucket.income.toFloat() / maxFlow.toFloat()).coerceIn(0f, 1f)
    val barShape = RoundedCornerShape(5.dp)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(if (bucket.expense > 0) expenseHeight.coerceAtLeast(3.dp) else 0.dp)
                .then(
                    if (bucket.isCurrent) {
                        Modifier.shadow(10.dp, barShape, ambientColor = NeonCrimson, spotColor = NeonCrimson)
                    } else Modifier
                )
                .clip(barShape)
                .background(NeonCrimson.copy(alpha = if (bucket.isCurrent) 0.95f else 0.45f))
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(if (bucket.income > 0) incomeHeight.coerceAtLeast(3.dp) else 0.dp)
                .then(
                    if (bucket.isCurrent) {
                        Modifier.shadow(
                            10.dp,
                            barShape,
                            ambientColor = SecondaryAccentLight,
                            spotColor = SecondaryAccentLight
                        )
                    } else Modifier
                )
                .clip(barShape)
                .background(Brush.verticalGradient(listOf(SecondaryAccent, SecondaryAccentLight)))
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = bucket.label,
            fontSize = 8.5.sp,
            fontWeight = if (bucket.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bucket.isCurrent) TextPrimary else TextTertiary,
            maxLines = 1
        )
    }
}

/** 104dp ring with the period's total expense in the middle. */
@Composable
private fun ExpenseDonut(
    total: Long,
    spends: List<CategorySpend>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 5.dp.toPx()
            val inset = strokeWidth / 2f
            val ringSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val ringTopLeft = Offset(inset, inset)

            drawArc(
                color = Color.White.copy(alpha = 0.06f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = ringTopLeft,
                size = ringSize,
                style = Stroke(width = strokeWidth)
            )

            if (total > 0) {
                var startAngle = -90f
                spends.forEachIndexed { index, spend ->
                    val sweep = (spend.totalAmount.toFloat() / total.toFloat()) * 360f
                    if (sweep > 0f) {
                        drawArc(
                            color = DonutPalette[index % DonutPalette.size],
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = ringTopLeft,
                            size = ringSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    startAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AuroraAmount(text = compactAmount(total), fontSize = 13)
            Text(
                text = "TOTAL KELUAR",
                fontSize = 6.5.sp,
                letterSpacing = 0.08.sp,
                color = TextTertiary,
                maxLines = 1
            )
        }
    }
}

/** Colour swatch + category name + amount; taps drill into the category. */
@Composable
private fun LegendRow(
    color: Color,
    name: String,
    amount: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            fontSize = 11.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = amount,
            fontFamily = PlusJakartaSans,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 1
        )
    }
}

/** Compact labelled figure inside the hero card. */
@Composable
private fun HeroMetric(
    label: String,
    value: String,
    tint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(text = label, fontSize = 10.5.sp, color = TextTertiary, maxLines = 1)
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            fontFamily = PlusJakartaSans,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class DayFlow(val day: LocalDate, val expense: Long)
