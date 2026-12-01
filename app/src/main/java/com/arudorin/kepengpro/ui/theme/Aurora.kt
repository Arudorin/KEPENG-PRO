package com.arudorin.kepengpro.ui.theme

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Aurora Glass — the shared visual layer for KEPENG PRO.
 *
 * Compose has no `backdrop-filter`. Real blur behind a card needs `Modifier.blur`,
 * which only renders on API 31+; this app supports API 26. So glass is faked the
 * way native apps do it: a translucent gradient fill, a 1dp specular top edge,
 * a hairline border, and an ambient glow beneath. On the dark navy background the
 * result reads as frosted glass and costs one draw pass.
 */

// ── Background ────────────────────────────────────────────────────────────────

/** Base vertical wash used under every screen. */
val ScreenBackgroundBrush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to BackgroundBaseStart,
        0.55f to BackgroundBaseMid,
        1.0f to BackgroundBaseEnd
    )
)

/**
 * Ambient mesh: indigo crown, magenta right, cyan left, teal floor.
 *
 * When [animated] is true the four glows drift slowly, like a lava lamp.
 *
 * This is the cheap way to animate it. The blobs are drawn into a layer and
 * only their *offset* changes per frame, inside `graphicsLayer` — Compose never
 * recomposes, and the GPU just translates an existing texture. Redrawing four
 * screen-sized radial gradients every frame would cost far more for a result
 * nobody could tell apart, since the gradients are low-frequency.
 *
 * The drift is deliberately slow (about 30s per cycle) and each blob uses a
 * different phase, so the motion never lines up into a visible pulse.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    content: @Composable () -> Unit
) {
    // One clock for all four blobs; they differ only by phase offset.
    val clock = if (animated) {
        rememberInfiniteTransition(label = "ambient").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambientPhase"
        )
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackgroundBrush)
    ) {
        // Each blob is its own layer so its translation costs nothing to redraw.
        AmbientBlob(color = AmbientIndigo, phase = clock, offsetPhase = 0f, baseX = 0.50f, baseY = -0.02f, radiusFactor = 0.85f)
        AmbientBlob(color = AmbientMagenta, phase = clock, offsetPhase = 1.7f, baseX = 1.00f, baseY = 0.12f, radiusFactor = 0.65f)
        AmbientBlob(color = AmbientCyan, phase = clock, offsetPhase = 3.4f, baseX = -0.05f, baseY = 0.52f, radiusFactor = 0.70f)
        AmbientBlob(color = AmbientTeal, phase = clock, offsetPhase = 5.0f, baseX = 0.50f, baseY = 1.02f, radiusFactor = 0.75f)

        content()
    }
}

/**
 * A single soft radial glow. Motion is applied through [graphicsLayer], so the
 * gradient is rasterised once and then only moved.
 */
@Composable
private fun AmbientBlob(
    color: Color,
    phase: State<Float>?,
    offsetPhase: Float,
    baseX: Float,
    baseY: Float,
    radiusFactor: Float
) {
    val drift by phase?.let { p ->
        androidx.compose.runtime.derivedStateOf {
            val t = p.value + offsetPhase
            Offset(
                x = sin(t * 0.7f) * DRIFT_X,
                y = cos(t * 0.5f) * DRIFT_Y
            )
        }
    } ?: remember { mutableStateOf(Offset.Zero) }

    // The layer is deliberately larger than the viewport. A blob drawn on a
    // fillMaxSize layer and then translated leaves a hard empty strip along the
    // edge it moved away from — that was the "moving box" edge on screen. The
    // overscan below is wider than the maximum drift, so no edge is ever visible.
    val overscan = 1f + 2f * maxOf(DRIFT_X, DRIFT_Y)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Scale the layer up, then offset it; the extra area is what
                    // keeps the gradient edge off screen while it drifts.
                    scaleX = overscan
                    scaleY = overscan
                    translationX = drift.x * size.width
                    translationY = drift.y * size.height
                }
                .drawBehind {
                    // A radial gradient fills the whole rect with its end colour,
                    // so it is drawn as a full-bleed rect rather than a circle.
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(color, color.copy(alpha = color.alpha * 0.55f), Color.Transparent),
                            center = Offset(size.width * baseX, size.height * baseY),
                            radius = size.width * radiusFactor
                        )
                    )
                }
        )
    }
}

/** Peak drift as a fraction of screen size. Must stay below the overscan. */
private const val DRIFT_X = 0.16f
private const val DRIFT_Y = 0.13f

// ── Glass surfaces ────────────────────────────────────────────────────────────

/**
 * Frosted glass card.
 *
 * @param glow paints an ambient accent halo behind the card (hero/elevated cards).
 * @param specular draws the 1px light catch along the top edge.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    borderColor: Color = StrokeSubtle,
    borderWidth: Dp = 1.dp,
    glow: Color? = null,
    fill: Brush = GlassFillResting,
    specular: Boolean = true,
    content: @Composable () -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)

    // Glow is painted inside the card, not cast beneath it. A translucent fill
    // lets a drop shadow show through as a hard dark rectangle — that is what
    // an elevation shadow looked like under the hero card on device.
    val base = modifier
        .then(
            if (glow != null) {
                Modifier.drawBehind {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glow.copy(alpha = 0.34f),
                                glow.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.12f, 0f),
                            radius = size.maxDimension * 1.15f
                        ),
                        cornerRadius = CornerRadius(cornerRadius.toPx())
                    )
                }
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(fill)
        .border(borderWidth, borderColor, shape)

    Box(modifier = base) {
        if (specular) {
            // Specular top edge: white fading out at both ends.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .drawBehind {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.Transparent,
                                    0.22f to Color.White.copy(alpha = 0.16f),
                                    0.50f to Color.White.copy(alpha = 0.26f),
                                    0.78f to Color.White.copy(alpha = 0.16f),
                                    1.00f to Color.Transparent
                                )
                            )
                        )
                    }
            )
        }
        content()
    }
}

/** Resting card fill — the everyday frosted panel. */
val GlassFillResting: Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0.0f to CardSurfaceStart,
        1.0f to CardSurfaceEnd
    )
)

/** Raised card fill — brighter overlay, reads as one layer above. */
val GlassFillRaised: Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0.0f to CardSurfaceRaisedStart,
        1.0f to CardSurfaceRaisedEnd
    )
)

/** Hero fill — indigo crown bleeding to cyan floor. */
val GlassFillHero: Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0.0f to Color(0xB84F46E5).copy(alpha = 0.30f),
        0.45f to Color(0x63232636),
        1.0f to Color(0x7A0E1626)
    )
)

/** Accent-tinted fill for selected/segmented states. */
fun accentFill(strength: Float = 1f): Brush = Brush.linearGradient(
    colors = listOf(
        PrimaryAccent.copy(alpha = 0.30f * strength),
        SecondaryAccent.copy(alpha = 0.14f * strength)
    )
)

// ── Gradient strokes / accents ────────────────────────────────────────────────

/**
 * Indigo → cyan sweep used on primary buttons, meters, and the logo.
 *
 * The cyan end stops at #0E7490 rather than the brighter #06B6D4: white button
 * labels only reach 2.4:1 against #06B6D4, and 5.4:1 against #0E7490. The
 * brighter cyan still appears in icons, chips and meters, where no white text
 * sits on top of it.
 */
val AuroraGradient = Brush.linearGradient(
    colors = listOf(PrimaryAccentMuted, PrimaryAccent, Color(0xFF0E7490))
)

/** Text-safe version of the same sweep for big numerals. */
val AuroraTextGradient = Brush.linearGradient(
    colorStops = arrayOf(
        0.0f to Color(0xFFFFFFFF),
        0.55f to Color(0xFFF1F5F9),
        1.0f to Color(0xFFC7D2FE)
    )
)

// ── Buttons ───────────────────────────────────────────────────────────────────

@Composable
fun AuroraButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(54.dp)
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (enabled) {
                    Modifier.shadow(12.dp, shape, ambientColor = PrimaryAccent, spotColor = PrimaryAccent)
                } else Modifier
            )
            .background(
                if (enabled) AuroraGradient
                else Brush.linearGradient(
                    listOf(PrimaryAccentMuted.copy(alpha = 0.35f), SecondaryAccent.copy(alpha = 0.20f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.55f),
                fontSize = 15.sp
            )
        }
    }
}

@Composable
fun AuroraGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, StrokeSubtle, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) TextPrimary else TextTertiary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// ── Chips / segmented ─────────────────────────────────────────────────────────

@Composable
fun GlassChip(
    label: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(9999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accentFill() else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.03f))))
            .border(1.dp, if (selected) StrokeAccentStrong else StrokeSubtle, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        leading?.invoke()
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1
        )
    }
}

/** Two-or-more option switch drawn as a glass track. */
@Composable
fun AuroraSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val track = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(track)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, StrokeSubtle, track)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .then(if (isSelected) Modifier.background(accentFill()) else Modifier)
                    .then(
                        if (isSelected) Modifier.border(1.dp, StrokeAccentStrong, RoundedCornerShape(11.dp))
                        else Modifier
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp),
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

// ── Meters ────────────────────────────────────────────────────────────────────

@Composable
fun AuroraMeter(
    progress: Float,
    modifier: Modifier = Modifier,
    isOver: Boolean = false,
    height: Dp = 8.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(9999.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.07f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(height)
                .clip(shape)
                .background(
                    if (isOver) Brush.horizontalGradient(listOf(WarningAmber, ErrorRed))
                    else Brush.horizontalGradient(listOf(PrimaryAccent, SecondaryAccent))
                )
        )
    }
}

// ── Text helpers ──────────────────────────────────────────────────────────────

/** Large tabular figure; the visual anchor of every summary card. */
@Composable
fun AuroraAmount(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 32,
    gradient: Boolean = false,
    color: Color = TextPrimary
) {
    val base = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSize.sp,
        letterSpacing = (-0.025).sp
    )
    Text(
        text = text,
        modifier = modifier,
        maxLines = 1,
        style = if (gradient) base.copy(brush = AuroraTextGradient) else base.copy(color = color)
    )
}

/** Small uppercase section label. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = TextTertiary) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.09.sp,
        color = color
    )
}

/** Eyebrow + title + trailing actions, the top of every screen. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    actions: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (eyebrow != null) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    fontSize = 11.5.sp
                )
            }
            Text(
                text = title,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                letterSpacing = (-0.01).sp,
                color = TextPrimary
            )
        }
        if (actions != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) { actions() }
        }
    }
}

/** Square glass tile behind an icon — used for category glyphs and nav. */
@Composable
fun GlassIconTile(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    cornerRadius: Dp = 13.dp,
    iconSize: Dp = 20.dp,
    contentDescription: String? = null
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.22f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** Circular glass icon button for headers. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = TextSecondary
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, StrokeSubtle, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(19.dp))
    }
}

/** Dot separator used in metadata rows. */
@Composable
fun MetaDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(3.dp)
            .background(TextTertiary.copy(alpha = 0.6f), CircleShape)
    )
}

/** Hairline divider that matches the glass borders. */
@Composable
fun GlassDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.06f))
    )
}

/** Small spacer that keeps list rhythm consistent. */
@Composable
fun VSpace(height: Dp) = Spacer(Modifier.height(height))
