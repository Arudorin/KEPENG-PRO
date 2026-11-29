package com.example.feature.onboarding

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.money.MoneyFormatter
import com.example.core.money.MoneyParser
import com.example.core.ui.OfflineStatusBadge
import com.example.ui.theme.AuroraAmount
import com.example.ui.theme.AuroraButton
import com.example.ui.theme.AuroraTextGradient
import com.example.ui.theme.GlassDivider
import com.example.ui.theme.GlassFillRaised
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.PrimaryAccentHover
import com.example.ui.theme.SecondaryAccent
import com.example.ui.theme.SecondaryAccentLight
import com.example.ui.theme.StrokeAccentStrong
import com.example.ui.theme.StrokeSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.accentFill

@Composable
fun OnboardingScreen(
    onComplete: (startDay: Int, accountName: String, initialBalance: Long) -> Unit
) {
    var selectedStartDay by remember { mutableIntStateOf(1) }
    var accountName by remember { mutableStateOf("Dompet Tunai") }
    var initialBalanceText by remember { mutableStateOf("500000") }

    val fieldShape = RoundedCornerShape(12.dp)
    val fieldFill = Color.White.copy(alpha = 0.045f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── Top row: local-first badge ─────────────────────────────────────
        // There is no multi-step wizard here — everything is set up on this one
        // screen — so a "1 / 3" caption would promise steps that never come.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OfflineStatusBadge()
            Text(
                text = "SEKALI SAJA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.09.sp,
                color = TextTertiary
            )
        }

        // ── Headline block ─────────────────────────────────────────────────
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(
                    text = "Mulai dari",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 27.sp,
                    letterSpacing = (-0.02).sp,
                    lineHeight = 34.sp,
                    color = TextPrimary
                )
                Text(
                    text = "angka yang benar.",
                    style = TextStyle(
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 27.sp,
                        letterSpacing = (-0.02).sp,
                        lineHeight = 34.sp,
                        brush = AuroraTextGradient
                    )
                )
            }
            Text(
                text = "Atur periode gajian dan saldo awal. Semua data tetap di perangkat Anda.",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = TextSecondary
            )
        }

        // ── Setup card ─────────────────────────────────────────────────────
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            fill = GlassFillRaised
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Start-day row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Tanggal mulai periode",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Gajian tiap tanggal berapa?",
                            fontSize = 11.5.sp,
                            color = TextTertiary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    StartDayChip(day = selectedStartDay)
                }

                // Day picker — the payroll dates the app supports. Every chip
                // keeps its original testTag so the day is still selectable.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 25, 27, 28).forEach { day ->
                        val isSelected = selectedStartDay == day
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (isSelected) Modifier.background(accentFill())
                                    else Modifier.background(Color.White.copy(alpha = 0.045f))
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) StrokeAccentStrong else StrokeSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedStartDay = day }
                                .testTag("start_day_$day"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tgl $day",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) TextPrimary else TextSecondary
                            )
                        }
                    }
                }

                GlassDivider()

                // Account name field
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "Nama akun pertama",
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = accountName,
                        onValueChange = { accountName = it },
                        placeholder = { Text("Dompet Tunai", color = TextTertiary, fontSize = 14.sp) },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = PrimaryAccent,
                            unfocusedBorderColor = StrokeAccentStrong,
                            focusedContainerColor = fieldFill,
                            unfocusedContainerColor = fieldFill
                        ),
                        shape = fieldShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_account_name")
                    )
                }

                // Initial balance field
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "Saldo awal",
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = initialBalanceText,
                        onValueChange = { initialBalanceText = it },
                        placeholder = {
                            AuroraAmount(text = "Rp 500.000", fontSize = 19, color = TextTertiary)
                        },
                        supportingText = {
                            val parsed = MoneyParser.parse(initialBalanceText)
                            Text(
                                text = MoneyFormatter.format(parsed),
                                color = SecondaryAccentLight,
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.025).sp,
                            color = TextPrimary
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = PrimaryAccent,
                            unfocusedBorderColor = StrokeAccentStrong,
                            focusedContainerColor = fieldFill,
                            unfocusedContainerColor = fieldFill
                        ),
                        shape = fieldShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_initial_balance")
                    )
                }
            }
        }

        // ── Privacy note ───────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SecondaryAccent.copy(alpha = 0.07f))
                .border(1.dp, SecondaryAccent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = SecondaryAccentLight,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp)
            )
            Text(
                text = "Tidak ada akun, tidak ada server. Aplikasi ini bekerja penuh tanpa internet.",
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = TextSecondary
            )
        }

        // ── Primary CTA ────────────────────────────────────────────────────
        Spacer(modifier = Modifier.height(4.dp))

        AuroraButton(
            text = "Lanjut",
            onClick = {
                val initialBal = MoneyParser.parse(initialBalanceText)
                onComplete(selectedStartDay, accountName.ifBlank { "Dompet Utama" }, initialBal)
            },
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            modifier = Modifier.testTag("onboarding_start_button")
        )
    }
}

/** Selected payroll day, drawn as a small accent chip. */
@Composable
private fun StartDayChip(
    day: Int,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(9999.dp)
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(accentFill())
            .border(1.dp, StrokeAccentStrong, shape)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.toString(),
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
            color = PrimaryAccentHover
        )
    }
}
