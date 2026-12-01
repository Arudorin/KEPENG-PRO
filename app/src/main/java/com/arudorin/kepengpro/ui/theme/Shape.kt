package com.arudorin.kepengpro.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// KEPENG PRO v2 — Dark-only shapes.
// Rounded corners 16–20dp per spec.
val KepengShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),    // Chips, small badges
    small = RoundedCornerShape(12.dp),        // Buttons, FAB
    medium = RoundedCornerShape(16.dp),       // Cards, dialogs, sheets — base rounded
    large = RoundedCornerShape(20.dp),        // Featured cards, bottom sheets — elevated rounded
    extraLarge = RoundedCornerShape(28.dp)    // Full-screen modals, hero sections
)

// Semantic aliases for clarity
val CardCornerRadius = 16.dp
val ElevatedCardCornerRadius = 20.dp
val ButtonCornerRadius = 12.dp
val ChipCornerRadius = 8.dp
val DialogCornerRadius = 20.dp
val SheetCornerRadius = 20.dp
val FabCornerRadius = 16.dp
