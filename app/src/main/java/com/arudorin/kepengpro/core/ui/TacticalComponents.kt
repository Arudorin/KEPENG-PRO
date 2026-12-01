package com.arudorin.kepengpro.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arudorin.kepengpro.ui.theme.AuroraButton
import com.arudorin.kepengpro.ui.theme.AuroraGhostButton
import com.arudorin.kepengpro.ui.theme.GlassSurface
import com.arudorin.kepengpro.ui.theme.GlassFillRaised
import com.arudorin.kepengpro.ui.theme.GlassFillResting
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.OutlineHairline
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.StrokeAccentStrong
import com.arudorin.kepengpro.ui.theme.SurfaceElevated
import com.arudorin.kepengpro.ui.theme.TacticalMint
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary
import com.arudorin.kepengpro.ui.theme.TextTertiary

/**
 * Shared building blocks.
 *
 * These names predate the Aurora Glass redesign, so they are kept for
 * compatibility; their internals now render glass. New screens should prefer
 * the primitives in `ui.theme.Aurora.kt` directly.
 */

@Composable
fun OfflineStatusBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, OutlineHairline, RoundedCornerShape(9999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(TacticalMint, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "TERSIMPAN LOKAL",
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            fontFamily = PlusJakartaSans
        )
    }
}

/**
 * Frosted glass card with a 1dp specular top edge.
 *
 * @param cornerRadius 16dp is the resting radius, 20dp for elevated cards.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 16,
    borderColor: Color = OutlineHairline,
    backgroundColor: Color? = null,
    elevated: Boolean = false,
    content: @Composable () -> Unit
) {
    GlassSurface(
        modifier = modifier,
        cornerRadius = cornerRadius.dp,
        borderColor = borderColor,
        fill = when {
            backgroundColor != null -> Brush.linearGradient(listOf(backgroundColor, backgroundColor))
            elevated -> GlassFillRaised
            else -> GlassFillResting
        },
        content = content
    )
}

/**
 * Resting glass card. Kept as a distinct name because a lot of screens call it.
 */
@Composable
fun TacticalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = OutlineHairline,
    backgroundColor: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    GlassSurface(
        modifier = modifier,
        cornerRadius = 16.dp,
        borderColor = borderColor,
        fill = if (backgroundColor == Color.Transparent) GlassFillResting
        else Brush.linearGradient(listOf(backgroundColor, backgroundColor)),
        content = content
    )
}

/** Accent-glow card for the one hero figure on a screen. */
@Composable
fun HeroGlassCard(
    modifier: Modifier = Modifier,
    glow: Color = PrimaryAccent,
    content: @Composable () -> Unit
) {
    GlassSurface(
        modifier = modifier,
        cornerRadius = 20.dp,
        borderColor = StrokeAccentStrong,
        fill = GlassFillRaised,
        glow = glow,
        content = content
    )
}

@Composable
fun CategoryGlyph(
    iconName: String?,
    kind: String = "EXPENSE",
    colorHex: String? = null,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val icon = resolveCategoryIcon(iconName)
    val tint = when {
        colorHex != null -> try {
            Color(android.graphics.Color.parseColor(colorHex))
        } catch (e: Exception) {
            if (kind == "INCOME") TacticalMint else NeonCrimson
        }
        kind == "INCOME" -> TacticalMint
        else -> NeonCrimson
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.22f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

fun resolveCategoryIcon(iconName: String?): ImageVector {
    return when (iconName?.lowercase()) {
        "restaurant", "food", "makan" -> Icons.Default.Restaurant
        "directions_car", "transport", "transportasi" -> Icons.Default.DirectionsCar
        "receipt_long", "bills", "tagihan" -> Icons.Default.ReceiptLong
        "shopping_bag", "shopping", "belanja" -> Icons.Default.ShoppingBag
        "medical_services", "health", "kesehatan" -> Icons.Default.MedicalServices
        "school", "education", "pendidikan" -> Icons.Default.School
        "movie", "entertainment", "hiburan" -> Icons.Default.Movie
        "family_restroom", "family", "keluarga" -> Icons.Default.FamilyRestroom
        "volunteer_activism", "social", "donasi" -> Icons.Default.VolunteerActivism
        "credit_card", "debt", "cicilan" -> Icons.Default.CreditCard
        "account_balance_wallet", "admin", "pajak" -> Icons.Default.AccountBalanceWallet
        "payments", "gaji" -> Icons.Default.Payments
        "work", "freelance" -> Icons.Default.Work
        "trending_up", "investasi" -> Icons.Default.TrendingUp
        "storefront", "penjualan" -> Icons.Default.Storefront
        "wallet" -> Icons.Default.AccountBalanceWallet
        "account_balance", "bank" -> Icons.Default.AccountBalance
        "smartphone", "ewallet" -> Icons.Default.Smartphone
        else -> Icons.Default.Category
    }
}

/**
 * Full-width primary action. Now a gradient fill with an accent glow.
 */
@Composable
fun TacticalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    testTag: String = "tactical_button"
) {
    if (isPrimary) {
        AuroraButton(
            text = text,
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.testTag(testTag)
        )
    } else {
        AuroraGhostButton(
            text = text,
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.fillMaxWidth().testTag(testTag)
        )
    }
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Default.Category,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, OutlineHairline, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            fontFamily = PlusJakartaSans,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            fontFamily = PlusJakartaSans,
            textAlign = TextAlign.Center,
            fontSize = 12.sp
        )
    }
}
