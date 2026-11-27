package com.example.domain.model

/**
 * Authoritative offline reference database verified directly from the
 * STAR SB-12R / 16R / 20R type G Operation Manual (No.201L0E/1-1, FANUC Series 0i-TD).
 *
 * Zero-fabrication rule: Only codes confirmed in the manual are marked ISO_STANDARD or STAR_UNIQUE.
 * Anything outside these verified sets is flagged UNKNOWN / NEED VERIFICATION.
 */
object Sb20rManualCatalog {

    val verifiedIsoGCodes: Map<Int, String> = mapOf(
        0 to "Rapid positioning (Group 01)",
        1 to "Linear interpolation (Group 01)",
        2 to "Circular interpolation CW (Group 01)",
        3 to "Circular interpolation CCW (Group 01)",
        4 to "Dwell U/X/P (Group 00)",
        10 to "Programmable offset input (Group 00)",
        17 to "X-Y plane selection (Group 16)",
        18 to "Z-X plane selection (Group 16, default)",
        19 to "Y-Z plane selection (Group 16)",
        20 to "Inch input mode",
        21 to "Metric mm input mode",
        25 to "Spindle speed fluctuation detect OFF",
        26 to "Spindle speed fluctuation detect ON",
        28 to "Reference point return",
        30 to "2nd reference point return",
        32 to "Thread cutting",
        34 to "Variable lead thread cutting",
        40 to "Tool nose radius compensation cancel",
        41 to "Tool nose radius compensation left",
        42 to "Tool nose radius compensation right",
        50 to "Coordinate system setting / Max spindle clamp",
        65 to "Custom macro simple call",
        66 to "Custom macro modal call",
        67 to "Custom macro modal call cancel",
        70 to "Finishing cycle (Z-X plane)",
        71 to "Stock removal in turning (Z-X plane)",
        72 to "Stock removal in facing (Z-X plane)",
        73 to "Pattern repeating cycle (Z-X plane)",
        74 to "End face peck drilling cycle (Z-X plane)",
        75 to "OD/ID grooving cycle (Z-X plane)",
        76 to "Multiple threading cycle (Z-X plane)",
        80 to "Canned drilling cycle cancel",
        83 to "Front drilling cycle",
        84 to "Front tapping cycle",
        85 to "Front boring cycle",
        87 to "Side drilling cycle (PATH1)",
        89 to "Side boring cycle (PATH1)",
        90 to "Outer/Internal diameter turning cycle (FANUC Type A - NOT Absolute Mode!)",
        92 to "Thread cutting canned cycle",
        94 to "End face turning cycle",
        96 to "Constant surface speed ON",
        97 to "Constant surface speed OFF (default)",
        98 to "Feed per minute (mm/min)",
        99 to "Feed per revolution (mm/rev, default)",
        107 to "Cylindrical interpolation",
        112 to "Polar coordinate interpolation ON",
        113 to "Polar coordinate interpolation OFF",
        250 to "Polygon turning cancel",
        251 to "Polygon turning ON (PATH1)"
    )

    val verifiedStarGCodes: Map<Int, String> = mapOf(
        125 to "Z1 work coordinate system setting (Star PATH1)",
        130 to "Z2 work coordinate system cancel (Star PATH2)",
        131 to "Z2 pick-up work coordinate setting (Star PATH2)",
        132 to "Z2 back-machining work coordinate setting (Star PATH2)",
        133 to "Store Z2 workpiece projection length (Star PATH2)",
        170 to "Tool selection path cancel (Star PATH1)",
        171 to "Direct tool selection path (Star PATH1)",
        172 to "Indirect tool selection path with X retract (Star PATH1)",
        265 to "Geometry offset programmable input (Star)",
        266 to "Machining data setting A/W/S/B/Z/X/F -> #522..#531 (Star)",
        267 to "Tool life management data setting (Star)",
        300 to "Automatic cut-off / parting cycle (Star PATH1)",
        784 to "X-axis cross rigid tapping (Star PATH1)",
        884 to "Y-axis cross rigid tapping (Star PATH1)",
        900 to "Block skip on PATH2 single operation J** (Star)",
        984 to "Front/back off-center rigid tapping (Star)"
    )

    /**
     * Explicit manual clarifications for common ISO mill/lathe codes NOT supported on SB-20R Type A.
     */
    val unverifiedOrUnsupportedNotes: Map<Int, String> = mapOf(
        54 to "G54 tidak digunakan di SB-20R type G (Manual Bab 8-10). Gunakan G50, G125 (Z1), atau G130-G133 (Z2).",
        55 to "G55 tidak tercantum pada tabel G-code SB-20R type G (NEED VERIFICATION).",
        91 to "G91 tidak didukung pada FANUC 0i-TD Tipe A SB-20R! Gunakan alamat inkremental U, V, W, H secara langsung."
    )

    val verifiedMCodes: Map<Int, String> = mapOf(
        0 to "Program stop",
        1 to "Optional stop",
        3 to "Spindle forward rotation CW",
        4 to "Spindle reverse rotation CCW",
        5 to "Spindle stop",
        6 to "Spindle clamp (brake ON)",
        7 to "Spindle unclamp (brake OFF)",
        8 to "C-axis contouring mode ON",
        9 to "C-axis contouring mode OFF",
        10 to "Collet chuck clamp",
        11 to "Collet chuck unclamp",
        14 to "Sub-spindle air blow ON (PATH2)",
        15 to "Sub-spindle air blow OFF (PATH2)",
        20 to "One-cycle stop / Parts counter",
        21 to "Error detect ON",
        22 to "Error detect OFF",
        23 to "Thread chamfering ON",
        24 to "Thread chamfering OFF",
        25 to "Coolant 1 ON",
        26 to "Coolant 1 OFF",
        27 to "Broken cut-off tool detect (PATH1) / Pick-up detect (PATH2)",
        29 to "Rigid tapping mode (PATH1)",
        36 to "Cross power tool forward (PATH1)",
        37 to "Cross power tool reverse (PATH1)",
        38 to "Cross power tool stop (PATH1)",
        40 to "Z1-Z2 synchronous control ON (Wait)",
        41 to "Z1-Z2 synchronous control OFF (Wait)",
        54 to "C1-C2 synchronous control ON (Wait)",
        55 to "C1-C2 synchronous control OFF (Wait)",
        56 to "Back power tool forward (PATH2)",
        57 to "Back power tool reverse (PATH2)",
        58 to "Back power tool stop (PATH2)",
        62 to "Bar feeder torque OFF",
        63 to "Bar feeder torque ON",
        64 to "Chip conveyor ON",
        65 to "Chip conveyor OFF",
        68 to "Z-axis torque limiter ON",
        69 to "Z-axis torque limiter OFF",
        75 to "PATH2 block skip valid",
        76 to "PATH2 block skip invalid",
        77 to "Single block invalid",
        78 to "Single block valid",
        80 to "No barstock detection ON",
        81 to "No barstock detection OFF",
        82 to "Spindle synchronous rotation ON (Wait)",
        83 to "Spindle synchronous rotation OFF (Wait)",
        84 to "Parts conveyor ON",
        85 to "Parts conveyor OFF",
        88 to "Override 100% clamp ON",
        89 to "Override 100% clamp OFF",
        98 to "Subprogram call",
        99 to "End of program / Return from subprogram",
        100 to "High-accuracy control mode 1 ON",
        101 to "High-accuracy control mode 1 OFF",
        110 to "Sub-spindle collet clamp from PATH1",
        111 to "Sub-spindle collet unclamp from PATH1",
        117 to "Parts separator A advance",
        118 to "Parts separator A retract",
        120 to "Parts ejector advance",
        121 to "Parts ejector retract",
        127 to "Power tool reference return",
        142 to "X/Y changeover control ON (Wait)",
        143 to "X/Y changeover control OFF (Wait)",
        190 to "Stopper check",
        192 to "1-block geometry offset cancel"
    )

    fun classifyGCode(code: Int): CodeOrigin = when {
        verifiedIsoGCodes.containsKey(code) -> CodeOrigin.ISO_STANDARD
        verifiedStarGCodes.containsKey(code) -> CodeOrigin.STAR_UNIQUE
        else -> CodeOrigin.UNKNOWN_NEED_VERIFICATION
    }

    fun describeGCode(code: Int): String =
        verifiedIsoGCodes[code]
            ?: verifiedStarGCodes[code]
            ?: unverifiedOrUnsupportedNotes[code]
            ?: "UNKNOWN / NEED VERIFICATION (tidak ditemukan di manual SB-20R type G)"

    fun classifyMCode(code: Int): CodeOrigin = when {
        code in 200..899 -> CodeOrigin.STAR_UNIQUE // PATH1/PATH2 Wait codes (Manual Sec 8-11)
        code in 152..159 -> CodeOrigin.STAR_UNIQUE // Spare M codes
        code in 1000..1020 -> CodeOrigin.STAR_UNIQUE // High-pressure coolant 2
        verifiedMCodes.containsKey(code) -> {
            if (code in setOf(0, 1, 3, 4, 5, 98, 99)) CodeOrigin.ISO_STANDARD else CodeOrigin.STAR_UNIQUE
        }
        else -> CodeOrigin.UNKNOWN_NEED_VERIFICATION
    }

    fun describeMCode(code: Int): String = when {
        code in 200..899 -> "PATH1/PATH2 Wait sync code M$code (Star Dual-Path)"
        code in 152..159 -> "Spare M-code M$code (Star)"
        code in 1000..1020 -> "High-pressure coolant 2 control M$code (Star)"
        else -> verifiedMCodes[code] ?: "UNKNOWN / NEED VERIFICATION (tidak ditemukan di manual SB-20R type G)"
    }

    /**
     * Verified Second Soft OT Z2 maximum limit per active tool (Manual Sec. 8-5-2).
     */
    fun secondSoftOtZ2Max(activeToolNumber: Int, gangStations: Int): Double = when (activeToolNumber) {
        100 -> 210.5
        in 200..700 -> if (gangStations == 7) 200.0 else 195.0
        in 1100..1400 -> 50.0
        in 2100..2400 -> 49.0
        2900 -> 40.0
        in 3100..3523 -> 50.0
        else -> 210.5
    }

    fun isValidToolNumber(toolNumber: Int, gangStations: Int): Boolean {
        val maxGang = if (gangStations == 7) 700 else 600
        return toolNumber in 100..maxGang && toolNumber % 100 == 0 ||
            toolNumber == 900 ||
            toolNumber in setOf(1100, 1200, 1300, 1400) ||
            toolNumber in setOf(2000, 2100, 2200, 2300, 2400, 2900) ||
            toolNumber in setOf(2121, 2122, 2123) ||
            toolNumber in setOf(3100, 3200, 3300, 3400, 3500) ||
            toolNumber in setOf(3421, 3422, 3423, 3521, 3522, 3523)
    }

    fun defaultPresets(): List<MachineConfig> = listOf(
        MachineConfig(
            id = "sb20r_gb_6sta",
            name = "SB-20R Guide Bush + 6-Sta 12mm [0M103]",
            isGuideBush = true,
            gangStations = 6,
            gangPitchMm = 25.0,
            gangHolderCode = "0M103",
            crossUnitCode = "0M151",
            crossSpindleCount = 5,
            barStockDiameterMm = 12.0,
            barStockLengthMm = 60.0,
            strokes = StrokeLimits(z1Min = -1.0, z1Max = 206.0),
            isActive = true
        ),
        MachineConfig(
            id = "sb20r_gb_7sta",
            name = "SB-20R Guide Bush + 7-Sta 10mm [0M104]",
            isGuideBush = true,
            gangStations = 7,
            gangPitchMm = 21.0,
            gangHolderCode = "0M104",
            crossUnitCode = "0M151",
            crossSpindleCount = 5,
            barStockDiameterMm = 12.0,
            barStockLengthMm = 60.0,
            strokes = StrokeLimits(z1Min = -1.0, z1Max = 206.0),
            isActive = false
        ),
        MachineConfig(
            id = "sb20r_ngb_6sta",
            name = "SB-20R Non-Guide Bush (50mm) + 6-Sta 12mm",
            isGuideBush = false,
            gangStations = 6,
            gangPitchMm = 25.0,
            gangHolderCode = "0M103",
            crossUnitCode = "0M151",
            crossSpindleCount = 5,
            barStockDiameterMm = 12.0,
            barStockLengthMm = 45.0,
            strokes = StrokeLimits(z1Min = -0.5, z1Max = 50.5),
            isActive = false
        )
    )

    fun defaultTools(gangStations: Int = 6): List<ToolDefinition> {
        val list = mutableListOf(
            // Gang Tool Post (PATH1)
            ToolDefinition(
                toolNumber = 100, wearOffsetNumber = 1, name = "Cut-Off Blade 2.0mm",
                path = MachinePath.PATH1, category = ToolCategory.GANG_TOOL_POST,
                type = ToolType.CUT_OFF, holderPosition = "Gang Sta 1 (Exclusive Cut-off)",
                geometrySummary = "Parting Insert W=2.0mm", cutWidthMm = 2.0,
                noseRadiusMm = 0.1, imaginaryNoseOrientation = 3, colorIndex = 0
            ),
            ToolDefinition(
                toolNumber = 200, wearOffsetNumber = 2, name = "OD Rough Turning",
                path = MachinePath.PATH1, category = ToolCategory.GANG_TOOL_POST,
                type = ToolType.OD_TURNING, holderPosition = "Gang Sta 2",
                geometrySummary = "DCMT 55° R0.4 Front Turn", cutWidthMm = 1.2,
                noseRadiusMm = 0.4, imaginaryNoseOrientation = 3, colorIndex = 1
            ),
            ToolDefinition(
                toolNumber = 300, wearOffsetNumber = 3, name = "OD Finish Turning",
                path = MachinePath.PATH1, category = ToolCategory.GANG_TOOL_POST,
                type = ToolType.OD_TURNING, holderPosition = "Gang Sta 3",
                geometrySummary = "VBMT 35° R0.2 Finish", cutWidthMm = 0.8,
                noseRadiusMm = 0.2, imaginaryNoseOrientation = 3, colorIndex = 2
            ),
            ToolDefinition(
                toolNumber = 400, wearOffsetNumber = 4, name = "OD Grooving 1.5mm",
                path = MachinePath.PATH1, category = ToolCategory.GANG_TOOL_POST,
                type = ToolType.GROOVING, holderPosition = "Gang Sta 4",
                geometrySummary = "Groove Insert W=1.5mm", cutWidthMm = 1.5,
                noseRadiusMm = 0.1, imaginaryNoseOrientation = 3, colorIndex = 3
            ),
            ToolDefinition(
                toolNumber = 500, wearOffsetNumber = 5, name = "OD Threading 60°",
                path = MachinePath.PATH1, category = ToolCategory.GANG_TOOL_POST,
                type = ToolType.THREADING, holderPosition = "Gang Sta 5",
                geometrySummary = "ISO 60° Metric Thread", cutWidthMm = 1.0,
                noseRadiusMm = 0.1, imaginaryNoseOrientation = 3, colorIndex = 4
            ),
            ToolDefinition(
                toolNumber = 600, wearOffsetNumber = 6, name = "Back Turning / Chamfer",
                path = MachinePath.PATH1, category = ToolCategory.GANG_TOOL_POST,
                type = ToolType.OD_TURNING, holderPosition = "Gang Sta 6",
                geometrySummary = "Back-Turn Insert R0.2", cutWidthMm = 1.0,
                noseRadiusMm = 0.2, imaginaryNoseOrientation = 4, colorIndex = 5
            )
        )
        if (gangStations >= 7) {
            list.add(
                ToolDefinition(
                    toolNumber = 700, wearOffsetNumber = 7, name = "Gang Sta 7 Turning 10mm",
                    path = MachinePath.PATH1, category = ToolCategory.GANG_TOOL_POST,
                    type = ToolType.OD_TURNING, holderPosition = "Gang Sta 7 [0M104]",
                    geometrySummary = "10mm Shank R0.2", cutWidthMm = 1.0,
                    noseRadiusMm = 0.2, imaginaryNoseOrientation = 3, colorIndex = 6
                )
            )
        }
        // Optional Stopper + 4-Spindle Front Sleeve (PATH1)
        list.addAll(
            listOf(
                ToolDefinition(
                    toolNumber = 900, wearOffsetNumber = 9, name = "Work Stopper [0M497]",
                    path = MachinePath.PATH1, category = ToolCategory.GANG_TOOL_POST,
                    type = ToolType.STOPPER, holderPosition = "Stopper Station (NGB)",
                    geometrySummary = "Stopper Pad Ø12", cutWidthMm = 0.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 0, colorIndex = 7
                ),
                ToolDefinition(
                    toolNumber = 1100, wearOffsetNumber = 11, name = "Center Drill Ø3.0",
                    path = MachinePath.PATH1, category = ToolCategory.FRONT_SLEEVE,
                    type = ToolType.DRILL, holderPosition = "Sleeve Sta 1 [0M111]",
                    geometrySummary = "NC Spot Drill Ø3.0 90°", cutWidthMm = 3.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 7, colorIndex = 6
                ),
                ToolDefinition(
                    toolNumber = 1200, wearOffsetNumber = 12, name = "Front Twist Drill Ø4.2",
                    path = MachinePath.PATH1, category = ToolCategory.FRONT_SLEEVE,
                    type = ToolType.DRILL, holderPosition = "Sleeve Sta 2 [0M111]",
                    geometrySummary = "Carbide Drill Ø4.2", cutWidthMm = 4.2,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 7, colorIndex = 7
                ),
                ToolDefinition(
                    toolNumber = 1300, wearOffsetNumber = 13, name = "Front Tap M5x0.8",
                    path = MachinePath.PATH1, category = ToolCategory.FRONT_SLEEVE,
                    type = ToolType.TAP, holderPosition = "Sleeve Sta 3 [0M111]",
                    geometrySummary = "Rigid Tap M5x0.8", cutWidthMm = 5.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 7, colorIndex = 8
                ),
                ToolDefinition(
                    toolNumber = 1400, wearOffsetNumber = 14, name = "Internal Boring Bar Ø5",
                    path = MachinePath.PATH1, category = ToolCategory.FRONT_SLEEVE,
                    type = ToolType.BORING, holderPosition = "Sleeve Sta 4 [0M111]",
                    geometrySummary = "Mini Bore Ø5.0 R0.2", cutWidthMm = 1.0,
                    noseRadiusMm = 0.2, imaginaryNoseOrientation = 2, colorIndex = 9
                ),
                // Cross Drilling Unit (PATH1)
                ToolDefinition(
                    toolNumber = 3100, wearOffsetNumber = 31, name = "Cross Drill Ø3.0 (ER11)",
                    path = MachinePath.PATH1, category = ToolCategory.CROSS_DRILL,
                    type = ToolType.CROSS_DRILL, holderPosition = "Cross Sta 1 [0M151]",
                    geometrySummary = "Cross Drill Ø3.0 Max 8000rpm", cutWidthMm = 3.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 0, colorIndex = 9
                ),
                ToolDefinition(
                    toolNumber = 3200, wearOffsetNumber = 32, name = "Cross End Mill Ø4.0 (ER11)",
                    path = MachinePath.PATH1, category = ToolCategory.CROSS_DRILL,
                    type = ToolType.CROSS_MILL, holderPosition = "Cross Sta 2 [0M151]",
                    geometrySummary = "Flat Endmill Ø4.0 (Y/C)", cutWidthMm = 4.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 0, colorIndex = 8
                ),
                ToolDefinition(
                    toolNumber = 3300, wearOffsetNumber = 33, name = "Cross Slotting / Mill (ER16)",
                    path = MachinePath.PATH1, category = ToolCategory.CROSS_DRILL,
                    type = ToolType.CROSS_MILL, holderPosition = "Cross Sta 3 [0M151]",
                    geometrySummary = "Cartridge ER16 Max 6000rpm", cutWidthMm = 4.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 0, colorIndex = 5
                ),
                // Back Attachment (PATH2)
                ToolDefinition(
                    toolNumber = 2000, wearOffsetNumber = 20, name = "Sub-Spindle Pick-Up",
                    path = MachinePath.PATH2, category = ToolCategory.BACK_ATTACHMENT,
                    type = ToolType.SUB_SPINDLE, holderPosition = "Main Center Align",
                    geometrySummary = "Sub-Spindle Collet Ø12", cutWidthMm = 0.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 0, colorIndex = 0
                ),
                ToolDefinition(
                    toolNumber = 2100, wearOffsetNumber = 21, name = "Back Center Drill Ø3.0",
                    path = MachinePath.PATH2, category = ToolCategory.BACK_ATTACHMENT,
                    type = ToolType.DRILL, holderPosition = "Back Sta 1",
                    geometrySummary = "Spot Drill Ø3.0", cutWidthMm = 3.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 7, colorIndex = 1
                ),
                ToolDefinition(
                    toolNumber = 2200, wearOffsetNumber = 22, name = "Back Drill Ø4.5",
                    path = MachinePath.PATH2, category = ToolCategory.BACK_ATTACHMENT,
                    type = ToolType.DRILL, holderPosition = "Back Sta 2",
                    geometrySummary = "Carbide Drill Ø4.5", cutWidthMm = 4.5,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 7, colorIndex = 2
                ),
                ToolDefinition(
                    toolNumber = 2300, wearOffsetNumber = 23, name = "Back Boring / Chamfer",
                    path = MachinePath.PATH2, category = ToolCategory.BACK_ATTACHMENT,
                    type = ToolType.BORING, holderPosition = "Back Sta 3",
                    geometrySummary = "Back Chamfer / Bore R0.2", cutWidthMm = 1.0,
                    noseRadiusMm = 0.2, imaginaryNoseOrientation = 2, colorIndex = 3
                ),
                ToolDefinition(
                    toolNumber = 2400, wearOffsetNumber = 24, name = "Back Tap M5",
                    path = MachinePath.PATH2, category = ToolCategory.BACK_ATTACHMENT,
                    type = ToolType.TAP, holderPosition = "Back Sta 4",
                    geometrySummary = "Back Tap M5x0.8", cutWidthMm = 5.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 7, colorIndex = 4
                ),
                ToolDefinition(
                    toolNumber = 2900, wearOffsetNumber = 29, name = "Parts Ejection Position",
                    path = MachinePath.PATH2, category = ToolCategory.BACK_ATTACHMENT,
                    type = ToolType.SUB_SPINDLE, holderPosition = "Eject Chute",
                    geometrySummary = "Spring/Air Ejector", cutWidthMm = 0.0,
                    noseRadiusMm = 0.0, imaginaryNoseOrientation = 0, colorIndex = 5
                )
            )
        )
        return list
    }

    /**
     * Built-in offline sample programs including the verified Manual Sec. 8-15 Test Piece (O1234)
     * plus clean educational samples for OD Turning, Grooving/Parting, and Drilling/Threading.
     */
    fun builtInSamplePrograms(): List<GCodeProgramSummary> {
        val now = System.currentTimeMillis()
        return listOf(
            GCodeProgramSummary(
                id = 0,
                title = "O1234 - Manual Sec 8-15 Test Piece (SUS303 Ø12)",
                description = "Program contoh resmi manual STAR SB-20R type G (PATH1 Main + PATH2 Sub-Spindle, G266, G125, G300, G41/G40, G92, M82, Wait M200-M610).",
                barDiameterMm = 12.0,
                barLengthMm = 45.0,
                updatedAtEpochMs = now,
                isBuiltInSample = true,
                path1Code = """
                    O1234 (STAR SB-20R TEST PIECE - PATH1)
                    M200 (SYNC START PATH1/PATH2)
                    G266 A12.0 W38.0 S2500 B2.0 Z-1.0 X-0.8 F0.04 (MACHINING DATA)
                    G125 Z-1.0 (Z1 WORK COORDINATE)
                    G18 G99 G97 G40 M25
                    (--- T200 OD ROUGH TURNING ---)
                    G171 T200 T02
                    M3 S3200
                    G00 X13.0 Z-1.0
                    G01 X10.2 Z0.0 F0.08
                    G01 Z14.0 F0.09
                    G01 X11.8 Z16.0 F0.08
                    G01 Z28.0 F0.09
                    G00 X14.0
                    G00 Z-1.0
                    (--- T300 OD FINISH + ARC PROFILE ---)
                    G171 T300 T03
                    M3 S4200
                    G00 X14.0 Z-0.5
                    G00 X8.0 Z-0.5
                    G42 G01 X8.0 Z0.0 F0.05
                    G01 X9.0 Z0.5 F0.05
                    G01 Z10.0 F0.06
                    G02 X10.0 Z11.5 R1.5 F0.05
                    G01 Z22.0 F0.06
                    G03 X11.6 Z24.0 R2.0 F0.05
                    G01 Z30.0 F0.06
                    G40 G00 X15.0
                    (--- T400 OD GROOVING ---)
                    G171 T400 T04
                    M3 S2000
                    G00 X13.0 Z13.5
                    G01 X7.2 F0.03
                    G04 U0.2
                    G01 X13.0 F0.15
                    (--- T500 THREADING M9x1.0 ---)
                    G171 T500 T05
                    M3 S1500
                    G00 X13.0 Z-1.0
                    G00 X11.0 Z-1.0
                    G92 X8.6 Z9.0 F1.0
                    X8.3
                    X8.0
                    X7.85
                    G00 X15.0
                    (--- T1100 CENTER DRILL & T1200 DRILL ---)
                    G170 T1100 T11
                    M3 S3000
                    G00 X0.0 Z-1.0
                    G01 Z3.0 F0.05
                    G00 Z-1.0
                    T1200 T12
                    G00 X0.0 Z-1.0
                    G83 Z12.0 Q3.0 R-0.5 F0.06
                    G80
                    G00 Z-1.0
                    (--- T3100 CROSS DRILL C-AXIS ---)
                    M5
                    M8 (C1-AXIS ON)
                    G00 C0.0
                    T3100 T31
                    M36 S3500
                    G00 X14.0 Z-1.0
                    G00 Z19.0
                    G01 X6.0 F0.04
                    G00 X15.0
                    M38
                    M9 (C1-AXIS OFF)
                    (--- SUB-SPINDLE PICKUP & CUT-OFF ---)
                    M500 (WAIT SUB-SPINDLE)
                    M82 (SPINDLE SYNC ON)
                    T100 T01
                    M3 S2500
                    G00 X13.5 Z36.0
                    G300 (AUTO CUT-OFF)
                    M83 (SPINDLE SYNC OFF)
                    M600 (PARTING COMPLETE)
                    M27 (BROKEN CUT-OFF DETECT)
                    M26
                    M99
                """.trimIndent(),
                path2Code = """
                    O1234 (STAR SB-20R TEST PIECE - PATH2)
                    M200 (SYNC START PATH1/PATH2)
                    G18 G99 G97 G40
                    G130 (Z2 WORK COORD CANCEL)
                    (--- PICK-UP FROM MAIN SPINDLE ---)
                    T2000 T20
                    M11 (SUB COLLET UNCLAMP)
                    M14 (AIR BLOW ON)
                    G00 X0.0 Z5.0
                    M15 (AIR BLOW OFF)
                    M500 (WAIT MAIN SPINDLE)
                    M82 (SPINDLE SYNC ON)
                    G131 Z20.0 (Z2 PICK-UP COORD)
                    G01 Z18.0 F1.0
                    M10 (SUB COLLET CLAMP)
                    M83 (SPINDLE SYNC OFF)
                    M600 (WAIT CUT-OFF DONE)
                    G00 Z0.0
                    (--- T2100 BACK CENTER DRILL ---)
                    G132 Z15.0 (BACK MACHINING COORD)
                    T2100 T21
                    M3 S3000
                    G00 X0.0 Z-1.0
                    G01 Z3.0 F0.05
                    G00 Z-1.0
                    (--- T2200 BACK DRILL Ø4.5 ---)
                    T2200 T22
                    G00 X0.0 Z-1.0
                    G01 Z9.5 F0.06
                    G00 Z-1.0
                    (--- T2900 PARTS EJECTION ---)
                    M5
                    T2900
                    M11 (SUB COLLET UNCLAMP)
                    M120 (EJECTOR ADVANCE)
                    G04 U0.3
                    M121 (EJECTOR RETRACT)
                    G130
                    M99
                """.trimIndent()
            ),
            GCodeProgramSummary(
                id = 0,
                title = "O2001 - Basic OD Turning & Arcs (G00/G01/G02/G03)",
                description = "Latihan dasar pembubutan luar bertingkat dengan chamfers, radius cembung G02, radius cekung G03, serta pemakaian koordinat absolut X/Z dan inkremental U/W.",
                barDiameterMm = 16.0,
                barLengthMm = 40.0,
                updatedAtEpochMs = now - 60_000,
                isBuiltInSample = true,
                path1Code = """
                    O2001 (BASIC OD STEP TURNING + ARCS)
                    G18 G99 G97 G40 M25
                    G125 Z-1.0
                    T200 T02 (OD ROUGH)
                    M3 S3000
                    G00 X17.0 Z-1.0
                    G90 X14.0 Z26.0 F0.10
                    X12.0
                    X10.5
                    G00 X17.0 Z-1.0
                    T300 T03 (OD FINISH PROFILE)
                    M3 S4500
                    G00 X8.0 Z0.0
                    G01 X10.0 W1.0 F0.06 (CHAMFER 1x45 INC W)
                    G01 Z10.0 F0.06
                    G02 X13.0 Z12.5 R2.5 F0.05 (ARC CW)
                    G01 Z20.0 F0.06
                    G03 X15.6 Z22.0 R2.0 F0.05 (ARC CCW)
                    G01 Z28.0 F0.06
                    G00 U2.0
                    G00 Z-1.0 (RETRACT INC U)
                    T100 T01 (CUT-OFF)
                    M3 S2200
                    G00 X17.0 Z30.0
                    G01 X-0.8 F0.03
                    G00 X18.0
                    M26 M5
                    M99
                """.trimIndent(),
                path2Code = """
                    O2001 (PATH2 IDLE)
                    G130
                    G00 X0.0 Z0.0
                    M99
                """.trimIndent()
            ),
            GCodeProgramSummary(
                id = 0,
                title = "O2002 - Grooving, Drilling & Parting Demo",
                description = "Contoh khusus proses alur (grooving), pengeboran sumbu pusat G83, boring dalam T1400, dan pemotongan parting T100.",
                barDiameterMm = 14.0,
                barLengthMm = 35.0,
                updatedAtEpochMs = now - 120_000,
                isBuiltInSample = true,
                path1Code = """
                    O2002 (GROOVE + DRILL + BORE + PART)
                    G18 G99 G97 G40 M25
                    T200 T02
                    M3 S3200
                    G00 X15.0 Z0.0
                    G01 X12.0 Z0.0 F0.08
                    G01 Z22.0 F0.08
                    G00 X15.0
                    (--- DUAL OD GROOVES ---)
                    T400 T04
                    M3 S2000
                    G00 X13.5 Z6.0
                    G01 X8.0 F0.03
                    G04 U0.2
                    G00 X13.5
                    G00 Z14.0
                    G01 X7.5 F0.03
                    G04 U0.2
                    G00 X15.0
                    (--- CENTER DRILL + PECK DRILL + BORE ---)
                    T1100 T11
                    M3 S3000
                    G00 X0.0 Z-1.0
                    G01 Z2.5 F0.05
                    G00 Z-1.0
                    T1200 T12
                    G00 X0.0 Z-1.0
                    G83 Z14.0 Q3.5 R-0.5 F0.06
                    G80
                    G00 Z-1.0
                    T1400 T14 (INTERNAL BORING)
                    M3 S3500
                    G00 X4.0 Z-1.0
                    G01 X6.0 Z0.0 F0.05
                    G01 Z10.0 F0.05
                    G01 X4.0 F0.08
                    G00 Z-1.0
                    (--- PARTING CUT-OFF ---)
                    T100 T01
                    M3 S2200
                    G00 X15.0 Z24.0
                    G01 X-0.6 F0.03
                    G00 X16.0
                    M26 M5
                    M99
                """.trimIndent(),
                path2Code = """
                    O2002 (PATH2 IDLE)
                    G130
                    G00 X0.0 Z0.0
                    M99
                """.trimIndent()
            )
        )
    }
}
