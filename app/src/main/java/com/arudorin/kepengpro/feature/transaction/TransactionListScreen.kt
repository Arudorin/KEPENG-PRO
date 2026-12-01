package com.arudorin.kepengpro.feature.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.database.TransactionType
import com.arudorin.kepengpro.core.money.MoneyFormatter
import com.arudorin.kepengpro.core.time.DateUtils
import com.arudorin.kepengpro.core.time.FinancialPeriod
import com.arudorin.kepengpro.core.ui.CategoryGlyph
import com.arudorin.kepengpro.core.ui.EmptyStateView
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.AuroraGradient
import com.arudorin.kepengpro.ui.theme.GlassChip
import com.arudorin.kepengpro.ui.theme.GlassDivider
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.ScreenHeader
import com.arudorin.kepengpro.ui.theme.SecondaryAccentLight
import com.arudorin.kepengpro.ui.theme.SectionLabel
import com.arudorin.kepengpro.ui.theme.StrokeSubtle
import com.arudorin.kepengpro.ui.theme.TacticalMint
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextTertiary

@Composable
fun TransactionListScreen(
    transactions: List<TransactionEntity>,
    accounts: List<AccountWithBalance>,
    categories: List<Category>,
    currentPeriod: FinancialPeriod,
    onAddTransaction: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf<String?>("ALL") }

    // Filter transactions
    val filteredTransactions = remember(transactions, searchQuery, selectedTypeFilter) {
        transactions.filter { tx ->
            val matchesType = selectedTypeFilter == "ALL" || tx.type == selectedTypeFilter
            val category = categories.find { it.id == tx.categoryId }
            val matchesSearch = searchQuery.isBlank() ||
                (tx.note?.contains(searchQuery, ignoreCase = true) == true) ||
                (category?.name?.contains(searchQuery, ignoreCase = true) == true)
            matchesType && matchesSearch
        }
    }

    // Group filtered transactions by date (epochDay)
    val groupedByDate = remember(filteredTransactions) {
        filteredTransactions.groupBy { it.date }
            .toSortedMap(compareByDescending { it })
    }
    val visibleIncome = remember(transactions) {
        transactions.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
    }
    val visibleExpense = remember(transactions) {
        transactions.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            val fabShape = RoundedCornerShape(19.dp)
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(12.dp, fabShape, ambientColor = PrimaryAccent, spotColor = PrimaryAccent)
                    .clip(fabShape)
                    .background(AuroraGradient)
                    .clickable(onClick = onAddTransaction)
                    .testTag("fab_add_transaction"),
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
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ScreenHeader(
                title = "Transaksi",
                eyebrow = currentPeriod.displayLabel
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Month-to-date income vs. expense, one resting glass panel.
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionLabel("MASUK BULAN INI")
                        Spacer(modifier = Modifier.height(4.dp))
                        AuroraAmount(
                            text = MoneyFormatter.format(visibleIncome),
                            fontSize = 15,
                            color = TacticalMint
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        SectionLabel("KELUAR BULAN INI")
                        Spacer(modifier = Modifier.height(4.dp))
                        AuroraAmount(
                            text = MoneyFormatter.format(visibleExpense),
                            fontSize = 15,
                            color = NeonCrimson
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari catatan atau kategori...", color = TextTertiary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Cari",
                        tint = TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Hapus", tint = TextTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = PrimaryAccent,
                    unfocusedBorderColor = StrokeSubtle,
                    focusedContainerColor = Color.White.copy(alpha = 0.045f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.045f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("transaction_search_field")
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Filter Chips Row (48dp touch target for easy thumb reach)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                val filters = listOf(
                    "ALL" to "Semua",
                    TransactionType.EXPENSE.name to "Pengeluaran",
                    TransactionType.INCOME.name to "Pemasukan",
                    TransactionType.TRANSFER.name to "Transfer"
                )
                items(filters) { (key, label) ->
                    Box(
                        modifier = Modifier.height(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassChip(
                            label = label,
                            selected = selectedTypeFilter == key,
                            onClick = { selectedTypeFilter = key },
                            modifier = Modifier.testTag("filter_$key")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transaction Groups List
            if (groupedByDate.isEmpty()) {
                EmptyStateView(
                    title = "Belum Ada Transaksi",
                    subtitle = "Ketuk tombol + di bawah untuk mencatat pengeluaran atau pemasukan baru.",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    groupedByDate.forEach { (dateEpoch, dayTransactions) ->
                        val localDate = DateUtils.fromEpochDay(dateEpoch)
                        val dayExpense = dayTransactions.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                        val dayIncome = dayTransactions.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }

                        // Header + one glass card per day, rows separated by a hairline.
                        item(key = "day_$dateEpoch") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SectionLabel(DateUtils.formatDisplayDate(localDate))

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (dayIncome > 0) {
                                            AuroraAmount(
                                                text = "+ ${MoneyFormatter.format(dayIncome)}",
                                                fontSize = 12,
                                                color = TacticalMint
                                            )
                                        }
                                        if (dayExpense > 0) {
                                            AuroraAmount(
                                                text = "− ${MoneyFormatter.format(dayExpense)}",
                                                fontSize = 12,
                                                color = NeonCrimson
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(7.dp))

                                GlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 16.dp
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 4.dp)
                                    ) {
                                        dayTransactions.forEachIndexed { index, tx ->
                                            val category = categories.find { it.id == tx.categoryId }
                                            val sourceAccount = accounts.find { it.id == tx.accountId }
                                            val destAccount = accounts.find { it.id == tx.toAccountId }

                                            if (index > 0) {
                                                GlassDivider()
                                            }
                                            TransactionRowContent(
                                                transaction = tx,
                                                category = category,
                                                sourceAccount = sourceAccount,
                                                destAccount = destAccount,
                                                modifier = Modifier
                                                    .clickable { onEditTransaction(tx) }
                                                    .testTag("tx_item_${tx.id}"),
                                                horizontalPadding = 0.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionRowItem(
    transaction: TransactionEntity,
    category: Category?,
    sourceAccount: AccountWithBalance?,
    destAccount: AccountWithBalance?,
    onClick: () -> Unit
) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("tx_item_${transaction.id}"),
        cornerRadius = 16.dp
    ) {
        TransactionRowContent(
            transaction = transaction,
            category = category,
            sourceAccount = sourceAccount,
            destAccount = destAccount
        )
    }
}

/**
 * Shared row body: glyph, title/subline, amount. Hosted either inside its own
 * glass card (standalone [TransactionRowItem]) or inside a day group card, where
 * the card already supplies the horizontal inset.
 */
@Composable
private fun TransactionRowContent(
    transaction: TransactionEntity,
    category: Category?,
    sourceAccount: AccountWithBalance?,
    destAccount: AccountWithBalance?,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 12.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon
        if (transaction.type == TransactionType.TRANSFER.name) {
            CategoryGlyph(iconName = "account_balance", kind = "TRANSFER", colorHex = "#64B5F6", size = 42.dp)
        } else {
            CategoryGlyph(iconName = category?.icon, kind = transaction.type, colorHex = category?.colorHex, size = 42.dp)
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Details
        Column(modifier = Modifier.weight(1f)) {
            val title = when (transaction.type) {
                TransactionType.TRANSFER.name -> "Transfer: ${sourceAccount?.name ?: "?"} → ${destAccount?.name ?: "?"}"
                else -> category?.name ?: "Tanpa Kategori"
            }
            Text(
                text = title,
                fontFamily = PlusJakartaSans,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val subline = buildString {
                if (!transaction.note.isNullOrBlank()) {
                    append(transaction.note)
                    append(" • ")
                }
                if (transaction.type != TransactionType.TRANSFER.name) {
                    append(sourceAccount?.name ?: "Akun")
                }
            }
            if (subline.isNotBlank()) {
                Text(
                    text = subline,
                    fontSize = 10.5.sp,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Amount
        val amountColor = when (transaction.type) {
            TransactionType.EXPENSE.name -> NeonCrimson
            TransactionType.INCOME.name -> TacticalMint
            else -> SecondaryAccentLight
        }
        val amountPrefix = when (transaction.type) {
            TransactionType.EXPENSE.name -> "-"
            TransactionType.INCOME.name -> "+"
            else -> ""
        }

        AuroraAmount(
            text = "$amountPrefix${MoneyFormatter.format(transaction.amount)}",
            fontSize = 14,
            color = amountColor
        )
    }
}
