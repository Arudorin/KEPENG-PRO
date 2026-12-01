package com.arudorin.kepengpro.ui.theme

import androidx.compose.ui.graphics.Color

// KEPENG PRO v2 — Dark-only custom palette per spec.
// No light theme. All tokens are dark-surface optimized.

// Background gradient stops: #0B0E18 → #11131D
val BackgroundBaseStart = Color(0xFF0B0E18)
val BackgroundBaseMid = Color(0xFF0E1119)
val BackgroundBaseEnd = Color(0xFF11131D)

// Frosted glass card/surface: rgba(25,27,38,0.65) → rgba(35,38,54,0.45)
val CardSurfaceStart = Color(0xA6191B26) // 65% opacity
val CardSurfaceEnd = Color(0x73232636)   // 45% opacity

// Raised glass overlay — one layer above the resting card.
val CardSurfaceRaisedStart = Color(0x8C232636) // ~55%
val CardSurfaceRaisedEnd = Color(0x732D3146)   // ~45%

// Ambient mesh glows painted behind every screen.
val AmbientIndigo = Color(0x4A6366F1)   // 29%
val AmbientMagenta = Color(0x33D946EF)  // 20%
val AmbientCyan = Color(0x2E06B6D4)     // 18%
val AmbientTeal = Color(0x2614B8A6)     // 15%

// Stronger accent stroke for selected chips / segmented controls.
val StrokeAccentStrong = Color(0x736366F1) // 45%
val StrokeSubtle = Color(0x14FFFFFF)       // 8% white — same value as BorderSubtle

// Floating bottom navigation track.
val NavGlassTop = Color(0xD111131D)     // 82% — nearly opaque so text stays legible
val NavGlassBottom = Color(0xC70B0E18)  // 78%

// Primary Accent: #6366F1 (Electric Indigo)
val PrimaryAccent = Color(0xFF6366F1)
val PrimaryAccentHover = Color(0xFF818CF8)
val PrimaryAccentMuted = Color(0xFF4F46E5)
val PrimaryAccentContainer = Color(0xFF1E1B4B)
val OnPrimaryAccent = Color(0xFFFFFFFF)

// Secondary Accent: #06B6D4 / #38BDF8 (Vivid Cyan)
val SecondaryAccent = Color(0xFF06B6D4)
val SecondaryAccentLight = Color(0xFF38BDF8)
val SecondaryAccentContainer = Color(0xFF0E1626)
val OnSecondaryAccent = Color(0xFF0B0E18)

// Highlight / Glow: Neon Magenta & Soft Teal ambient mesh
val HighlightMagenta = Color(0xFFD946EF)
val HighlightTeal = Color(0xFF14B8A6)

// Text
val TextPrimary = Color(0xFFF8FAFC)      // Crisp White — 18.4:1 on the base background
val TextSecondary = Color(0xFF94A3B8)    // Muted Slate Lavender — 7.5:1
// Dimmed captions. Lifted from #64748B, which sat at 3.8:1 on the resting card
// and failed WCAG AA for the 10–11sp captions it is used for. 5.1:1 on card.
val TextMuted = Color(0xFF7A89A1)

// Borders: rgba(255,255,255,0.08) → rgba(99,102,241,0.2)
val BorderSubtle = Color(0x14FFFFFF)     // 8% white
val BorderAccent = Color(0x336366F1)     // 20% primary accent

// Semantic roles mapped to Material3 color scheme
val BackgroundRoot = BackgroundBaseStart
val SurfaceBase = CardSurfaceStart
val SurfaceElevated = CardSurfaceEnd
val SurfaceContainer = Color(0xFF161924)
val SurfaceContainerHigh = Color(0xFF1C1F2E)

val OutlineHairline = BorderSubtle
val OutlineBorder = BorderAccent
val OutlineFocused = PrimaryAccent

// For text on accent fills
val OnAccent = OnPrimaryAccent

// Status colors (kept for semantic use)
val SuccessGreen = Color(0xFF22C55E)
val WarningAmber = Color(0xFFF59E0B)
val ErrorRed = Color(0xFFEF4444)

// Back-compat aliases mapped to v2 dark palette
val NeonCrimson = PrimaryAccent
val DeepCarmine = PrimaryAccentMuted
val TacticalMint = HighlightTeal
val ElectricCyan = SecondaryAccentLight
val TextTertiary = TextMuted
val SurfaceHighlight = SurfaceContainerHigh
val SurfaceInput = SurfaceContainer
