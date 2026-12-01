package com.arudorin.kepengpro.feature.account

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.database.Account
import com.arudorin.kepengpro.core.database.AccountType
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.money.MoneyFormatter
import com.arudorin.kepengpro.core.money.MoneyParser
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.AuroraGradient
import com.arudorin.kepengpro.ui.theme.ErrorRed
import com.arudorin.kepengpro.ui.theme.GlassDivider
import com.arudorin.kepengpro.core.ui.resolveCategoryIcon
import com.arudorin.kepengpro.ui.theme.GlassIconTile
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
import com.arudorin.kepengpro.ui.theme.SectionLabel
import com.arudorin.kepengpro.ui.theme.ScreenHeader
import com.arudorin.kepengpro.ui.theme.StrokeAccentStrong
import com.arudorin.kepengpro.ui.theme.StrokeSubtle
import com.arudorin.kepengpro.ui.theme.SurfaceContainerHigh
import com.arudorin.kepengpro.ui.theme.TacticalMint
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.accentFill
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun AccountListScreen(
    accounts: List<AccountWithBalance>,
    onAddAccount: (Account) -> Unit,
    onUpdateAccount: (Account) -> Unit,
    onArchiveAccount: (String) -> Unit,
    onUnarchiveAccount: (String) -> Unit,
    onDeleteAccountPermanently: (String) -> Unit,
    onReconcile: (accountId: String, actualBalance: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddDialog by remember { mutableStateOf(false) }
    var accountToEdit by remember { mutableStateOf<AccountWithBalance?>(null) }
    var accountToReconcile by remember { mutableStateOf<AccountWithBalance?>(null) }
    var accountToDelete by remember { mutableStateOf<AccountWithBalance?>(null) }

    val activeAccounts = accounts.filter { !it.isArchived }
    val totalBalance = activeAccounts.filter { it.includeInTotal }.sumOf { it.currentBalance }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        floatingActionButton = {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(19.dp),
                        ambientColor = PrimaryAccent,
                        spotColor = PrimaryAccent
                    )
                    .clip(RoundedCornerShape(19.dp))
                    .background(AuroraGradient)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(19.dp))
                    .clickable { showAddDialog = true }
                    .testTag("fab_add_account"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tambah Akun",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Header ─────────────────────────────────────────────────────
            item {
                ScreenHeader(title = "Akun", eyebrow = "Kelola")
            }

            // ── Summary ────────────────────────────────────────────────────
            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        SectionLabel("Total saldo aktif", color = TextTertiary)
                        Spacer(modifier = Modifier.height(6.dp))
                        AuroraAmount(
                            text = MoneyFormatter.format(totalBalance),
                            fontSize = 24
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${activeAccounts.size} akun aktif",
                            fontFamily = PlusJakartaSans,
                            fontSize = 11.sp,
                            color = TextTertiary
                        )
                    }
                }
            }

            if (accounts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Belum ada akun",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tambahkan akun untuk mulai mencatat saldo",
                            fontFamily = PlusJakartaSans,
                            fontSize = 11.5.sp,
                            color = TextTertiary
                        )
                    }
                }
            } else {
                item { AccountSectionLabel("Daftar akun") }
                items(accounts, key = { it.id }) { acc ->
                    AccountCardItem(
                        account = acc,
                        onEdit = { accountToEdit = acc },
                        onReconcile = { accountToReconcile = acc },
                        onDelete = { accountToDelete = acc },
                        onArchiveToggle = {
                            if (acc.isArchived) {
                                onUnarchiveAccount(acc.id)
                            } else {
                                if (acc.currentBalance != 0L) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Akun hanya bisa diarsipkan jika saldonya Rp 0!")
                                    }
                                } else {
                                    onArchiveAccount(acc.id)
                                }
                            }
                        }
                    )
                }
            }
        }

        // Add Account Dialog
        if (showAddDialog) {
            AccountFormDialog(
                title = "Tambah Akun Baru",
                initialName = "",
                initialType = AccountType.CASH,
                initialBalance = 0L,
                initialIncludeInTotal = true,
                onDismiss = { showAddDialog = false },
                onConfirm = { name, type, balance, includeInTotal ->
                    val newAcc = Account(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        type = type.name,
                        initialBalance = balance,
                        includeInTotal = includeInTotal,
                        icon = when (type) {
                            AccountType.CASH -> "wallet"
                            AccountType.BANK -> "account_balance"
                            AccountType.EWALLET -> "smartphone"
                            AccountType.CREDIT -> "credit_card"
                            else -> "account_balance_wallet"
                        }
                    )
                    onAddAccount(newAcc)
                    showAddDialog = false
                }
            )
        }

        // Edit Account Dialog
        accountToEdit?.let { acc ->
            val curType = try { AccountType.valueOf(acc.type) } catch (e: Exception) { AccountType.CASH }
            AccountFormDialog(
                title = "Ubah Akun",
                initialName = acc.name,
                initialType = curType,
                initialBalance = acc.initialBalance,
                initialIncludeInTotal = acc.includeInTotal,
                isEdit = true,
                onDismiss = { accountToEdit = null },
                onConfirm = { name, type, _, includeInTotal ->
                    val updated = Account(
                        id = acc.id,
                        name = name,
                        type = type.name,
                        initialBalance = acc.initialBalance,
                        includeInTotal = includeInTotal,
                        colorHex = acc.colorHex,
                        icon = acc.icon,
                        sortOrder = acc.sortOrder,
                        isArchived = acc.isArchived,
                        createdAt = acc.createdAt
                    )
                    onUpdateAccount(updated)
                    accountToEdit = null
                }
            )
        }

        // Reconciliation Dialog
        accountToReconcile?.let { acc ->
            ReconcileDialog(
                account = acc,
                onDismiss = { accountToReconcile = null },
                onConfirm = { actualBalance ->
                    onReconcile(acc.id, actualBalance)
                    accountToReconcile = null
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Saldo akun ${acc.name} berhasil direkonsiliasi!")
                    }
                }
            )
        }

        // Delete Account Confirmation Dialog
        accountToDelete?.let { acc ->
            AlertDialog(
                onDismissRequest = { accountToDelete = null },
                containerColor = SurfaceContainerHigh,
                shape = RoundedCornerShape(20.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "Hapus Akun '${acc.name}'?",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "PERINGATAN: Menghapus akun ini akan menghapus saldo (${MoneyFormatter.format(acc.currentBalance)}) dan seluruh riwayat transaksi yang terhubung dengan akun ini secara permanen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tindakan ini tidak dapat dibatalkan. Apakah Anda yakin ingin melanjutkan?",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteAccountPermanently(acc.id)
                            accountToDelete = null
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Akun '${acc.name}' dan seluruh riwayatnya berhasil dihapus.")
                            }
                        }
                    ) {
                        Text("Ya, Hapus Permanen", color = ErrorRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { accountToDelete = null }) {
                        Text("Batal", color = TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun AccountSectionLabel(text: String) {
    SectionLabel(
        text = text,
        modifier = Modifier.padding(start = 2.dp, top = 4.dp)
    )
}

/** Account-type glyph, independent of the per-account custom icon. */
private fun accountTypeIcon(type: String): ImageVector = when (type) {
    AccountType.BANK.name -> Icons.Default.AccountBalance
    AccountType.EWALLET.name -> Icons.Default.Smartphone
    AccountType.CREDIT.name -> Icons.Default.CreditCard
    AccountType.SAVINGS.name -> Icons.Default.Savings
    AccountType.CASH.name -> Icons.Default.AccountBalanceWallet
    else -> Icons.Default.AccountBalanceWallet
}

@Composable
fun AccountCardItem(
    account: AccountWithBalance,
    onEdit: () -> Unit,
    onReconcile: () -> Unit,
    onDelete: () -> Unit,
    onArchiveToggle: () -> Unit
) {
    val typeDisplayName = try {
        AccountType.valueOf(account.type).displayName
    } catch (e: Exception) {
        account.type
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (account.isArchived) 0.55f else 1f),
        cornerRadius = 16.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassIconTile(
                        icon = account.icon
                            ?.takeIf { it.isNotBlank() }
                            ?.let { resolveCategoryIcon(it) }
                            ?: accountTypeIcon(account.type),
                        tint = if (account.currentBalance >= 0) TacticalMint else NeonCrimson,
                        size = 40.dp,
                        cornerRadius = 13.dp,
                        iconSize = 19.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.name,
                            fontFamily = PlusJakartaSans,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (account.isArchived) "$typeDisplayName • Arsip" else typeDisplayName,
                            fontFamily = PlusJakartaSans,
                            fontSize = 10.5.sp,
                            color = TextTertiary,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(horizontalAlignment = Alignment.End) {
                    val isNegative = account.currentBalance < 0
                    AuroraAmount(
                        text = MoneyFormatter.format(account.currentBalance),
                        fontSize = 14,
                        color = if (isNegative) NeonCrimson else TextPrimary
                    )
                    if (!account.includeInTotal) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tidak dihitung",
                            fontFamily = PlusJakartaSans,
                            fontSize = 9.5.sp,
                            color = TextTertiary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            GlassDivider()
            Spacer(modifier = Modifier.height(4.dp))

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rekonsiliasi
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onReconcile)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = "Rekonsiliasi",
                        tint = TacticalMint,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Rekonsiliasi",
                        fontFamily = PlusJakartaSans,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TacticalMint
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                AccountIconAction(
                    icon = Icons.Default.Edit,
                    contentDescription = "Ubah",
                    tint = TextSecondary,
                    onClick = onEdit
                )
                AccountIconAction(
                    icon = Icons.Default.Delete,
                    contentDescription = "Hapus Akun",
                    tint = NeonCrimson,
                    onClick = onDelete
                )
                AccountIconAction(
                    icon = if (account.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                    contentDescription = if (account.isArchived) "Pulihkan" else "Arsipkan",
                    tint = TextTertiary,
                    onClick = onArchiveToggle
                )
            }
        }
    }
}

@Composable
private fun AccountIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(34.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun AccountFormDialog(
    title: String,
    initialName: String,
    initialType: AccountType,
    initialBalance: Long,
    initialIncludeInTotal: Boolean,
    isEdit: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: AccountType, balance: Long, includeInTotal: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedType by remember { mutableStateOf(initialType) }
    var balanceText by remember { mutableStateOf(if (isEdit) initialBalance.toString() else "") }
    var includeInTotal by remember { mutableStateOf(initialIncludeInTotal) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = title,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Akun", color = TextSecondary) },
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

                Text(
                    text = "Tipe Akun",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    fontWeight = FontWeight.Bold
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AccountType.values()) { type ->
                        val isSelected = selectedType == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9999.dp))
                                .then(
                                    if (isSelected) Modifier.background(accentFill())
                                    else Modifier.background(Color.White.copy(alpha = 0.045f))
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) StrokeAccentStrong else StrokeSubtle,
                                    RoundedCornerShape(9999.dp)
                                )
                                .clickable { selectedType = type }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = type.displayName,
                                fontFamily = PlusJakartaSans,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) TextPrimary else TextSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                if (!isEdit) {
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it },
                        label = { Text("Saldo Awal (Rp)", color = TextSecondary) },
                        supportingText = {
                            val parsed = MoneyParser.parse(balanceText)
                            Text(MoneyFormatter.format(parsed), color = TacticalMint, fontSize = 11.sp)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hitung dalam Total Saldo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Switch(
                        checked = includeInTotal,
                        onCheckedChange = { includeInTotal = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PrimaryAccent,
                            uncheckedThumbColor = TextTertiary,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                            uncheckedBorderColor = StrokeSubtle
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        val bal = MoneyParser.parse(balanceText)
                        onConfirm(name, selectedType, bal, includeInTotal)
                    }
                }
            ) {
                Text(
                    text = "Simpan",
                    color = PrimaryAccentHover,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}

@Composable
fun ReconcileDialog(
    account: AccountWithBalance,
    onDismiss: () -> Unit,
    onConfirm: (actualBalance: Long) -> Unit
) {
    var actualBalanceText by remember { mutableStateOf(account.currentBalance.toString()) }
    val parsedActual = MoneyParser.parse(actualBalanceText)
    val diff = parsedActual - account.currentBalance

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Rekonsiliasi Saldo",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Akun: ${account.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Saldo di aplikasi saat ini: ${MoneyFormatter.format(account.currentBalance)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = actualBalanceText,
                    onValueChange = { actualBalanceText = it },
                    label = { Text("Saldo Sebenarnya (Real)", color = TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = TacticalMint,
                        unfocusedBorderColor = StrokeSubtle,
                        focusedContainerColor = Color.White.copy(alpha = 0.045f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.045f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Difference indicator
                val diffColor = if (diff >= 0) TacticalMint else NeonCrimson
                val diffSign = if (diff >= 0) "+" else ""
                Text(
                    text = "Penyesuaian: $diffSign${MoneyFormatter.format(diff)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = diffColor
                )

                Text(
                    text = "Sistem akan membuat transaksi penyesuaian otomatis bertanggal hari ini. Penyesuaian ini tidak mempengaruhi laporan pengeluaran Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(parsedActual) }
            ) {
                Text("Terapkan", color = TacticalMint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}
