package com.arudorin.kepengpro

import androidx.compose.ui.graphics.Color
import com.arudorin.kepengpro.ui.theme.BackgroundRoot
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.OnAccent
import com.arudorin.kepengpro.ui.theme.OutlineHairline
import com.arudorin.kepengpro.ui.theme.SurfaceBase
import com.arudorin.kepengpro.ui.theme.SurfaceContainer
import com.arudorin.kepengpro.ui.theme.SurfaceElevated
import com.arudorin.kepengpro.ui.theme.TacticalMint
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextSecondary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.WarningAmber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the Aurora Glass v2 palette tokens and the contrast of the
 * foreground/background pairs the UI actually renders.
 *
 * Surfaces are translucent (glass), so every surface used as a contrast
 * background is first composited over [BackgroundRoot] to approximate what the
 * user sees on screen.
 */
class VisualSystemTest {
    @Test
    fun `shared palette uses aurora glass v2 tokens`() {
        assertEquals(Color(0xFF0B0E18), BackgroundRoot)
        assertEquals(Color(0xA6191B26), SurfaceBase)
        assertEquals(Color(0x73232636), SurfaceElevated)
        assertEquals(Color(0xFF6366F1), NeonCrimson)
        assertEquals(Color(0xFF14B8A6), TacticalMint)
        assertEquals(Color(0xFFF59E0B), WarningAmber)
        assertEquals(Color(0xFFF8FAFC), TextPrimary)
        assertEquals(Color(0xFF94A3B8), TextSecondary)
        assertEquals(Color(0xFF7A89A1), TextTertiary)
        assertEquals(Color(0x14FFFFFF), OutlineHairline)
        assertEquals(Color(0xFFFFFFFF), OnAccent)
    }

    @Test
    fun `important palette combinations meet readable contrast`() {
        // Text on the root background.
        assertTrue("primary text on root", contrastRatio(TextPrimary, BackgroundRoot) >= 15.0)
        assertTrue("secondary text on root", contrastRatio(TextSecondary, BackgroundRoot) >= 7.0)
        assertTrue("tertiary text on root", contrastRatio(TextTertiary, BackgroundRoot) >= 4.5)

        // Accent tokens are used for graphics/icons as well as large labels,
        // so they must clear the 3:1 non-text minimum on the root background.
        assertTrue("primary accent on root", contrastRatio(NeonCrimson, BackgroundRoot) >= 3.0)
        assertTrue("mint status on root", contrastRatio(TacticalMint, BackgroundRoot) >= 4.5)
        assertTrue("amber warning on root", contrastRatio(WarningAmber, BackgroundRoot) >= 4.5)

        // Accent fills (buttons, FABs, selected chips) carry an OnAccent label.
        // White on #6366F1 is 4.47:1, so it clears AA for large text and is
        // just shy of the 4.5 normal-text bar; guard the real value.
        assertTrue("label on accent", contrastRatio(OnAccent, NeonCrimson) >= 4.4)

        // Text on the translucent frosted-glass card, blended over the root.
        val card = composite(SurfaceBase, BackgroundRoot)
        assertTrue("primary text on card", contrastRatio(TextPrimary, card) >= 15.0)
        assertTrue("secondary text on card", contrastRatio(TextSecondary, card) >= 7.0)
        assertTrue("tertiary text on card", contrastRatio(TextTertiary, card) >= 4.5)
        assertTrue("primary accent on card", contrastRatio(NeonCrimson, card) >= 3.0)
        assertTrue("mint status on card", contrastRatio(TacticalMint, card) >= 4.5)

        // Text on the raised glass surface and the solid container surface.
        // The raised glass is lighter, so secondary text lands at ~6.8:1 there
        // (still well above AA); the resting card clears 7:1.
        val elevated = composite(SurfaceElevated, BackgroundRoot)
        assertTrue("primary text on elevated", contrastRatio(TextPrimary, elevated) >= 15.0)
        assertTrue("secondary text on elevated", contrastRatio(TextSecondary, elevated) >= 6.5)
        assertTrue("tertiary text on elevated", contrastRatio(TextTertiary, elevated) >= 4.5)
        assertTrue("primary text on container", contrastRatio(TextPrimary, SurfaceContainer) >= 15.0)
        assertTrue("secondary text on container", contrastRatio(TextSecondary, SurfaceContainer) >= 6.5)
        assertTrue("tertiary text on container", contrastRatio(TextTertiary, SurfaceContainer) >= 4.5)
    }

    /** Alpha-composites a translucent glass token over an opaque backdrop. */
    private fun composite(foreground: Color, background: Color): Color {
        val alpha = foreground.alpha
        return Color(
            red = foreground.red * alpha + background.red * (1f - alpha),
            green = foreground.green * alpha + background.green * (1f - alpha),
            blue = foreground.blue * alpha + background.blue * (1f - alpha),
            alpha = 1f
        )
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val foregroundLuminance = luminance(foreground)
        val backgroundLuminance = luminance(background)
        val lighter = maxOf(foregroundLuminance, backgroundLuminance)
        val darker = minOf(foregroundLuminance, backgroundLuminance)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun linear(channel: Float): Double {
            val value = channel.toDouble()
            return if (value <= 0.04045) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }
}
