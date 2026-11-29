package com.example.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.export.CsvExportResult
import com.example.core.export.ImportReport
import com.example.core.export.SampleDataDeletionReport
import com.example.core.ui.GlassCard
import com.example.core.ui.TacticalCard
import com.example.ui.theme.BackgroundRoot
import com.example.ui.theme.DeepCarmine
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.SpaceGrotesk
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceInput
import com.example.ui.theme.TacticalMint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlinx.coroutines.launch
import com.example.ui.theme.ElectricCyan

@Composable
fun SettingsScreen(
    startDay: Int,
    onStartDayChange: (Int) -> Unit,
    isBalanceHidden: Boolean,
    onToggleBalanceHidden: (Boolean) -> Unit,
    isAppLockEnabled: Boolean,
    onSetAppPin: (String?) -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: suspend (String) -> Result<ImportReport>,
    onExportCsv: suspend () -> CsvExportResult,
    onWriteTextToUri: suspend (Uri, String) -> Result<Unit>,
    onReadTextFromUri: suspend (Uri) -> Result<String>,
    onDeleteSampleData: suspend () -> Result<SampleDataDeletionReport>,
    onSeedSampleData: () -> Unit,
    onNavigateAccounts: () -> Unit,
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPinDialog by remember { mutableStateOf(false) }
    var showStartDayDialog by remember { mutableStateOf(false) }
    var showDeleteSampleDialog by remember { mutableStateOf(false) }
    var importReportText by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    // Konten yang menunggu berkas tujuan dipilih lewat ACTION_CREATE_DOCUMENT.
    var pendingJson by remember { mutableStateOf<String?>(null) }
    var pendingCsv by remember { mutableStateOf<String?>(null) }

    fun showMessage(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingJson
        pendingJson = null
        if (uri == null || content == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            onWriteTextToUri(uri, content)
                .onSuccess { showMessage("Cadangan JSON berhasil disimpan ke berkas.") }
                .onFailure { showMessage("Gagal menulis JSON: ${it.message ?: "kesalahan tidak dikenal"}") }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingCsv
        pendingCsv = null
        if (uri == null || content == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            onWriteTextToUri(uri, content)
                .onSuccess { showMessage("CSV berhasil disimpan ke berkas.") }
                .onFailure { showMessage("Gagal menulis CSV: ${it.message ?: "kesalahan tidak dikenal"}") }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isBusy = true
            val json = onReadTextFromUri(uri)
            if (json.isFailure) {
                isBusy = false
                showMessage("Gagal membaca berkas: ${json.exceptionOrNull()?.message ?: "kesalahan tidak dikenal"}")
                return@launch
            }
            val result = onImportJson(json.getOrThrow())
            isBusy = false
            importReportText = result.fold(
                onSuccess = { report -> report.summaryText() },
                onFailure = { error -> "Impor dibatalkan: ${error.message ?: "format tidak valid"}" }
            )
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = BackgroundRoot
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Back Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, OutlineHairline, RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Beranda",
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "Pengaturan & Akun",
                            fontFamily = SpaceGrotesk,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Kelola rekening, kedaulatan data & privasi",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            fontFamily = SpaceGrotesk
                        )
                    }
                }
            }

            // 1. Rekening & Akun Keuangan (Moved here from main tabs)
            item {
                SettingsSectionHeader("REKENING & DOMPET KEUANGAN")
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16, backgroundColor = SurfaceBase) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateAccounts() },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = NeonCrimson,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Kelola Akun & Dompet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontFamily = SpaceGrotesk
                                    )
                                    Text(
                                        text = "Atur bank, e-wallet, uang tunai, atau hapus akun",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        fontFamily = SpaceGrotesk
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. Financial Period
            item {
                SettingsSectionHeader("PERIODE KEUANGAN")
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16, backgroundColor = SurfaceBase) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showStartDayDialog = true },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = NeonCrimson,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Tanggal Mulai Periode",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontFamily = SpaceGrotesk
                                    )
                                    Text(
                                        text = "Siklus bulanan dimulai tiap tanggal $startDay",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        fontFamily = SpaceGrotesk
                                    )
                                }
                            }
                            Text(
                                text = "Tgl $startDay",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = NeonCrimson,
                                fontFamily = SpaceGrotesk
                            )
                        }
                    }
                }
            }

            // 3. Security & Privacy
            item {
                SettingsSectionHeader("KEAMANAN & PRIVASI")
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // Balance hiding toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isBalanceHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = TacticalMint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Sembunyikan Saldo",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontFamily = SpaceGrotesk
                                    )
                                    Text(
                                        text = "Samarkan nominal saldo secara bawaan di Beranda",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        fontFamily = SpaceGrotesk
                                    )
                                }
                            }
                            Switch(
                                checked = isBalanceHidden,
                                onCheckedChange = onToggleBalanceHidden,
                                colors = SwitchDefaults.colors(checkedThumbColor = NeonCrimson, checkedTrackColor = DeepCarmine)
                            )
                        }

                        // App PIN lock
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isAppLockEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = null,
                                    tint = NeonCrimson,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Kunci Aplikasi (PIN)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontFamily = SpaceGrotesk
                                    )
                                    Text(
                                        text = if (isAppLockEnabled) "PIN aktif dan mengamankan aplikasi" else "Belum dipasang PIN keamanan",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        fontFamily = SpaceGrotesk
                                    )
                                }
                            }
                            Switch(
                                checked = isAppLockEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        showPinDialog = true
                                    } else {
                                        onSetAppPin(null)
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = NeonCrimson, checkedTrackColor = DeepCarmine)
                            )
                        }
                    }
                }
            }

            // 4. Backup, Restore, Export
            item {
                SettingsSectionHeader("DATA & CADANGAN LOKAL")
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Backup JSON -> ACTION_CREATE_DOCUMENT
                        SettingsActionRow(
                            icon = Icons.Default.FileUpload,
                            iconTint = TacticalMint,
                            title = "Cadangkan Data (JSON)",
                            subtitle = "Simpan seluruh akun, kategori, transaksi, anggaran, hutang & pengaturan ke berkas",
                            onClick = {
                                if (isBusy) return@SettingsActionRow
                                coroutineScope.launch {
                                    isBusy = true
                                    val json = runCatching { onExportJson() }
                                    isBusy = false
                                    json.onSuccess { content ->
                                        pendingJson = content
                                        createJsonLauncher.launch("kepeng_backup_${todayStamp()}.json")
                                    }.onFailure {
                                        showMessage("Gagal menyiapkan JSON: ${it.message ?: "kesalahan tidak dikenal"}")
                                    }
                                }
                            }
                        )

                        // Restore JSON -> ACTION_OPEN_DOCUMENT
                        SettingsActionRow(
                            icon = Icons.Default.FileDownload,
                            iconTint = NeonCrimson,
                            title = "Pulihkan Data (JSON)",
                            subtitle = "Pilih berkas cadangan JSON untuk diimpor (upsert berdasarkan ID)",
                            onClick = {
                                if (isBusy) return@SettingsActionRow
                                openJsonLauncher.launch(arrayOf("*/*"))
                            }
                        )

                        // Export CSV -> ACTION_CREATE_DOCUMENT
                        SettingsActionRow(
                            icon = Icons.Default.Download,
                            iconTint = ElectricCyan,
                            title = "Ekspor Transaksi (CSV)",
                            subtitle = "Semua transaksi + periode, kompatibel Excel & Google Sheets",
                            onClick = {
                                if (isBusy) return@SettingsActionRow
                                coroutineScope.launch {
                                    isBusy = true
                                    val csv = runCatching { onExportCsv() }
                                    isBusy = false
                                    csv.onSuccess { result ->
                                        pendingCsv = result.content
                                        showMessage("${result.rowCount} transaksi disiapkan; salinan lokal: ${result.file.name}")
                                        createCsvLauncher.launch(result.file.name)
                                    }.onFailure {
                                        showMessage("Gagal menyiapkan CSV: ${it.message ?: "kesalahan tidak dikenal"}")
                                    }
                                }
                            }
                        )

                        // Seed Sample Data
                        SettingsActionRow(
                            icon = Icons.Default.Refresh,
                            iconTint = TextTertiary,
                            title = "Isi Data Simulasi Contoh",
                            subtitle = "Tambahkan beberapa contoh transaksi untuk eksplorasi",
                            onClick = {
                                onSeedSampleData()
                                showMessage("Data simulasi berhasil dimuat!")
                            }
                        )

                        // Delete Sample Data
                        SettingsActionRow(
                            icon = Icons.Default.Delete,
                            iconTint = NeonCrimson,
                            title = "Hapus Data Contoh",
                            subtitle = "Hapus transaksi, hutang & anggaran simulasi; akun Anda tetap aman",
                            onClick = { showDeleteSampleDialog = true }
                        )
                    }
                }
            }

            // 5. About App
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "KEPENG PRO v1.1",
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Aplikasi Manajemen Keuangan Pribadi Berdaulat",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            fontFamily = SpaceGrotesk
                        )
                        Text(
                            text = "100% Offline • Zero Tracking • Data Milik Anda Sepenuhnya",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = SpaceGrotesk,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Start Day Dialog
        if (showStartDayDialog) {
            StartDayDialog(
                currentDay = startDay,
                onDismiss = { showStartDayDialog = false },
                onSelect = { day ->
                    onStartDayChange(day)
                    showStartDayDialog = false
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Tanggal mulai periode diubah menjadi tanggal $day")
                    }
                }
            )
        }

        // PIN Dialog
        if (showPinDialog) {
            PinSetupDialog(
                onDismiss = { showPinDialog = false },
                onConfirm = { pin ->
                    onSetAppPin(pin)
                    showPinDialog = false
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("PIN aplikasi berhasil diaktifkan!")
                    }
                }
            )
        }

        // Delete sample data confirmation
        if (showDeleteSampleDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteSampleDialog = false },
                containerColor = SurfaceElevated,
                title = { Text("Hapus Data Contoh?", color = TextPrimary, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk) },
                text = {
                    Text(
                        text = "Semua transaksi, hutang/piutang, dan anggaran contoh akan dihapus. Akun dan data buatan Anda tidak akan disentuh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        fontFamily = SpaceGrotesk
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteSampleDialog = false
                        coroutineScope.launch {
                            isBusy = true
                            val result = onDeleteSampleData()
                            isBusy = false
                            result.onSuccess { report -> showMessage(report.summaryText()) }
                                .onFailure { showMessage("Gagal menghapus data contoh: ${it.message ?: "kesalahan tidak dikenal"}") }
                        }
                    }) {
                        Text("Hapus", color = NeonCrimson, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteSampleDialog = false }) {
                        Text("Batal", color = TextSecondary, fontFamily = SpaceGrotesk)
                    }
                }
            )
        }

        // Import result report
        if (importReportText != null) {
            AlertDialog(
                onDismissRequest = { importReportText = null },
                containerColor = SurfaceElevated,
                title = { Text("Laporan Impor", color = TextPrimary, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk) },
                text = {
                    Column {
                        Text(
                            text = importReportText ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            fontFamily = SpaceGrotesk
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { importReportText = null }) {
                        Text("Tutup", color = NeonCrimson, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk)
                    }
                }
            )
        }
    }
}

private fun todayStamp(): String =
    java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)

@Composable
fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        fontWeight = FontWeight.Bold,
        fontFamily = SpaceGrotesk,
        letterSpacing = 0.08.sp,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontFamily = SpaceGrotesk
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    fontFamily = SpaceGrotesk
                )
            }
        }
    }
}

@Composable
fun StartDayDialog(
    currentDay: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    var selected by remember { mutableIntStateOf(currentDay) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = {
            Text("Pilih Tanggal Mulai Periode", color = TextPrimary, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pilih tanggal awal penghitungan (misal tanggal gajian):",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    fontFamily = SpaceGrotesk
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 20, 25, 27).forEach { day ->
                        val isSelected = selected == day
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) NeonCrimson.copy(alpha = 0.2f) else SurfaceInput)
                                .border(1.dp, if (isSelected) NeonCrimson else OutlineHairline, RoundedCornerShape(8.dp))
                                .clickable { selected = day },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tgl $day",
                                color = if (isSelected) NeonCrimson else TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = SpaceGrotesk
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(selected) }) {
                Text("Terapkan", color = NeonCrimson, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary, fontFamily = SpaceGrotesk)
            }
        }
    )
}

@Composable
fun PinSetupDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { Text("Pasang PIN Aplikasi", color = TextPrimary, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk) },
        text = {
            Column {
                Text(
                    text = "Masukkan 4 digit PIN pengaman:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    fontFamily = SpaceGrotesk
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all { char -> char.isDigit() }) pin = it },
                    label = { Text("4-Digit PIN", color = TextSecondary, fontFamily = SpaceGrotesk) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = NeonCrimson,
                        unfocusedBorderColor = OutlineHairline,
                        focusedContainerColor = SurfaceInput,
                        unfocusedContainerColor = SurfaceInput
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (pin.length == 4) onConfirm(pin) }
            ) {
                Text("Aktifkan", color = NeonCrimson, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary, fontFamily = SpaceGrotesk)
            }
        }
    )
}
