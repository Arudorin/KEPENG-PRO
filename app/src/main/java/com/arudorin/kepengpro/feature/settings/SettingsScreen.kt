package com.arudorin.kepengpro.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.arudorin.kepengpro.core.sync.SyncStatus
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Logout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.export.CsvExportResult
import com.arudorin.kepengpro.core.export.ImportReport
import com.arudorin.kepengpro.core.export.SampleDataDeletionReport
import com.arudorin.kepengpro.ui.theme.AuroraGradient
import com.arudorin.kepengpro.ui.theme.ErrorRed
import com.arudorin.kepengpro.ui.theme.GlassDivider
import com.arudorin.kepengpro.ui.theme.GlassFillRaised
import com.arudorin.kepengpro.ui.theme.GlassIconButton
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
import com.arudorin.kepengpro.ui.theme.SecondaryAccentLight
import com.arudorin.kepengpro.ui.theme.SectionLabel
import com.arudorin.kepengpro.ui.theme.ScreenHeader
import com.arudorin.kepengpro.ui.theme.StrokeAccentStrong
import com.arudorin.kepengpro.ui.theme.StrokeSubtle
import com.arudorin.kepengpro.ui.theme.SuccessGreen
import com.arudorin.kepengpro.ui.theme.SurfaceContainerHigh
import com.arudorin.kepengpro.ui.theme.TacticalMint
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.accentFill
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    startDay: Int,
    onStartDayChange: (Int) -> Unit,
    isBalanceHidden: Boolean,
    onToggleBalanceHidden: (Boolean) -> Unit,
    isBackgroundAnimated: Boolean = true,
    onToggleBackgroundAnimated: (Boolean) -> Unit = {},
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
    syncStatus: SyncStatus = SyncStatus(),
    onSyncNow: () -> Unit = {},
    onRestoreFromCloud: () -> Unit = {},
    onSignInRequest: () -> Unit = {},
    onSignOut: () -> Unit = {},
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
        containerColor = Color.Transparent
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Header ─────────────────────────────────────────────────────
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onNavigateBack,
                        contentDescription = "Kembali ke Beranda"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    ScreenHeader(
                        title = "Preferensi",
                        eyebrow = "Pengaturan",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ── Identity ───────────────────────────────────────────────────
            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    fill = GlassFillRaised
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(accentFill())
                                .border(
                                    1.dp,
                                    PrimaryAccentHover.copy(alpha = 0.35f),
                                    RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "A",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp,
                                color = TextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.width(13.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Data lokal",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tidak terhubung ke cloud",
                                fontFamily = PlusJakartaSans,
                                fontSize = 10.5.sp,
                                color = TextTertiary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9999.dp))
                                .background(SuccessGreen.copy(alpha = 0.10f))
                                .border(
                                    1.dp,
                                    SuccessGreen.copy(alpha = 0.28f),
                                    RoundedCornerShape(9999.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "AMAN",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.06.sp,
                                color = SuccessGreen
                            )
                        }
                    }
                }
            }

            // ── Periode & tampilan ─────────────────────────────────────────
            item { SettingsSectionHeader("Periode & tampilan") }
            item {
                SettingsGroup {
                    SettingsRow(
                        icon = Icons.Default.CalendarMonth,
                        iconTint = PrimaryAccentHover,
                        label = "Tanggal Mulai Periode",
                        onClick = { showStartDayDialog = true }
                    ) {
                        TrailingValue("Tanggal $startDay")
                        RowChevron()
                    }
                    GlassDivider()
                    SettingsRow(
                        icon = if (isBalanceHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        iconTint = PrimaryAccentHover,
                        label = "Sembunyikan Saldo"
                    ) {
                        GlassSwitchPill(
                            checked = isBalanceHidden,
                            onCheckedChange = onToggleBalanceHidden
                        )
                    }
                    GlassDivider()
                    SettingsRow(
                        icon = Icons.Default.AutoAwesome,
                        iconTint = PrimaryAccentHover,
                        label = "Animasi Latar Belakang",
                        onClick = { onToggleBackgroundAnimated(!isBackgroundAnimated) }
                    ) {
                        GlassSwitchPill(
                            checked = isBackgroundAnimated,
                            onCheckedChange = onToggleBackgroundAnimated
                        )
                    }
                }
            }

            // ── Keamanan ───────────────────────────────────────────────────
            item { SettingsSectionHeader("Keamanan") }
            item {
                SettingsGroup {
                    SettingsRow(
                        icon = if (isAppLockEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                        iconTint = PrimaryAccentHover,
                        label = "Kunci Aplikasi (PIN)",
                        onClick = {
                            if (isAppLockEnabled) {
                                onSetAppPin(null)
                            } else {
                                showPinDialog = true
                            }
                        }
                    ) {
                        Text(
                            text = if (isAppLockEnabled) "Aktif" else "Nonaktif",
                            fontFamily = PlusJakartaSans,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isAppLockEnabled) TacticalMint else TextTertiary
                        )
                    }
                    GlassDivider()
                    SettingsRow(
                        icon = Icons.Default.AccountBalanceWallet,
                        iconTint = PrimaryAccentHover,
                        label = "Kelola Akun & Dompet",
                        onClick = onNavigateAccounts
                    ) {
                        RowChevron()
                    }
                }
            }

            // ── Akun & sinkronisasi ───────────────────────────────────────
            item { SettingsSectionHeader("Akun & sinkronisasi") }
            item {
                SettingsGroup {
                    if (syncStatus.isSignedIn) {
                        SettingsRow(
                            icon = Icons.Default.CloudDone,
                            iconTint = TacticalMint,
                            label = "Tersambung ke cloud",
                            onClick = {}
                        ) {
                            Text(
                                text = syncStatus.email ?: "Akun Google",
                                fontSize = 11.sp,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp)
                            )
                        }
                        GlassDivider()
                        SettingsRow(
                            icon = Icons.Default.Sync,
                            iconTint = PrimaryAccentHover,
                            label = if (syncStatus.isBusy) "Menyinkronkan…" else "Sinkronkan sekarang",
                            onClick = { if (!syncStatus.isBusy) onSyncNow() }
                        ) {
                            RowChevron()
                        }
                        GlassDivider()
                        SettingsRow(
                            icon = Icons.Default.CloudDownload,
                            iconTint = SecondaryAccentLight,
                            label = "Pulihkan dari cloud",
                            onClick = { if (!syncStatus.isBusy) onRestoreFromCloud() }
                        ) {
                            RowChevron()
                        }
                        GlassDivider()
                        SettingsRow(
                            icon = Icons.Default.Logout,
                            iconTint = TextTertiary,
                            label = "Keluar akun",
                            onClick = onSignOut
                        ) {
                            RowChevron()
                        }
                    } else {
                        SettingsRow(
                            icon = Icons.Default.CloudOff,
                            iconTint = TextTertiary,
                            label = "Belum masuk akun",
                            onClick = onSignInRequest
                        ) {
                            Text("Masuk", fontSize = 11.sp, color = PrimaryAccentHover)
                        }
                    }
                    if (syncStatus.message != null) {
                        GlassDivider()
                        Text(
                            text = syncStatus.message!!,
                            fontSize = 10.5.sp,
                            color = TextTertiary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // ── Data ───────────────────────────────────────────────────────
            item { SettingsSectionHeader("Data") }
            item {
                SettingsGroup {
                    // Backup JSON -> ACTION_CREATE_DOCUMENT
                    SettingsRow(
                        icon = Icons.Default.FileUpload,
                        iconTint = SecondaryAccentLight,
                        label = "Cadangkan Data (JSON)",
                        onClick = {
                            if (isBusy) return@SettingsRow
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
                    ) {
                        RowChevron()
                    }
                    GlassDivider()

                    // Restore JSON -> ACTION_OPEN_DOCUMENT
                    SettingsRow(
                        icon = Icons.Default.FileDownload,
                        iconTint = SecondaryAccentLight,
                        label = "Pulihkan Data (JSON)",
                        onClick = {
                            if (isBusy) return@SettingsRow
                            openJsonLauncher.launch(arrayOf("*/*"))
                        }
                    ) {
                        RowChevron()
                    }
                    GlassDivider()

                    // Export CSV -> ACTION_CREATE_DOCUMENT
                    SettingsRow(
                        icon = Icons.Default.Download,
                        iconTint = SecondaryAccentLight,
                        label = "Ekspor Transaksi (CSV)",
                        onClick = {
                            if (isBusy) return@SettingsRow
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
                    ) {
                        RowChevron()
                    }
                }
            }

            // ── Data contoh ────────────────────────────────────────────────
            item { SettingsSectionHeader("Data contoh") }
            item {
                SettingsGroup {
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
                    GlassDivider()
                    SettingsActionRow(
                        icon = Icons.Default.Delete,
                        iconTint = TextTertiary,
                        title = "Hapus Data Contoh",
                        subtitle = "Hapus transaksi, hutang & anggaran simulasi; akun Anda tetap aman",
                        onClick = { showDeleteSampleDialog = true }
                    )
                }
            }

            // ── About ──────────────────────────────────────────────────────
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "KEPENG PRO v2.0",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Text(
                        text = "Aplikasi Manajemen Keuangan Pribadi Berdaulat",
                        fontFamily = PlusJakartaSans,
                        fontSize = 10.5.sp,
                        color = TextTertiary
                    )
                    Text(
                        text = "100% Offline • Zero Tracking • Data Milik Anda Sepenuhnya",
                        fontFamily = PlusJakartaSans,
                        fontSize = 10.sp,
                        color = TextTertiary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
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
                containerColor = SurfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "Hapus Data Contoh?",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = PlusJakartaSans
                    )
                },
                text = {
                    Text(
                        text = "Semua transaksi, hutang/piutang, dan anggaran contoh akan dihapus. Akun dan data buatan Anda tidak akan disentuh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        fontFamily = PlusJakartaSans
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
                        Text(
                            text = "Hapus",
                            color = ErrorRed,
                            fontWeight = FontWeight.Bold,
                            fontFamily = PlusJakartaSans
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteSampleDialog = false }) {
                        Text("Batal", color = TextSecondary, fontFamily = PlusJakartaSans)
                    }
                }
            )
        }

        // Import result report
        if (importReportText != null) {
            AlertDialog(
                onDismissRequest = { importReportText = null },
                containerColor = SurfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "Laporan Impor",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = PlusJakartaSans
                    )
                },
                text = {
                    Column {
                        Text(
                            text = importReportText ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            fontFamily = PlusJakartaSans
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { importReportText = null }) {
                        Text(
                            text = "Tutup",
                            color = PrimaryAccentHover,
                            fontWeight = FontWeight.Bold,
                            fontFamily = PlusJakartaSans
                        )
                    }
                }
            )
        }
    }
}

private fun todayStamp(): String =
    java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)

/** Grouped settings block: resting glass with hairline dividers between rows. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

/** One settings row: 16dp leading icon, 12.5sp label, trailing control. */
@Composable
private fun SettingsRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            fontFamily = PlusJakartaSans,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            trailing()
        }
    }
}

@Composable
private fun TrailingValue(text: String) {
    Text(
        text = text,
        fontFamily = PlusJakartaSans,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = TextSecondary
    )
}

@Composable
private fun RowChevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
        contentDescription = null,
        tint = TextTertiary,
        modifier = Modifier.size(14.dp)
    )
}

/** 38×22dp pill switch drawn with the Aurora gradient when on. */
@Composable
private fun GlassSwitchPill(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .width(38.dp)
            .height(22.dp)
            .then(
                if (checked) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = shape,
                        ambientColor = PrimaryAccent,
                        spotColor = PrimaryAccent
                    )
                } else Modifier
            )
            .clip(shape)
            .then(
                if (checked) Modifier.background(AuroraGradient)
                else Modifier.background(Color.White.copy(alpha = 0.10f))
            )
            .then(if (checked) Modifier else Modifier.border(1.dp, StrokeSubtle, shape))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(2.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun SettingsSectionHeader(title: String) {
    SectionLabel(
        text = title,
        modifier = Modifier.padding(start = 2.dp, top = 4.dp)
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
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = PlusJakartaSans,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = PlusJakartaSans,
                fontSize = 10.5.sp,
                color = TextTertiary
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        RowChevron()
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
        containerColor = SurfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Pilih Tanggal Mulai Periode",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontFamily = PlusJakartaSans
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Pilih tanggal awal penghitungan (misal tanggal gajian):",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    fontFamily = PlusJakartaSans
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
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (isSelected) {
                                        Modifier.background(accentFill())
                                    } else {
                                        Modifier.background(Color.White.copy(alpha = 0.045f))
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) StrokeAccentStrong else StrokeSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selected = day },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tgl $day",
                                fontFamily = PlusJakartaSans,
                                color = if (isSelected) TextPrimary else TextSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(selected) }) {
                Text(
                    text = "Terapkan",
                    color = PrimaryAccentHover,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PlusJakartaSans
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary, fontFamily = PlusJakartaSans)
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
        containerColor = SurfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Pasang PIN Aplikasi",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontFamily = PlusJakartaSans
            )
        },
        text = {
            Column {
                Text(
                    text = "Masukkan 4 digit PIN pengaman:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    fontFamily = PlusJakartaSans
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all { char -> char.isDigit() }) pin = it },
                    label = {
                        Text(
                            text = "4-Digit PIN",
                            color = TextSecondary,
                            fontFamily = PlusJakartaSans
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = PrimaryAccentHover,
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
                onClick = { if (pin.length == 4) onConfirm(pin) }
            ) {
                Text(
                    text = "Aktifkan",
                    color = PrimaryAccentHover,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PlusJakartaSans
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary, fontFamily = PlusJakartaSans)
            }
        }
    )
}
