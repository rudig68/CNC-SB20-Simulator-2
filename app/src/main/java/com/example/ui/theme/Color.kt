package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Industrial Engineering Dark Theme Palette (STAR SB20 Toolpath Studio)
val CncBackground = Color(0xFF101722)        // Deep Blueprint Slate (#101722)
val CncPanel = Color(0xFF172536)             // Machined Navy Steel (#172536)
val CncPanelElevated = Color(0xFF1F3147)     // Elevated Control Panel / DRO
val CncPanelSubtle = Color(0xFF131D2B)       // Subtle Card / Editor Gutter
val CncBorder = Color(0xFF2B425E)            // Crisp Technical 1dp Hairline
val CncBorderBright = Color(0xFF3E5E84)

// Primary & Status Accents
val CncBluePrimary = Color(0xFF38BDF8)       // Technical Cyan-Blue Accent
val CncBlueContainer = Color(0xFF0F3552)
val CncBlueG01 = Color(0xFF2196F3)           // G01 Linear Cutting Blue
val CncOrangeActive = Color(0xFFFF8A2B)      // Active Tool / Tip Orange
val CncOrangeContainer = Color(0xFF47270C)
val CncGreenNormal = Color(0xFF22C55E)       // Normal Status & G00 Rapid Green
val CncGreenContainer = Color(0xFF0E3820)
val CncRedAlarm = Color(0xFFFF4D4F)          // Alarm / Collision / Soft OT Red
val CncRedContainer = Color(0xFF4A1417)
val CncYellowArc = Color(0xFFFACC15)         // G02/G03 Circular Arc Yellow & Warnings
val CncYellowContainer = Color(0xFF423508)
val CncPurpleStar = Color(0xFFA78BFA)        // Star-Specific G/M Code Syntax Highlight

// Text & Material Colors
val CncTextPrimary = Color(0xFFF1F5F9)
val CncTextSecondary = Color(0xFF94A3B8)
val CncTextMuted = Color(0xFF64748B)
val CncMaterialGray = Color(0xFF7B8FA6)      // Bar Stock 2D Gray
val CncMaterialLight = Color(0xFF9EB1C7)     // Machined Metallic Edge
val CncMaterialHatch = Color(0xFF53667D)
val CncGridMajor = Color(0xFF263B54)
val CncGridMinor = Color(0xFF19283B)
val CncCenterline = Color(0xFF38BDF8)

// Tool Comparison Palette (distinct high-contrast lines on #101722)
val ToolComparePalette = listOf(
    Color(0xFF38BDF8), // T100 / Cyan
    Color(0xFFFF8A2B), // T200 / Orange
    Color(0xFF22C55E), // T300 / Green
    Color(0xFFFACC15), // T400 / Yellow
    Color(0xFFE879F9), // T500 / Magenta
    Color(0xFFFB7185), // T600 / Rose
    Color(0xFF2DD4BF), // T1100 / Teal
    Color(0xFFA78BFA), // T1200 / Violet
    Color(0xFFF97316), // T2100 / Deep Orange
    Color(0xFF60A5FA)  // T3100 / Sky Blue
)
