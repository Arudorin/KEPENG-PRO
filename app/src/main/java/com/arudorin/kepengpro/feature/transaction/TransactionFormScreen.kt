package com.arudorin.kepengpro.feature.transaction

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.database.TransactionType
import com.arudorin.kepengpro.core.money.MoneyFormatter
import com.arudorin.kepengpro.core.time.DateUtils
import com.arudorin.kepengpro.core.ui.CategoryGlyph
import com.arudorin.kepengpro.core.ui.NumericKeypad
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.AuroraButton
import com.arudorin.kepengpro.ui.theme.ErrorRed
import com.arudorin.kepengpro.ui.theme.GlassDivider
import com.arudorin.kepengpro.ui.theme.GlassFillHero
import com.arudorin.kepengpro.ui.theme.GlassIconButton
import com.arudorin.kepengpro.ui.theme.GlassIconTile
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentMuted
import com.arudorin.kepengpro.ui.theme.SecondaryAccent
import com.arudorin.kepengpro.ui.theme.SecondaryAccentLight
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
import com.arudorin.kepengpro.ui.theme.ScreenHeader
import com.arudorin.kepengpro.ui.theme.SectionLabel
import com.arudorin.kepengpro.ui.theme.StrokeAccentStrong
import com.arudorin.kepengpro.ui.theme.StrokeSubtle
import com.arudorin.kepengpro.ui.theme.SurfaceContainerHigh
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.accentFill
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private enum class AccountPickerTarget { FROM, TO }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormScreen(
    accounts: List<AccountWithBalance>,
    categories: List<Category>,
    lastUsedAccountId: String?,
    lastUsedCategoryId: String?,
    initialTransaction: TransactionEntity? = null,
    onSave: (TransactionEntity, Boolean) -> Unit, // (entity, addAnother)
    onDelete: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    var selectedType by remember {
        mutableStateOf(
            if (initialTransaction != null) {
                try { TransactionType.valueOf(initialTransaction.type) } catch (e: Exception) { TransactionType.EXPENSE }
            } else TransactionType.EXPENSE
        )
    }

    var amount by remember { mutableLongStateOf(initialTransaction?.amount ?: 0L) }
    var selectedAccountId by remember {
        mutableStateOf(
            initialTransaction?.accountId
                ?: lastUsedAccountId
                ?: accounts.firstOrNull()?.id
                ?: ""
        )
    }
    var selectedToAccountId by remember {
        mutableStateOf(
            initialTransaction?.toAccountId
                ?: accounts.getOrNull(1)?.id
                ?: accounts.firstOrNull()?.id
                ?: ""
        )
    }
    var selectedCategoryId by remember {
        mutableStateOf(
            initialTransaction?.categoryId
                ?: lastUsedCategoryId
                ?: categories.firstOrNull { it.kind == selectedType.name && !it.isSystem }?.id
        )
    }

    var selectedDate by remember {
        mutableStateOf(
            if (initialTransaction != null) DateUtils.fromEpochDay(initialTransaction.date) else LocalDate.now()
        )
    }
    var note by remember { mutableStateOf(initialTransaction?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var accountPickerTarget by remember { mutableStateOf<AccountPickerTarget?>(null) }

    // Filter categories by selected transaction type
    val availableCategories = remember(categories, selectedType) {
        categories.filter { it.kind == selectedType.name && !it.isSystem && !it.isArchived }
    }

    // When switching types, ensure selectedCategoryId matches kind
    LaunchedEffect(selectedType) {
        if (selectedType != TransactionType.TRANSFER) {
            if (availableCategories.none { it.id == selectedCategoryId }) {
                selectedCategoryId = availableCategories.firstOrNull()?.id
            }
        }
    }

    val selectedCategory = availableCategories.find { it.id == selectedCategoryId }
    val selectedAccount = accounts.find { it.id == selectedAccountId }
    val selectedToAccount = accounts.find { it.id == selectedToAccountId }

    val saveTransaction: () -> Unit = {
        val isSaveEnabled = amount > 0 && selectedAccountId.isNotBlank() &&
            (selectedType != TransactionType.TRANSFER || (selectedToAccountId.isNotBlank() && selectedAccountId != selectedToAccountId))

        if (!isSaveEnabled) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Lengkapi akun dan nominal yang valid!")
            }
        } else {
            val finalTx = (initialTransaction ?: TransactionEntity(
                id = UUID.randomUUID().toString(),
                type = selectedType.name,
                amount = amount,
                accountId = selectedAccountId,
                toAccountId = if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                categoryId = if (selectedType != TransactionType.TRANSFER) selectedCategoryId else null,
                date = DateUtils.toEpochDay(selectedDate),
                note = note.ifBlank { null }
            )).copy(
                type = selectedType.name,
                amount = amount,
                accountId = selectedAccountId,
                toAccountId = if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                categoryId = if (selectedType != TransactionType.TRANSFER) selectedCategoryId else null,
                date = DateUtils.toEpochDay(selectedDate),
                note = note.ifBlank { null }
            )

            onSave(finalTx, false)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Header ─────────────────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onBack,
                    contentDescription = "Kembali",
                    modifier = Modifier.testTag("form_back_button")
                )
                Spacer(modifier = Modifier.width(12.dp))
                ScreenHeader(
                    title = "Transaksi",
                    eyebrow = if (initialTransaction != null) "Ubah transaksi" else "Catat baru",
                    modifier = Modifier.weight(1f)
                )
            }

            // ── Type selector ──────────────────────────────────────────────
            TypeSegmentedControl(
                selectedType = selectedType,
                onSelect = { selectedType = it }
            )

            // ── Amount hero — the single hero card on this screen ──────────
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
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SectionLabel(text = "Jumlah", color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    AuroraAmount(
                        text = MoneyFormatter.format(amount),
                        fontSize = 38,
                        gradient = true,
                        modifier = Modifier.testTag("amount_display")
                    )
                }
            }

            // ── Detail rows, one page per transaction type ─────────────────
            // Swiping the card moves between Keluar / Masuk / Transfer; the
            // segmented control above stays in sync because both write
            // `selectedType`.
            val typePager = rememberPagerState(
                initialPage = selectedType.ordinal,
                pageCount = { TransactionType.values().size }
            )
            LaunchedEffect(typePager.currentPage) {
                val pageType = TransactionType.values()[typePager.currentPage]
                if (pageType != selectedType) selectedType = pageType
            }
            LaunchedEffect(selectedType) {
                val target = selectedType.ordinal
                if (typePager.currentPage != target) typePager.animateScrollToPage(target)
            }

            HorizontalPager(
                state = typePager,
                modifier = Modifier.fillMaxWidth(),
                pageSpacing = 12.dp
            ) { _ ->
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp
            ) {
                Column {
                    if (selectedType != TransactionType.TRANSFER) {
                        DetailRow(
                            label = "Kategori",
                            value = selectedCategory?.name ?: "Pilih kategori",
                            valueColor = if (selectedCategory != null) TextPrimary else TextTertiary,
                            onClick = { showCategoryPicker = true },
                            leading = selectedCategory?.let { cat ->
                                {
                                    CategoryGlyph(
                                        iconName = cat.icon,
                                        kind = cat.kind,
                                        colorHex = cat.colorHex,
                                        size = 26.dp
                                    )
                                }
                            }
                        )
                        GlassDivider()
                    }

                    if (selectedType == TransactionType.TRANSFER) {
                        DetailRow(
                            label = "Dari akun",
                            value = selectedAccount?.name ?: "Pilih akun",
                            valueColor = if (selectedAccount != null) TextPrimary else TextTertiary,
                            onClick = { accountPickerTarget = AccountPickerTarget.FROM }
                        )
                        GlassDivider()
                        DetailRow(
                            label = "Ke akun",
                            value = selectedToAccount?.name ?: "Pilih akun",
                            valueColor = if (selectedToAccount != null) TextPrimary else TextTertiary,
                            onClick = { accountPickerTarget = AccountPickerTarget.TO }
                        )
                    } else {
                        DetailRow(
                            label = "Akun",
                            value = selectedAccount?.name ?: "Pilih akun",
                            valueColor = if (selectedAccount != null) TextPrimary else TextTertiary,
                            onClick = { accountPickerTarget = AccountPickerTarget.FROM }
                        )
                    }
                    GlassDivider()

                    DetailRow(
                        label = "Tanggal",
                        value = DateUtils.formatDisplayDate(selectedDate),
                        onClick = { showDatePicker = true },
                        leading = {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = PrimaryAccentHover,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    )
                    GlassDivider()

                    NoteRow(note = note, onNoteChange = { note = it })
                }
            }
            }  // end HorizontalPager

            // ── Numeric keypad ─────────────────────────────────────────────
            NumericKeypad(
                onDigitClick = { digit ->
                    val curStr = amount.toString()
                    if (curStr.length < 12) {
                        val newStr = if (amount == 0L) {
                            if (digit == "000") "0" else digit
                        } else {
                            curStr + digit
                        }
                        amount = newStr.toLongOrNull() ?: amount
                    }
                },
                onBackspaceClick = {
                    val curStr = amount.toString()
                    amount = if (curStr.length <= 1) 0L else curStr.dropLast(1).toLongOrNull() ?: 0L
                },
                onQuickAdd = { add ->
                    amount += add
                },
                onClear = {
                    amount = 0L
                }
            )

            // ── Submit ─────────────────────────────────────────────────────
            // `btn_step2_next` is kept as a compatibility alias: the old
            // wizard's step-2 "next" action is now this same submit action.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = saveTransaction)
                    .testTag("btn_step2_next")
            ) {
                AuroraButton(
                    text = "Simpan transaksi",
                    onClick = saveTransaction,
                    modifier = Modifier.testTag("save_transaction_btn")
                )
            }

            if (onDelete != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ErrorRed.copy(alpha = 0.06f))
                        .border(1.dp, ErrorRed.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .clickable { showDeleteConfirm = true }
                        .testTag("delete_transaction_btn"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Hapus Transaksi",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = ErrorRed
                    )
                }
            }
        }

        // ── Date picker ────────────────────────────────────────────────────
        if (showDatePicker) {
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                // Without these the dialog inherits the default surface, which is
                // translucent over the app's dark background — the calendar read
                // as see-through.
                colors = DatePickerDefaults.colors(
                    containerColor = SurfaceContainerHigh,
                    titleContentColor = TextPrimary,
                    headlineContentColor = TextPrimary,
                    weekdayContentColor = TextSecondary,
                    subheadContentColor = TextSecondary,
                    navigationContentColor = TextPrimary,
                    yearContentColor = TextPrimary,
                    currentYearContentColor = PrimaryAccentHover,
                    selectedYearContentColor = Color.White,
                    selectedYearContainerColor = PrimaryAccentMuted,
                    dayContentColor = TextPrimary,
                    selectedDayContentColor = Color.White,
                    selectedDayContainerColor = PrimaryAccent,
                    todayContentColor = SecondaryAccentLight,
                    todayDateBorderColor = SecondaryAccent,
                    dayInSelectionRangeContentColor = Color.White,
                    dayInSelectionRangeContainerColor = PrimaryAccentMuted.copy(alpha = 0.5f),
                    dividerColor = StrokeSubtle
                ),
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                        }
                        showDatePicker = false
                    }) {
                        Text("Pilih", color = PrimaryAccentHover, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Batal", color = TextSecondary)
                    }
                }
            ) {
                DatePicker(
                    state = datePickerState,
                    colors = DatePickerDefaults.colors(containerColor = SurfaceContainerHigh)
                )
            }
        }

        // ── Category picker ────────────────────────────────────────────────
        if (showCategoryPicker) {
            AlertDialog(
                onDismissRequest = { showCategoryPicker = false },
                containerColor = SurfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = {
                    Text(
                        text = "Pilih kategori",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                text = {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(availableCategories) { cat ->
                            val isSelected = cat.id == selectedCategoryId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(if (isSelected) Modifier.background(accentFill()) else Modifier)
                                    .border(
                                        1.dp,
                                        if (isSelected) StrokeAccentStrong else Color.Transparent,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        selectedCategoryId = cat.id
                                        showCategoryPicker = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryGlyph(
                                    iconName = cat.icon,
                                    kind = cat.kind,
                                    colorHex = cat.colorHex,
                                    size = 30.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = cat.name,
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = PrimaryAccentHover,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCategoryPicker = false }) {
                        Text("Tutup", color = TextSecondary)
                    }
                }
            )
        }

        // ── Account picker (also used for transfer from/to) ────────────────
        val pickerTarget = accountPickerTarget
        if (pickerTarget != null) {
            val isPickingTo = pickerTarget == AccountPickerTarget.TO
            val activeId = if (isPickingTo) selectedToAccountId else selectedAccountId
            AlertDialog(
                onDismissRequest = { accountPickerTarget = null },
                containerColor = SurfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = {
                    Text(
                        text = if (isPickingTo) "Pilih akun tujuan" else "Pilih akun",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                text = {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(accounts) { acc ->
                            val isSelected = acc.id == activeId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(if (isSelected) Modifier.background(accentFill()) else Modifier)
                                    .border(
                                        1.dp,
                                        if (isSelected) StrokeAccentStrong else Color.Transparent,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        if (isPickingTo) {
                                            selectedToAccountId = acc.id
                                        } else {
                                            selectedAccountId = acc.id
                                        }
                                        accountPickerTarget = null
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassIconTile(
                                    icon = Icons.Default.AccountBalanceWallet,
                                    tint = PrimaryAccentHover,
                                    size = 30.dp,
                                    cornerRadius = 10.dp,
                                    iconSize = 15.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = acc.name,
                                        fontFamily = PlusJakartaSans,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = MoneyFormatter.format(acc.currentBalance),
                                        fontSize = 11.sp,
                                        color = TextTertiary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = PrimaryAccentHover,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { accountPickerTarget = null }) {
                        Text("Tutup", color = TextSecondary)
                    }
                }
            )
        }

        // Delete confirmation — a deliberate second step, never a single stray tap.
        if (showDeleteConfirm && initialTransaction != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                containerColor = SurfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = {
                    Text(
                        text = "Hapus transaksi ini?",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                text = {
                    Text(
                        text = "Transaksi ${MoneyFormatter.format(initialTransaction.amount)} akan dihapus dari catatan dan saldo. Kamu masih bisa mengurungkannya sesaat setelah dihapus.",
                        color = TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteConfirm = false
                        onDelete?.invoke()
                    }) {
                        Text("Hapus", color = ErrorRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Batal", color = TextSecondary)
                    }
                }
            )
        }
    }
}

/**
 * Three-way type switch drawn as a glass track. The individual segments keep
 * the original `choose_type_*` tags because the shared AuroraSegmentedControl
 * cannot attach a tag to each option.
 */
@Composable
private fun TypeSegmentedControl(
    selectedType: TransactionType,
    onSelect: (TransactionType) -> Unit,
    modifier: Modifier = Modifier
) {
    val track = RoundedCornerShape(14.dp)
    val segment = RoundedCornerShape(11.dp)
    val options = listOf(
        TransactionType.EXPENSE to "Keluar",
        TransactionType.INCOME to "Masuk",
        TransactionType.TRANSFER to "Transfer"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(track)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, StrokeSubtle, track)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (type, label) ->
            val isSelected = type == selectedType
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(segment)
                    .then(if (isSelected) Modifier.background(accentFill()) else Modifier)
                    .then(if (isSelected) Modifier.border(1.dp, StrokeAccentStrong, segment) else Modifier)
                    .clickable { onSelect(type) }
                    .padding(vertical = 9.dp)
                    .testTag(
                        when (type) {
                            TransactionType.EXPENSE -> "choose_type_expense"
                            TransactionType.INCOME -> "choose_type_income"
                            TransactionType.TRANSFER -> "choose_type_transfer"
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) TextPrimary else TextTertiary,
                    maxLines = 1
                )
            }
        }
    }
}

/** Label on the left, right-aligned value with an optional glyph and chevron. */
@Composable
private fun DetailRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    valueColor: Color = TextPrimary,
    leading: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading?.invoke()
            if (leading != null) Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** Inline single-line note field drawn as a detail row. */
@Composable
private fun NoteRow(
    note: String,
    onNoteChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Catatan",
            fontSize = 12.5.sp,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.width(12.dp))
        BasicTextField(
            value = note,
            onValueChange = onNoteChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = TextPrimary,
                textAlign = TextAlign.End
            ),
            cursorBrush = SolidColor(PrimaryAccent),
            modifier = Modifier
                .weight(1f)
                .testTag("transaction_note_input"),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (note.isEmpty()) {
                        Text(
                            text = "Opsional…",
                            fontSize = 13.sp,
                            color = TextTertiary,
                            fontStyle = FontStyle.Italic,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}
