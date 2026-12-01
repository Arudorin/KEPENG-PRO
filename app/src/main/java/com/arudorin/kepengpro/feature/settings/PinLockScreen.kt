package com.arudorin.kepengpro.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.core.security.PinHasher
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.AuroraGradient
import com.arudorin.kepengpro.ui.theme.ErrorRed
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
import com.arudorin.kepengpro.ui.theme.StrokeSubtle
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.accentFill

@Composable
fun PinLockScreen(
    correctPin: String,
    onUnlocked: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // ── Lock glyph ─────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .size(76.dp)
                .shadow(
                    elevation = 22.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = PrimaryAccent,
                    spotColor = PrimaryAccent
                )
                .clip(RoundedCornerShape(26.dp))
                .background(accentFill())
                .border(
                    1.dp,
                    PrimaryAccentHover.copy(alpha = 0.34f),
                    RoundedCornerShape(26.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = PrimaryAccentHover,
                modifier = Modifier.size(34.dp)
            )
        }

        Spacer(modifier = Modifier.height(26.dp))

        // ── Title + status ─────────────────────────────────────────────────
        Text(
            text = "Masukkan PIN",
            fontFamily = PlusJakartaSans,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = if (isError) "PIN Salah, silakan coba lagi" else "Kunci aplikasi aktif",
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = if (isError) ErrorRed else TextTertiary
        )

        Spacer(modifier = Modifier.height(26.dp))

        // ── Dot indicators ─────────────────────────────────────────────────
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (i in 0 until 4) {
                val isFilled = enteredPin.length > i
                val dotShape = CircleShape
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .then(
                            if (isFilled || isError) {
                                Modifier.shadow(
                                    elevation = 8.dp,
                                    shape = dotShape,
                                    ambientColor = if (isError) ErrorRed else PrimaryAccent,
                                    spotColor = if (isError) ErrorRed else PrimaryAccent
                                )
                            } else Modifier
                        )
                        .clip(dotShape)
                        .then(
                            when {
                                isError -> Modifier.background(ErrorRed)
                                isFilled -> Modifier.background(AuroraGradient)
                                else -> Modifier.background(Color.White.copy(alpha = 0.10f))
                            }
                        )
                        .then(
                            if (isFilled || isError) Modifier
                            else Modifier.border(1.dp, StrokeSubtle, dotShape)
                        )
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        // ── Keypad ─────────────────────────────────────────────────────────
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "BACK")
        )

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { key ->
                        when {
                            key.isEmpty() -> Spacer(modifier = Modifier.size(64.dp))
                            key == "BACK" -> Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        isError = false
                                        if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                    }
                                    .testTag("pin_key_$key"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Hapus",
                                    fontFamily = PlusJakartaSans,
                                    fontSize = 12.sp,
                                    color = TextTertiary
                                )
                            }
                            else -> GlassSurface(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clickable {
                                        isError = false
                                        if (enteredPin.length < 4) {
                                            val newPin = enteredPin + key
                                            enteredPin = newPin
                                            if (newPin.length == 4) {
                                                if (PinHasher.matches(newPin, correctPin)) {
                                                    onUnlocked()
                                                } else {
                                                    isError = true
                                                    enteredPin = ""
                                                }
                                            }
                                        }
                                    }
                                    .testTag("pin_key_$key"),
                                cornerRadius = 20.dp
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AuroraAmount(text = key, fontSize = 21)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
