package com.example.domain.model

enum class MachinePath(val label: String, val axesLabel: String) {
    PATH1("PATH1 (Main)", "X1 / Y1 / Z1 / C1"),
    PATH2("PATH2 (Sub)", "X2 / Z2 / C2")
}

enum class UnitSystem(val suffix: String, val mmFactor: Double) {
    MM("mm", 1.0),
    INCH("in", 25.4);

    fun fromMm(mm: Double): Double = mm / mmFactor
    fun toMm(value: Double): Double = value * mmFactor
}

enum class MotionType {
    RAPID,          // G00 (Green)
    LINEAR,         // G01 / Turning / Threading / Drilling (Blue)
    ARC_CW,         // G02 (Yellow)
    ARC_CCW,        // G03 (Yellow)
    DWELL,          // G04
    TOOL_CHANGE,    // Txxxx
    SYNC_WAIT,      // M200-M899 / M40 / M82
    NONE
}

enum class WorkPlane(val code: String) {
    G17("G17 (X-Y)"),
    G18("G18 (Z-X)"),
    G19("G19 (Y-Z)")
}

enum class FeedMode(val code: String, val unitLabel: String) {
    G98("G98", "mm/min"),
    G99("G99", "mm/rev")
}

enum class CompensationMode(val code: String) {
    G40("G40"),
    G41("G41"),
    G42("G42")
}

enum class SpindleDirection(val code: String) {
    STOP("M5"),
    CW("M3"),
    CCW("M4")
}

enum class CodeOrigin(val badge: String) {
    ISO_STANDARD("ISO/FANUC"),
    STAR_UNIQUE("STAR SB-20R"),
    UNKNOWN_NEED_VERIFICATION("UNKNOWN / NEED VERIFICATION")
}

enum class ToolCategory(val label: String, val path: MachinePath) {
    GANG_TOOL_POST("Gang Tool Post", MachinePath.PATH1),
    FRONT_SLEEVE("4-Spindle Sleeve", MachinePath.PATH1),
    CROSS_DRILL("Cross Drilling Unit", MachinePath.PATH1),
    BACK_ATTACHMENT("Back Attachment (Sub)", MachinePath.PATH2)
}

enum class ToolType(val label: String, val supports2DMaterialRemoval: Boolean) {
    CUT_OFF("Cut-off / Parting", true),
    OD_TURNING("OD Turning", true),
    GROOVING("Grooving", true),
    THREADING("Threading", true),
    DRILL("Center / Front Drill", true),
    BORING("Internal Boring", true),
    TAP("Rigid Tap", true),
    CROSS_DRILL("Cross Drill (Y/C)", false),
    CROSS_MILL("Cross Mill / Slot (Y/C)", false),
    STOPPER("Work Stopper", false),
    SUB_SPINDLE("Sub-Spindle Chuck / Eject", false)
}

data class ToolDefinition(
    val id: Long = 0,
    val toolNumber: Int,             // e.g. 100, 200, 1100, 2100, 3100
    val wearOffsetNumber: Int = 0,   // 0..64
    val name: String,
    val path: MachinePath,
    val category: ToolCategory,
    val type: ToolType,
    val holderPosition: String,      // e.g. "Gang Station 1 (12mm)"
    val geometrySummary: String,     // e.g. "Insert 2.0mm Width" or "DNMG 55° R0.4"
    val cutWidthMm: Double = 2.0,    // Effective width for grooving/cut-off/drill diameter
    val geomOffsetX: Double = 0.0,
    val geomOffsetY: Double = 0.0,
    val geomOffsetZ: Double = 0.0,
    val wearOffsetX: Double = 0.0,
    val wearOffsetY: Double = 0.0,
    val wearOffsetZ: Double = 0.0,
    val noseRadiusMm: Double = 0.4,
    val imaginaryNoseOrientation: Int = 3, // FANUC 0..9
    val isVisible: Boolean = true,
    val isCompared: Boolean = false,
    val colorIndex: Int = 0
) {
    val formattedCode: String
        get() = if (toolNumber < 1000) "T${toolNumber.toString().padStart(3, '0')}" else "T$toolNumber"
}

data class StrokeLimits(
    val x1Min: Double = -3.0,
    val x1Max: Double = 149.0,
    val y1Min: Double = -597.0,
    val y1Max: Double = 37.0,
    val z1Min: Double = -1.0,
    val z1Max: Double = 206.0,
    val x2Min: Double = -1.0,
    val x2Max: Double = 521.0,
    val z2Min: Double = -0.5,
    val z2Max: Double = 210.5
)

data class MachineConfig(
    val id: String = "sb20r_gb_6sta",
    val name: String = "SB-20R Guide Bush + 6-Sta 12mm [0M103]",
    val isGuideBush: Boolean = true,
    val gangStations: Int = 6,
    val gangPitchMm: Double = 25.0,
    val gangHolderCode: String = "0M103",
    val crossUnitCode: String = "0M151",
    val crossSpindleCount: Int = 5,
    val barStockDiameterMm: Double = 12.0,
    val barStockLengthMm: Double = 60.0,
    val maxBarDiameterMm: Double = 20.0,
    val jDimensionMm: Double = 2.0,
    val maxMainSpindleRpm: Int = 10000,
    val maxSubSpindleRpm: Int = 9000,
    val maxPowerToolRpm: Int = 8000,
    val rapidTraverseMmMin: Double = 35000.0,
    val maxCuttingFeedMmMin: Double = 10000.0,
    val strokes: StrokeLimits = StrokeLimits(),
    val isActive: Boolean = true
)

/**
 * Tracks all 7 FANUC 0i-TD control axes on STAR SB-20R type G.
 * X1, Y1, X2 are stored in diametrical mm per FANUC Lathe Type A.
 */
data class AxisPosition(
    val x1: Double = 24.0,
    val y1: Double = 0.0,
    val z1: Double = -2.0,
    val c1: Double = 0.0,
    val x2: Double = 0.0,
    val z2: Double = 0.0,
    val c2: Double = 0.0
) {
    fun xFor(path: MachinePath): Double = if (path == MachinePath.PATH1) x1 else x2
    fun zFor(path: MachinePath): Double = if (path == MachinePath.PATH1) z1 else z2
    fun cFor(path: MachinePath): Double = if (path == MachinePath.PATH1) c1 else c2
}

data class GCodeWord(
    val letter: Char,
    val rawValue: String,
    val numericValue: Double?,
    val macroVar: Int? = null
)

data class ParsedBlock(
    val lineNumber: Int,              // 1-based line number in editor
    val rawLine: String,
    val sequenceNumber: Int? = null,  // Nxxx
    val isBlockSkip: Boolean = false, // Leading '/'
    val programNumber: String? = null,// Oxxxx
    val comments: List<String> = emptyList(),
    val words: List<GCodeWord> = emptyList(),
    val gCodes: List<Int> = emptyList(),
    val mCodes: List<Int> = emptyList(),
    val macroAssignments: Map<Int, Double> = emptyMap(),
    val syntaxErrors: List<String> = emptyList(),
    val unknownCodes: List<String> = emptyList(),
    val isEmpty: Boolean = false
)

data class ArcCenter(
    val z: Double,
    val xRadius: Double,
    val radius: Double
)

enum class MaterialOperationType(val label: String) {
    NONE("Non-Cutting"),
    OD_TURNING("OD Turning"),
    GROOVING("Grooving"),
    PARTING("Parting / Cut-off"),
    DRILLING("Center Drilling"),
    BORING("Internal Boring"),
    UNSUPPORTED_NON_2D("Non-2D Process (Y/C/Sub Transfer)")
}

/**
 * A single 2D/7-axis motion segment in the Z-X plane (X stored diametrical in mm).
 */
data class ToolpathSegment(
    val index: Int,
    val lineNumber: Int,
    val rawBlock: String,
    val path: MachinePath,
    val motionType: MotionType,
    val startX: Double,         // Diametrical mm
    val startZ: Double,         // mm
    val endX: Double,           // Diametrical mm
    val endZ: Double,           // mm
    val startY: Double = 0.0,
    val endY: Double = 0.0,
    val startC: Double = 0.0,
    val endC: Double = 0.0,
    val arcCenter: ArcCenter? = null,
    val arcPoints: List<Pair<Double, Double>> = emptyList(), // (Z, X_diam) sampled polyline for crisp Canvas rendering
    val toolNumber: Int,
    val wearOffsetNumber: Int,
    val feedRate: Double,
    val feedMode: FeedMode,
    val spindleRpm: Int,
    val spindleDirection: SpindleDirection,
    val workPlane: WorkPlane,
    val compensationMode: CompensationMode,
    val distanceMm: Double,
    val estimatedSeconds: Double,
    val materialOperation: MaterialOperationType = MaterialOperationType.NONE,
    val hasAlarm: Boolean = false,
    val alarmCode: String? = null,
    val note: String? = null
)

enum class DiagnosticSeverity {
    INFO,
    WARNING,
    ALARM
}

data class ProgramDiagnostic(
    val lineNumber: Int,
    val code: String,              // e.g. "OT500", "OT504", "MC3602", "PS010", "COLLISION"
    val origin: CodeOrigin,
    val severity: DiagnosticSeverity,
    val message: String
)

data class ProgramAnalysisReport(
    val path: MachinePath,
    val totalLines: Int = 0,
    val totalBlocks: Int = 0,
    val g00Count: Int = 0,
    val g01Count: Int = 0,
    val g02Count: Int = 0,
    val g03Count: Int = 0,
    val rapidDistanceMm: Double = 0.0,
    val cuttingDistanceMm: Double = 0.0,
    val toolChangeCount: Int = 0,
    val usedTools: List<Int> = emptyList(),
    val estimatedCycleSeconds: Double = 0.0,
    val minX: Double = 0.0,
    val maxX: Double = 0.0,
    val minZ: Double = 0.0,
    val maxZ: Double = 0.0,
    val unknownCodes: List<String> = emptyList(),
    val diagnostics: List<ProgramDiagnostic> = emptyList(),
    val hasNon2DOperations: Boolean = false
) {
    val alarmCount: Int get() = diagnostics.count { it.severity == DiagnosticSeverity.ALARM }
    val warningCount: Int get() = diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
    val statusLabel: String
        get() = when {
            alarmCount > 0 -> "ALARM ($alarmCount)"
            warningCount > 0 -> "PERINGATAN ($warningCount)"
            totalBlocks == 0 -> "KOSONG"
            else -> "VALID"
        }
}

/**
 * Discretized 2D cylindrical bar stock cross-section along Z axis (for Z in [0, stockLengthMm]).
 * outerRadii[i] stores outer radius (>= 0), innerRadii[i] stores drilled/bored inner bore radius.
 */
data class MaterialProfile(
    val stockDiameterMm: Double,
    val stockLengthMm: Double,
    val zMinMm: Double,
    val zStepMm: Double,
    val outerRadii: FloatArray,
    val innerRadii: FloatArray,
    val partedAtZ: Double? = null,
    val activeNon2DNotice: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MaterialProfile) return false
        return stockDiameterMm == other.stockDiameterMm &&
            stockLengthMm == other.stockLengthMm &&
            zMinMm == other.zMinMm &&
            zStepMm == other.zStepMm &&
            partedAtZ == other.partedAtZ &&
            activeNon2DNotice == other.activeNon2DNotice &&
            outerRadii.contentEquals(other.outerRadii) &&
            innerRadii.contentEquals(other.innerRadii)
    }

    override fun hashCode(): Int {
        var result = stockDiameterMm.hashCode()
        result = 31 * result + stockLengthMm.hashCode()
        result = 31 * result + outerRadii.contentHashCode()
        result = 31 * result + innerRadii.contentHashCode()
        result = 31 * result + (partedAtZ?.hashCode() ?: 0)
        result = 31 * result + (activeNon2DNotice?.hashCode() ?: 0)
        return result
    }
}

data class SimulationSnapshot(
    val isPlaying: Boolean = false,
    val speedMultiplier: Float = 1.0f,
    val currentSegmentIndex: Int = -1,
    val segmentProgress: Float = 1.0f, // 0f..1f interpolation along current segment
    val activeLineNumber: Int = 1,
    val currentPosition: AxisPosition = AxisPosition(),
    val activeToolNumber: Int = 100,
    val activeWearOffset: Int = 0,
    val currentFeedRate: Double = 0.0,
    val currentFeedMode: FeedMode = FeedMode.G99,
    val currentSpindleRpm: Int = 0,
    val currentSpindleDir: SpindleDirection = SpindleDirection.STOP,
    val currentMotionType: MotionType = MotionType.RAPID,
    val currentPlane: WorkPlane = WorkPlane.G18,
    val currentCompMode: CompensationMode = CompensationMode.G40,
    val activeMaterialOperation: MaterialOperationType = MaterialOperationType.NONE,
    val activeNon2DNotice: String? = null
)

data class GCodeProgramSummary(
    val id: Long,
    val title: String,
    val description: String,
    val path1Code: String,
    val path2Code: String,
    val barDiameterMm: Double,
    val barLengthMm: Double,
    val updatedAtEpochMs: Long,
    val isBuiltInSample: Boolean = false,
    val blockCount: Int = 0,
    val alarmCount: Int = 0
)
