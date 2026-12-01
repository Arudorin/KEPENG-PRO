package com.arudorin.kepengpro.feature.debt

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.DebtType
import com.arudorin.kepengpro.core.money.MoneyFormatter
import com.arudorin.kepengpro.core.time.DateUtils
import com.arudorin.kepengpro.core.ui.NumericKeypad
import com.arudorin.kepengpro.core.ui.TacticalButton
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.AuroraMeter
import com.arudorin.kepengpro.ui.theme.GlassChip
import com.arudorin.kepengpro.ui.theme.GlassFillHero
import com.arudorin.kepengpro.ui.theme.GlassIconTile
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Filter daftar kewajiban pada tab "Anggaran & Kewajiban".
 */
enum class DebtFilter(val key: String, val label: String) {
    ALL("ALL", "Semua"),
    HUTANG(DebtType.HUTANG.name, "Hutang"),
    PIUTANG(DebtType.PIUTANG.name, "Piutang"),
    CICILAN(DebtType.CICILAN.name, "Cicilan Barang")
}

/** Sisa kewajiban per jenis, dipakai untuk ringkasan header tab gabungan. */
data class DebtTotals(
    val hutang: Long,
    val piutang: Long,
    val cicilan: Long
) {
    val total: Long get() = hutang + piutang + cicilan
}

fun calculateDebtTotals(debts: List<DebtEntity>): DebtTotals {
    val active = debts.filter { !it.isSettled }
    fun remaining(type: String) = active
        .filter { it.type == type }
        .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }
    return DebtTotals(
        hutang = remaining(DebtType.HUTANG.name),
        piutang = remaining(DebtType.PIUTANG.name),
        cicilan = remaining(DebtType.CICILAN.name)
    )
}

fun filterDebts(debts: List<DebtEntity>, filter: DebtFilter): List<DebtEntity> =
    if (filter == DebtFilter.ALL) debts else debts.filter { it.type == filter.key }

/** Warna semantik per jenis kewajiban. */
private fun debtTypeColor(type: String): Color = when (type) {
    DebtType.HUTANG.name -> NeonCrimson
    DebtType.PIUTANG.name -> TacticalMint
    DebtType.CICILAN.name -> WarningAmber
    else -> TextPrimary
}

private fun debtTypeLabel(type: String): String = when (type) {
    DebtType.HUTANG.name -> "Hutang"
    DebtType.PIUTANG.name -> "Piutang"
    DebtType.CICILAN.name -> "Cicilan"
    else -> type
}

/** Label kecil bertinta: latar 12% + border 22% dari warna jenisnya. */
@Composable
private fun DebtTypeTag(text: String, tint: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text.uppercase(),
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            fontFamily = PlusJakartaSans,
            fontSize = 10.sp
        )
    }
}

/**
 * Meter progres kewajiban. Memakai `AuroraMeter` untuk kewajiban berjalan;
 * kewajiban yang sudah lunas tampil penuh dengan `TacticalMint` (AuroraMeter
 * tidak punya parameter warna, jadi jalur lunas digambar lokal).
 */
@Composable
private fun DebtProgressMeter(ratio: Float, settled: Boolean) {
    if (!settled) {
        AuroraMeter(progress = ratio, height = 6.dp)
        return
    }
    val shape = RoundedCornerShape(9999.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.07f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(shape)
                .background(TacticalMint)
        )
    }
}

/**
 * Baris chip filter jenis kewajiban (Semua / Hutang / Piutang / Cicilan).
 */
@Composable
fun DebtFilterChips(
    selectedFilter: DebtFilter,
    onFilterSelected: (DebtFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        items(DebtFilter.entries) { filter ->
            Box(
                modifier = Modifier.height(44.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassChip(
                    label = filter.label,
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    modifier = Modifier.testTag("filter_debt_${filter.key}")
                )
            }
        }
    }
}

/**
 * WIZARD 3 LANGKAH: Tambah Kewajiban & Anggaran
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDebtWizard(
    accounts: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    onConfirm: (DebtEntity) -> Unit
) {
    var step by remember { mutableIntStateOf(1) }
    var selectedType by remember { mutableStateOf(DebtType.CICILAN) }
    var amount by remember { mutableLongStateOf(0L) }
    var tenorMonths by remember { mutableIntStateOf(12) }

    var title by remember { mutableStateOf("") }
    var contactPerson by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var note by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(LocalDate.now().plusMonths(1)) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Intercept back button
    BackHandler {
        if (step > 1) {
            step -= 1
        } else {
            onDismiss()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Tambah Anggaran & Kewajiban",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 17.sp
                        )
                        Text(
                            text = when (step) {
                                1 -> "Langkah 1/3: Pilih Jenis Kewajiban"
                                2 -> "Langkah 2/3: Masukkan Nominal & Tenor"
                                else -> "Langkah 3/3: Detail Pihak & Simpan"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                            fontSize = 11.5.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (step > 1) step -= 1 else onDismiss()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { width -> width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> -width } + fadeOut()
                        )
                    } else {
                        (slideInHorizontally { width -> -width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> width } + fadeOut()
                        )
                    }
                },
                label = "DebtWizardAnimation"
            ) { curStep ->
                when (curStep) {
                    // LANGKAH 1: Pilih Jenis
                    1 -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Pilih jenis kewajiban keuangan:",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            fontFamily = PlusJakartaSans
                        )

                        DebtTypeOption(
                            icon = Icons.Default.CreditCard,
                            tint = WarningAmber,
                            title = "Cicilan Barang / Angsuran",
                            subtitle = "Kredit motor, laptop, ponsel, atau KPR bulanan",
                            onClick = {
                                selectedType = DebtType.CICILAN
                                step = 2
                            }
                        )

                        DebtTypeOption(
                            icon = Icons.Default.Payments,
                            tint = NeonCrimson,
                            title = "Hutang Saya",
                            subtitle = "Uang yang Anda pinjam dari teman, bank, atau pihak lain",
                            onClick = {
                                selectedType = DebtType.HUTANG
                                step = 2
                            }
                        )

                        DebtTypeOption(
                            icon = Icons.Default.Person,
                            tint = TacticalMint,
                            title = "Piutang (Uang Saya)",
                            subtitle = "Uang Anda yang dipinjam orang lain dan perlu ditagih",
                            onClick = {
                                selectedType = DebtType.PIUTANG
                                step = 2
                            }
                        )
                    }

                    // LANGKAH 2: Masukkan Nominal & Tenor
                    2 -> Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Amount Card
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp,
                                borderColor = StrokeAccentStrong,
                                fill = GlassFillHero,
                                glow = PrimaryAccent
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 17.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    SectionLabel(
                                        "Total pokok ${selectedType.displayName}",
                                        color = TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    AuroraAmount(
                                        text = MoneyFormatter.format(amount),
                                        fontSize = 30,
                                        color = when (selectedType) {
                                            DebtType.HUTANG -> NeonCrimson
                                            DebtType.PIUTANG -> TacticalMint
                                            DebtType.CICILAN -> WarningAmber
                                        }
                                    )
                                    if (selectedType == DebtType.CICILAN && tenorMonths > 0 && amount > 0) {
                                        val perMonth = amount / tenorMonths
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Estimasi: ${MoneyFormatter.format(perMonth)} / bulan (${tenorMonths}x)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TacticalMint,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }

                            // Tenor Selector if Cicilan
                            if (selectedType == DebtType.CICILAN) {
                                SectionLabel("Pilih durasi / tenor angsuran")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(3, 6, 12, 24, 36).forEach { t ->
                                        val isSelected = tenorMonths == t
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .then(
                                                    if (isSelected) Modifier.background(accentFill())
                                                    else Modifier.background(Color.White.copy(alpha = 0.03f))
                                                )
                                                .then(
                                                    if (isSelected) Modifier.border(1.dp, StrokeAccentStrong, RoundedCornerShape(11.dp))
                                                    else Modifier.border(1.dp, StrokeSubtle, RoundedCornerShape(11.dp))
                                                )
                                                .clickable { tenorMonths = t },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${t} Bln",
                                                fontFamily = PlusJakartaSans,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) TextPrimary else TextSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            // DANA Keypad with '000'
                            NumericKeypad(
                                onDigitClick = { digit ->
                                    val curStr = amount.toString()
                                    if (curStr.length < 12) {
                                        val newStr = if (amount == 0L) {
                                            if (digit == "000") "0" else digit
                                        } else curStr + digit
                                        amount = newStr.toLongOrNull() ?: amount
                                    }
                                },
                                onBackspaceClick = {
                                    val curStr = amount.toString()
                                    amount = if (curStr.length <= 1) 0L else curStr.dropLast(1).toLongOrNull() ?: 0L
                                },
                                onQuickAdd = { add -> amount += add },
                                onClear = { amount = 0L }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        TacticalButton(
                            text = "Lanjut: Pihak & Detail ➔",
                            onClick = { step = 3 },
                            enabled = amount > 0,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // LANGKAH 3: Lengkapi Pihak & Detail
                    3 -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Summary Capsule
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    SectionLabel(selectedType.displayName)
                                    Spacer(modifier = Modifier.height(3.dp))
                                    AuroraAmount(
                                        text = MoneyFormatter.format(amount),
                                        fontSize = 20
                                    )
                                }
                                if (selectedType == DebtType.CICILAN) {
                                    DebtTypeTag(
                                        text = "${tenorMonths} Bulan",
                                        tint = WarningAmber
                                    )
                                }
                            }
                        }

                        // Title
                        DebtTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = "Judul (misal: Cicilan Motor Vario, Pinjaman Bank)"
                        )

                        // Contact Person
                        DebtTextField(
                            value = contactPerson,
                            onValueChange = { contactPerson = it },
                            label = "Pihak / Lembaga (misal: FIF, Andi, BCA)"
                        )

                        // Due Date Picker Button
                        SectionLabel("Tanggal jatuh tempo")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.045f))
                                .border(1.dp, StrokeSubtle, RoundedCornerShape(12.dp))
                                .clickable { showDatePicker = true }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = DateUtils.formatDisplayDate(selectedDate),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        // Note Input
                        DebtTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = "Catatan Tambahan (opsional)"
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Save Button (56dp)
                        TacticalButton(
                            text = "SIMPAN KEWAJIBAN ✓",
                            onClick = {
                                if (title.isBlank()) {
                                    title = if (contactPerson.isNotBlank()) "${selectedType.displayName} ($contactPerson)" else selectedType.displayName
                                }
                                val monthly = if (selectedType == DebtType.CICILAN && tenorMonths > 0) amount / tenorMonths else 0L
                                val entity = DebtEntity(
                                    id = UUID.randomUUID().toString(),
                                    type = selectedType.name,
                                    title = title,
                                    contactPerson = contactPerson.ifBlank { null },
                                    totalAmount = amount,
                                    paidAmount = 0L,
                                    dueDateEpoch = DateUtils.toEpochDay(selectedDate),
                                    totalTenorMonths = if (selectedType == DebtType.CICILAN) tenorMonths else 1,
                                    monthlyPayment = monthly,
                                    accountId = selectedAccountId,
                                    note = note.ifBlank { null },
                                    isSettled = false,
                                    createdAt = System.currentTimeMillis()
                                )
                                onConfirm(entity)
                            },
                            enabled = amount > 0,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(96.dp))
                    }
                }
            }
        }

        // Date Picker
        if (showDatePicker) {
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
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
                DatePicker(state = datePickerState)
            }
        }
    }
}

/** Kartu pilihan jenis kewajiban pada langkah 1 wizard. */
@Composable
private fun DebtTypeOption(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = 16.dp,
        borderColor = tint.copy(alpha = 0.22f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconTile(
                icon = icon,
                tint = tint,
                size = 48.dp,
                cornerRadius = 14.dp,
                iconSize = 24.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = PlusJakartaSans,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    fontSize = 11.sp
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Text field glass standar untuk form kewajiban. */
@Composable
private fun DebtTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = TextSecondary, fontSize = 12.sp) },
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
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun DebtItemCard(
    debt: DebtEntity,
    onPay: () -> Unit,
    onDelete: () -> Unit
) {
    val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
    val ratio = if (debt.totalAmount > 0) (debt.paidAmount.toFloat() / debt.totalAmount.toFloat()).coerceIn(0f, 1f) else 0f
    val percentage = ((ratio) * 100).toInt()

    val typeColor = debtTypeColor(debt.type)
    val typeLabel = debtTypeLabel(debt.type)

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        borderColor = if (debt.isSettled) TacticalMint.copy(alpha = 0.22f) else StrokeSubtle
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DebtTypeTag(text = typeLabel, tint = typeColor)

                        if (debt.isSettled) {
                            Spacer(modifier = Modifier.width(6.dp))
                            DebtTypeTag(text = "Lunas", tint = TacticalMint)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = debt.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        fontFamily = PlusJakartaSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!debt.contactPerson.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = TextTertiary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = debt.contactPerson,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(horizontalAlignment = Alignment.End) {
                    if (debt.isSettled) {
                        AuroraAmount(text = "Lunas", fontSize = 15, color = TacticalMint)
                    } else {
                        AuroraAmount(text = MoneyFormatter.format(remaining), fontSize = 15, color = typeColor)
                    }
                    Text(
                        text = "Total ${MoneyFormatter.format(debt.totalAmount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        fontSize = 10.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Progress bar
            DebtProgressMeter(ratio = ratio, settled = debt.isSettled)

            Spacer(modifier = Modifier.height(10.dp))

            // Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Terbayar ${MoneyFormatter.format(debt.paidAmount)} / " +
                            MoneyFormatter.format(debt.totalAmount),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        fontSize = 10.5.sp
                    )
                    Text(
                        text = "$percentage% terbayar",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (debt.isSettled) TacticalMint else TextSecondary,
                        fontSize = 10.5.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!debt.isSettled) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accentFill())
                                .border(1.dp, StrokeAccentStrong, RoundedCornerShape(10.dp))
                                .clickable { onPay() }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Bayar / Cicil",
                                color = PrimaryAccentHover,
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus",
                            tint = TextTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentDialog(
    debt: DebtEntity,
    accounts: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String?) -> Unit
) {
    val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
    // Nominal bisa diketik bebas. Kalau ada angsuran tetap, isi otomatis 1x angsuran.
    var amountText by remember {
        mutableStateOf(if (debt.monthlyPayment > 0) debt.monthlyPayment.toString() else "")
    }
    val paymentAmount = amountText.toLongOrNull() ?: 0L
    var selectedAccountId by remember {
        mutableStateOf(debt.accountId ?: accounts.firstOrNull()?.id ?: "")
    }
    var note by remember { mutableStateOf("Pembayaran ${debt.title}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = "Catat Pembayaran",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Sisa yang harus dibayar: ${MoneyFormatter.format(remaining)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    fontSize = 12.5.sp
                )

                // Quick full pay or monthly pay
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (debt.monthlyPayment > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WarningAmber.copy(alpha = 0.12f))
                                .border(1.dp, WarningAmber.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                                .clickable { amountText = debt.monthlyPayment.toString() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("1x Angsuran", color = WarningAmber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalMint.copy(alpha = 0.12f))
                            .border(1.dp, TacticalMint.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                            .clickable { amountText = remaining.toString() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Lunasi Semua", color = TacticalMint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input -> amountText = input.filter { it.isDigit() }.take(12) },
                    label = { Text("Nominal pembayaran", color = TextSecondary, fontSize = 12.sp) },
                    leadingIcon = {
                        Text("Rp", color = TextSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = paymentAmount > remaining,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = {
                        Text(
                            text = if (paymentAmount > remaining) {
                                "Melebihi sisa ${MoneyFormatter.format(remaining)}"
                            } else {
                                "Maksimal ${MoneyFormatter.format(remaining)}"
                            },
                            color = if (paymentAmount > remaining) NeonCrimson else TextTertiary,
                            fontSize = 11.sp
                        )
                    },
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

                // Select Account
                SectionLabel("Potong dari akun")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accounts) { acc ->
                        val isSelected = selectedAccountId == acc.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (isSelected) Modifier.background(accentFill())
                                    else Modifier.background(Color.White.copy(alpha = 0.03f))
                                )
                                .then(
                                    if (isSelected) Modifier.border(1.dp, StrokeAccentStrong, RoundedCornerShape(10.dp))
                                    else Modifier.border(1.dp, StrokeSubtle, RoundedCornerShape(10.dp))
                                )
                                .clickable { selectedAccountId = acc.id }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = acc.name,
                                color = if (isSelected) TextPrimary else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Note
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Keterangan", color = TextSecondary, fontSize = 12.sp) },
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
                    if (paymentAmount > 0 && selectedAccountId.isNotBlank()) {
                        onConfirm(paymentAmount.coerceAtMost(remaining), selectedAccountId, note.ifBlank { null })
                    }
                }
            ) {
                Text("Bayar Sekarang", color = PrimaryAccentHover, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}
