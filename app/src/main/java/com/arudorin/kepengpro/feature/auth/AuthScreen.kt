package com.arudorin.kepengpro.feature.auth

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.sync.ConflictChoice
import com.arudorin.kepengpro.core.sync.SyncStatus
import com.arudorin.kepengpro.ui.theme.AuroraButton
import com.arudorin.kepengpro.ui.theme.AuroraGhostButton
import com.arudorin.kepengpro.ui.theme.GlassDivider
import com.arudorin.kepengpro.ui.theme.GlassFillRaised
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
import com.arudorin.kepengpro.ui.theme.SecondaryAccent
import com.arudorin.kepengpro.ui.theme.SecondaryAccentLight
import com.arudorin.kepengpro.ui.theme.SectionLabel
import com.arudorin.kepengpro.ui.theme.StrokeAccentStrong
import com.arudorin.kepengpro.ui.theme.StrokeSubtle
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.TacticalMint

/**
 * Google sign-in. Two moments in one screen:
 *
 * 1. Not signed in — explain what sync does and offer "Masuk dengan Google"
 *    plus "Lewati". Skipping keeps the app fully usable offline.
 * 2. Signed in but both sides hold data — ask how to combine them before
 *    touching either copy.
 */
@Composable
fun AuthScreen(
    status: SyncStatus,
    onGoogleSignIn: (idToken: String) -> Unit,
    onConflictChoice: (ConflictChoice) -> Unit,
    onSkip: () -> Unit,
    onSignOut: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    // The web client id is the OAuth client type 3 entry in google-services.json.
    val webClientId = remember { GoogleAuthConfig.WEB_CLIENT_ID }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (data == null) {
            error = "Masuk dibatalkan."
            return@rememberLauncherForActivityResult
        }
        val token = GoogleSignInHelper.extractIdToken(data)
        if (token == null) {
            error = "Tidak mendapat token dari Google. Coba lagi."
        } else {
            error = null
            onGoogleSignIn(token)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(18.dp))

        BrandMark()

        Spacer(Modifier.height(22.dp))

        Text(
            text = "KEPENG PRO",
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            letterSpacing = 0.14.sp,
            color = TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Sinkronkan keuanganmu antar perangkat",
            fontFamily = PlusJakartaSans,
            fontSize = 12.5.sp,
            color = TextTertiary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(26.dp))

        if (status.hasPendingConflict) {
            ConflictCard(status = status, onChoose = onConflictChoice)
        } else {
            FeatureList()
            Spacer(Modifier.height(22.dp))

            if (status.isBusy) {
                BusyRow(status.message ?: "Menyiapkan sinkronisasi…")
            } else {
                if (status.isSignedIn) {
                    SignedInCard(status = status, onSignOut = onSignOut, onRetry = onRetry)
                } else {
                    AuroraButton(
                        text = "Masuk dengan Google",
                        onClick = {
                            error = null
                            val activity = context.findActivity()
                            val intent = activity?.let { GoogleSignInHelper.signInIntent(it, webClientId) }
                            if (intent == null) {
                                error = "Google Play Services tidak tersedia di perangkat ini."
                            } else {
                                launcher.launch(intent)
                            }
                        },
                        modifier = Modifier.testTag("btn_google_sign_in")
                    )
                    Spacer(Modifier.height(10.dp))
                    AuroraGhostButton(
                        text = "Lewati, pakai tanpa akun",
                        onClick = onSkip,
                        modifier = Modifier.fillMaxWidth().testTag("btn_skip_login")
                    )
                }
            }
        }

        val shown = error ?: status.message
        if (shown != null && !status.hasPendingConflict) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = shown,
                fontFamily = PlusJakartaSans,
                fontSize = 11.5.sp,
                color = if (error != null) MaterialTheme.colorScheme.error else TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "Tanpa akun, semua data tetap tersimpan di perangkat ini.",
            fontFamily = PlusJakartaSans,
            fontSize = 10.5.sp,
            color = TextTertiary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BrandMark() {
    Box(
        modifier = Modifier
            .size(84.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        PrimaryAccent.copy(alpha = 0.30f),
                        SecondaryAccent.copy(alpha = 0.16f)
                    )
                )
            )
            .border(1.dp, StrokeAccentStrong, RoundedCornerShape(26.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "K",
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 40.sp,
            color = Color(0xFFE0E7FF)
        )
    }
}

@Composable
private fun FeatureList() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        FeatureRow(Icons.Default.Sync, "Sinkronisasi otomatis", "Data tersimpan aman di cloud Firebase")
        FeatureRow(Icons.Default.Devices, "Multi-perangkat", "Akses data di HP, tablet, atau perangkat lain")
        FeatureRow(Icons.Default.CloudOff, "Tetap offline-first", "Bekerja penuh offline, sync saat online kembali")
    }
}

@Composable
private fun FeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        fill = GlassFillRaised
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(PrimaryAccent.copy(alpha = 0.14f))
                    .border(1.dp, PrimaryAccent.copy(alpha = 0.24f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = PrimaryAccentHover, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.size(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontFamily = PlusJakartaSans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                Text(subtitle, fontFamily = PlusJakartaSans, fontSize = 10.5.sp, color = TextTertiary)
            }
        }
    }
}

@Composable
private fun BusyRow(message: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = PrimaryAccentHover
        )
        Spacer(Modifier.size(12.dp))
        Text(message, fontFamily = PlusJakartaSans, fontSize = 12.sp, color = TextSecondary)
    }
}

@Composable
private fun SignedInCard(status: SyncStatus, onSignOut: () -> Unit, onRetry: () -> Unit) {
    GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, fill = GlassFillRaised) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(34.dp).background(TacticalMint.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = TacticalMint, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.size(10.dp))
                Column {
                    Text("Tersambung", fontFamily = PlusJakartaSans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                    Text(status.email ?: "Akun Google", fontFamily = PlusJakartaSans, fontSize = 10.5.sp, color = TextTertiary)
                }
            }
            if (status.message != null) {
                GlassDivider()
                Text(status.message, fontFamily = PlusJakartaSans, fontSize = 11.sp, color = TextSecondary)
            }
            AuroraGhostButton(text = "Coba lagi", onClick = onRetry, modifier = Modifier.fillMaxWidth())
            AuroraGhostButton(text = "Keluar akun", onClick = onSignOut, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * The prompt you asked for: both sides hold data, so the user picks.
 * Nothing is written until a choice is made.
 */
@Composable
private fun ConflictCard(status: SyncStatus, onChoose: (ConflictChoice) -> Unit) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        borderColor = StrokeAccentStrong,
        fill = GlassFillRaised,
        glow = PrimaryAccent
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SectionLabel("Perlu keputusan Anda")
            Text(
                text = "Akun Google ini sudah punya data, dan perangkat ini juga punya data.",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = TextPrimary
            )
            Text(
                text = "Pilih cara menggabungkannya. Tidak ada yang terhapus sampai Anda memilih.",
                fontFamily = PlusJakartaSans,
                fontSize = 11.5.sp,
                color = TextSecondary
            )

            ChoiceRow(
                title = "Gabungkan keduanya",
                subtitle = "Semua catatan dari kedua sisi disimpan; editan terbaru menang.",
                recommended = true,
                onClick = { onChoose(ConflictChoice.MERGE) }
            )
            ChoiceRow(
                title = "Pakai data cloud saja",
                subtitle = "Data di perangkat ini diganti dengan data dari akun Google.",
                onClick = { onChoose(ConflictChoice.USE_CLOUD) }
            )
            ChoiceRow(
                title = "Pakai data perangkat ini saja",
                subtitle = "Data cloud diganti dengan data dari perangkat ini.",
                onClick = { onChoose(ConflictChoice.USE_LOCAL) }
            )
        }
    }
}

@Composable
private fun ChoiceRow(title: String, subtitle: String, recommended: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (recommended) PrimaryAccent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f))
            .border(1.dp, if (recommended) StrokeAccentStrong else StrokeSubtle, shape)
            .clickable(onClick = onClick)
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontFamily = PlusJakartaSans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
            if (recommended) {
                Text(
                    "SARAN",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.08.sp,
                    color = SecondaryAccentLight,
                    modifier = Modifier
                        .background(SecondaryAccent.copy(alpha = 0.14f), RoundedCornerShape(9999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Text(subtitle, fontFamily = PlusJakartaSans, fontSize = 10.5.sp, color = TextTertiary)
    }
}

/** Google Sign-In needs the hosting Activity, not just a Context. */
private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
