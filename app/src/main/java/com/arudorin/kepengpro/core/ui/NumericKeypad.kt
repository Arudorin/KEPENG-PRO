package com.arudorin.kepengpro.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arudorin.kepengpro.ui.theme.AuroraAmount
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.StrokeSubtle
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary

@Composable
fun NumericKeypad(
    onDigitClick: (String) -> Unit,
    onBackspaceClick: () -> Unit,
    onQuickAdd: (Long) -> Unit,
    onClear: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val keyShape = RoundedCornerShape(12.dp)
    val keyFill = Color.White.copy(alpha = 0.045f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Quick add chips row — small glass pills above the grid.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            val quickAmounts = listOf(
                "+10rb" to 10_000L,
                "+50rb" to 50_000L,
                "+100rb" to 100_000L,
                "+500rb" to 500_000L
            )
            quickAmounts.forEach { (label, value) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(keyShape)
                        .background(keyFill)
                        .border(1.dp, StrokeSubtle, keyShape)
                        .clickable { onQuickAdd(value) }
                        .testTag("quick_add_$label"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = PlusJakartaSans
                    )
                }
            }
        }

        // Numeric keypad grid ala DANA (1-9, 000, 0, Backspace)
        val keys = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("000", "0", "BACK")
        )

        keys.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(keyShape)
                            .background(keyFill)
                            .border(1.dp, StrokeSubtle, keyShape)
                            .clickable {
                                when (key) {
                                    "BACK" -> onBackspaceClick()
                                    "000" -> onDigitClick("000")
                                    else -> onDigitClick(key)
                                }
                            }
                            .testTag("keypad_btn_$key"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (key == "BACK") {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Hapus",
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            AuroraAmount(
                                text = key,
                                fontSize = 19,
                                color = if (key == "000") TextSecondary else TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
