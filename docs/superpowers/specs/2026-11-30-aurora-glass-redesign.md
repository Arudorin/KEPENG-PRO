# KEPENG PRO — Aurora Glass UI/UX Redesign

**Status:** Implemented
**Scope:** All nine screens, shared components, app shell, launcher icon
**Date:** 2026-11-30

## Intent

Replace the app's flat, near-black surfaces with the supplied glassmorphism
direction — deep midnight navy, frosted translucent cards, electric indigo and
vivid cyan accents, Plus Jakarta Sans — without changing a single behaviour.

## Why this shape

The colour, type, and shape tokens already matched the brief (`Color.kt`,
`Type.kt`, `Shape.kt` were built to it). What was missing was the *rendering*:
`GlassCard` and `TacticalCard` painted a flat opaque fill, nothing drew the
ambient background, and the bottom nav was an opaque Material `NavigationBar`.
So the work is a rendering layer plus a per-screen layout pass, not a palette
change.

## Constraints that shaped the build

**`backdrop-filter: blur(16px)` has no Compose equivalent at this app's
minSdk.** `Modifier.blur()` renders only on API 31+, and KEPENG PRO supports
API 26. Blurring per card per frame would also be expensive on the mid-range
devices this app targets.

The glass is therefore *composed*, not blurred:

| Web effect | Compose realisation |
|---|---|
| `backdrop-filter: blur(16px)` | Translucent gradient fill (`CardSurfaceStart` → `CardSurfaceEnd`) |
| `border-t border-white/15` | 1dp horizontal-gradient specular edge, brightest at centre |
| `1px solid rgba(255,255,255,.08)` | 1dp hairline border |
| Layered depth | Resting vs raised fills (`GlassFillResting`, `GlassFillRaised`), plus ambient shadow |
| Ambient mesh bleed | Four radial gradients drawn once on the root box |
| `box-shadow` glow | `Modifier.shadow(ambientColor = …, spotColor = …)` on hero cards only |

One draw pass per card, no per-frame blur, and it degrades identically on every
supported API level.

## Approaches considered

1. **Global glass layer only** — restyle the shared components and shell, leave
   screen layouts alone. Lowest risk, but the mockups' information hierarchy
   (hero balance, grouped rows, section labels) would not appear.
2. **Global layer + the two most-seen screens.** Most visual return per line
   changed, but leaves the app visually inconsistent.
3. **All nine screens, rebuilt on the shared layer.** Chosen.

## What was built

### Shared layer — `ui/theme/Aurora.kt`

`AmbientBackground`, `GlassSurface` (with specular edge and optional accent
glow), `AuroraButton`, `AuroraGhostButton`, `GlassChip`,
`AuroraSegmentedControl`, `AuroraMeter`, `AuroraAmount`, `SectionLabel`,
`ScreenHeader`, `GlassIconTile`, `GlassIconButton`, `GlassDivider`, `MetaDot`,
plus the `AuroraGradient` / `AuroraTextGradient` / `GlassFill*` brushes.

### App shell — `navigation/AppNavigation.kt`

Root paints `AmbientBackground`; the opaque `NavigationBar` is replaced by a
floating glass pill with a gradient marker above the active tab.

### Back-compatible components — `core/ui/TacticalComponents.kt`

`GlassCard`, `TacticalCard`, `TacticalButton`, `CategoryGlyph`, `EmptyStateView`
keep their exact signatures, so all nine screens inherit the new look
immediately. `HeroGlassCard` was added for the one accent-glow figure per
screen.

### Screens

| Screen | Layout work |
|---|---|
| Beranda | Hero balance card with income/expense/remaining-days footer, hutang/piutang pair, budget meter, recent-transaction rows |
| Transaksi | Header, summary card, glass search field, chip filters, per-day glass groups |
| Anggaran & Kewajiban | Segmented section control, total-budget hero, per-category meters, restyled obligation cards |
| Laporan | Period switcher bar, net-worth hero, donut + legend, cash-flow bars, stat pair |
| Pengaturan | Grouped glass setting rows, gradient avatar, restyled dialogs |
| Akun | Glass account rows, archived rows dimmed, restyled reconcile dialog |
| Kunci PIN | Centred glass lock tile, gradient dots, 3×4 glass keypad |
| Onboarding | Gradient headline, raised setup card, cyan privacy note, gradient CTA |
| Form Transaksi | Segmented type control, amount hero, grouped detail rows, glass keypad |

### Branding

Launcher icon redrawn in the new palette (indigo→cyan K, cyan spark, navy
base) as an adaptive vector plus regenerated legacy rasters. Window background
and bar colours moved to navy so cold start no longer flashes.

## Non-goals

- No behavioural, data-layer, navigation, or copy changes.
- No light theme — the brief is dark-only.
- No real backdrop blur (see constraints).
- No new dependencies.

## What the builder is free to settle

- Exact dp nudges where a mockup's spacing collides with real content length.
- Whether a decorative header icon becomes functional, as long as it adds no
  callback to a screen's signature.
