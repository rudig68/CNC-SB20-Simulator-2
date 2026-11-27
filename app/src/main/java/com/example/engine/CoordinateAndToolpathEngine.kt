package com.example.engine

import com.example.domain.model.ArcCenter
import com.example.domain.model.CodeOrigin
import com.example.domain.model.CompensationMode
import com.example.domain.model.DiagnosticSeverity
import com.example.domain.model.FeedMode
import com.example.domain.model.MachineConfig
import com.example.domain.model.MachinePath
import com.example.domain.model.MaterialOperationType
import com.example.domain.model.MotionType
import com.example.domain.model.ParsedBlock
import com.example.domain.model.ProgramDiagnostic
import com.example.domain.model.Sb20rManualCatalog
import com.example.domain.model.SpindleDirection
import com.example.domain.model.ToolDefinition
import com.example.domain.model.ToolType
import com.example.domain.model.ToolpathSegment
import com.example.domain.model.UnitSystem
import com.example.domain.model.WorkPlane
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class ToolpathBuildOutput(
    val segments: List<ToolpathSegment>,
    val diagnostics: List<ProgramDiagnostic>,
    val usedTools: List<Int>,
    val toolChangeCount: Int,
    val effectiveBarDiameterMm: Double,
    val effectivePartLengthMm: Double
)

/**
 * Coordinate & Toolpath Engine calibrated strictly to STAR SB-20R type G (FANUC 0i-TD Type A).
 *
 * Key verified rules from Operation Manual No.201L0E/1-1:
 * - X and Y are DIAMETRICAL; U and V are incremental diametrical; Z/W are axial; C/H are angular.
 * - Absolute (X/Y/Z/C) and Incremental (U/V/W/H) may be freely combined in the same block.
 * - G90 is OD/ID Turning Canned Cycle (Group 01), NOT Absolute mode!
 * - G91 and G54 are NOT supported on SB-20R; flagged as UNKNOWN / NEED VERIFICATION.
 * - Enforces 1st Soft OT (stroke), 2nd Soft OT (per-tool Z2), 3rd Soft OT (X2>1.0 & Z2>50.0 -> OT504),
 *   and verified Star interlocks (MC3602, MC3604, MC3612, EX1005, EX1024, EX1027, EX1104, EX1133).
 */
class CoordinateAndToolpathEngine {

    fun generateToolpath(
        blocks: List<ParsedBlock>,
        path: MachinePath,
        config: MachineConfig,
        tools: List<ToolDefinition>,
        defaultUnit: UnitSystem = UnitSystem.MM,
        skipBlockSkipLines: Boolean = false
    ): ToolpathBuildOutput {
        val toolMap = tools.associateBy { it.toolNumber }
        val segments = mutableListOf<ToolpathSegment>()
        val diagnostics = mutableListOf<ProgramDiagnostic>()
        val usedTools = linkedSetOf<Int>()
        var toolChangeCount = 0

        // Macro variables (#522..#531 populated by G266)
        val macros = mutableMapOf<Int, Double>(
            531 to config.barStockDiameterMm, // A: Bar diameter
            530 to config.barStockLengthMm,   // W: Part length
            529 to 2500.0,                    // S: Cut-off RPM
            528 to 2.0,                       // B: Cut-off blade width
            525 to -2.0,                      // Z: Z1 start position
            524 to -0.8,                      // X: Cut-off end X
            522 to 0.04                       // F: Cut-off feedrate
        )

        // Modal state (Power-on defaults verified from Manual Sec. 8-10)
        var currentUnit = defaultUnit
        var activeMotionG = 0              // G00 default
        var activePlane = WorkPlane.G18    // Z-X default
        var activeFeedMode = FeedMode.G99  // mm/rev default
        var activeComp = CompensationMode.G40
        var cssMode = false                // G97 default
        var activeCannedDrillG = 80        // G80 default
        var activeTool = if (path == MachinePath.PATH1) 100 else 2000
        var activeWearOffset = 0
        var feedRate = 0.08
        var spindleRpm = 0
        var spindleDir = SpindleDirection.STOP
        var cAxisMode = false
        var spindleSyncM82 = false
        var z1WorkShift = 0.0
        var z2WorkShift = 0.0
        var directToolPathMode = 170       // G170 default

        // Current programmed axis coordinates (mm, diametrical for X and Y)
        var curX = if (path == MachinePath.PATH1) config.barStockDiameterMm + 4.0 else 0.0
        var curY = 0.0
        var curZ = if (path == MachinePath.PATH1) -2.0 else 0.0
        var curC = 0.0

        var effectiveBarDia = config.barStockDiameterMm
        var effectivePartLen = config.barStockLengthMm

        fun unitScale(): Double = currentUnit.mmFactor

        fun resolveWord(block: ParsedBlock, letter: Char): Double? {
            val w = block.words.lastOrNull { it.letter == letter } ?: return null
            return w.numericValue ?: w.macroVar?.let { macros[it] }
        }

        fun applyToolOffsets(toolNo: Int, wearNo: Int, x: Double, y: Double, z: Double): Triple<Double, Double, Double> {
            val t = toolMap[toolNo] ?: return Triple(x, y, z)
            val applyWear = wearNo > 0
            val ox = t.geomOffsetX + if (applyWear) t.wearOffsetX else 0.0
            val oy = t.geomOffsetY + if (applyWear) t.wearOffsetY else 0.0
            val oz = t.geomOffsetZ + if (applyWear) t.wearOffsetZ else 0.0
            return Triple(x + ox, y + oy, z + oz)
        }

        fun classifyMaterialOp(motionType: MotionType, toolNo: Int, isYorCMove: Boolean): MaterialOperationType {
            if (motionType == MotionType.RAPID || motionType == MotionType.DWELL ||
                motionType == MotionType.TOOL_CHANGE || motionType == MotionType.SYNC_WAIT ||
                motionType == MotionType.NONE
            ) {
                return MaterialOperationType.NONE
            }
            val tool = toolMap[toolNo]
            if (isYorCMove || activePlane != WorkPlane.G18 || cAxisMode) {
                return MaterialOperationType.UNSUPPORTED_NON_2D
            }
            if (path == MachinePath.PATH2 && (toolNo == 2000 || toolNo == 2900)) {
                return MaterialOperationType.UNSUPPORTED_NON_2D
            }
            return when (tool?.type) {
                ToolType.CUT_OFF -> MaterialOperationType.PARTING
                ToolType.GROOVING -> MaterialOperationType.GROOVING
                ToolType.DRILL, ToolType.TAP -> MaterialOperationType.DRILLING
                ToolType.BORING -> MaterialOperationType.BORING
                ToolType.OD_TURNING, ToolType.THREADING -> MaterialOperationType.OD_TURNING
                ToolType.CROSS_DRILL, ToolType.CROSS_MILL, ToolType.SUB_SPINDLE, ToolType.STOPPER ->
                    MaterialOperationType.UNSUPPORTED_NON_2D
                null -> MaterialOperationType.OD_TURNING
            }
        }

        fun estimateSeconds(distanceMm: Double, motionType: MotionType): Double {
            if (distanceMm <= 1e-6) return 0.0
            return if (motionType == MotionType.RAPID) {
                (distanceMm / config.rapidTraverseMmMin) * 60.0
            } else {
                val effectiveMmPerMin = when (activeFeedMode) {
                    FeedMode.G98 -> max(feedRate, 1.0)
                    FeedMode.G99 -> max(feedRate * max(spindleRpm, 500), 1.0)
                }.coerceAtMost(config.maxCuttingFeedMmMin)
                (distanceMm / effectiveMmPerMin) * 60.0
            }
        }

        fun checkSoftOverTravel(
            lineNum: Int,
            targetX: Double,
            targetY: Double,
            targetZ: Double
        ): String? {
            val s = config.strokes
            if (path == MachinePath.PATH1) {
                if (targetX < s.x1Min || targetX > s.x1Max) {
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = lineNum,
                            code = "OT500",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.ALARM,
                            message = "First Soft OT X1: %.3f mm di luar rentang [%.1f .. %.1f]".format(targetX, s.x1Min, s.x1Max)
                        )
                    )
                    return "OT500"
                }
                if (targetY < s.y1Min || targetY > s.y1Max) {
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = lineNum,
                            code = "OT500",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.ALARM,
                            message = "First Soft OT Y1: %.3f mm di luar rentang [%.1f .. %.1f]".format(targetY, s.y1Min, s.y1Max)
                        )
                    )
                    return "OT500"
                }
                if (targetZ < s.z1Min || targetZ > s.z1Max) {
                    val modeLabel = if (config.isGuideBush) "Guide Bush 205mm" else "Non-Guide Bush 50mm"
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = lineNum,
                            code = "OT500",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.ALARM,
                            message = "First Soft OT Z1 ($modeLabel): %.3f mm di luar [%.1f .. %.1f]".format(targetZ, s.z1Min, s.z1Max)
                        )
                    )
                    return "OT500"
                }
            } else {
                // PATH2 Soft OT 1, 2, 3
                if (targetX < s.x2Min || targetX > s.x2Max) {
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = lineNum,
                            code = "OT500",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.ALARM,
                            message = "First Soft OT X2: %.3f mm di luar rentang [%.1f .. %.1f]".format(targetX, s.x2Min, s.x2Max)
                        )
                    )
                    return "OT500"
                }
                if (targetZ < s.z2Min || targetZ > s.z2Max) {
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = lineNum,
                            code = "OT500",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.ALARM,
                            message = "First Soft OT Z2: %.3f mm di luar rentang [%.1f .. %.1f]".format(targetZ, s.z2Min, s.z2Max)
                        )
                    )
                    return "OT500"
                }
                // Second Soft OT Z2 limit per active tool (Manual Sec. 8-5-2)
                val z2ToolMax = Sb20rManualCatalog.secondSoftOtZ2Max(activeTool, config.gangStations)
                if (targetZ > z2ToolMax) {
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = lineNum,
                            code = "OT500",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.ALARM,
                            message = "Second Soft OT Z2 untuk T$activeTool: %.3f mm > batas %.1f mm (Manual 8-5-2)".format(targetZ, z2ToolMax)
                        )
                    )
                    return "OT500"
                }
                // Third Soft OT Prohibition Zone (Manual Sec. 8-5-3): X2 > 1.0 AND Z2 > 50.0
                if (targetX > 1.0 && targetZ > 50.0) {
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = lineNum,
                            code = "OT504",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.ALARM,
                            message = "Third Soft OT (OT504 OVER TRAVEL): Zona larangan X2 > 1.0 & Z2 > 50.0 (X2=%.2f, Z2=%.2f)".format(targetX, targetZ)
                        )
                    )
                    return "OT504"
                }
            }
            return null
        }

        fun appendLinearSegment(
            block: ParsedBlock,
            motionType: MotionType,
            toX: Double,
            toY: Double,
            toZ: Double,
            toC: Double,
            note: String? = null
        ) {
            val workZ = toZ + if (path == MachinePath.PATH1) z1WorkShift else z2WorkShift
            val (effX, effY, effZ) = applyToolOffsets(activeTool, activeWearOffset, toX, toY, workZ)
            val alarm = checkSoftOverTravel(block.lineNumber, effX, effY, effZ)

            val prevWorkZ = curZ + if (path == MachinePath.PATH1) z1WorkShift else z2WorkShift
            val (prevEffX, prevEffY, prevEffZ) = applyToolOffsets(activeTool, activeWearOffset, curX, curY, prevWorkZ)

            val radialDx = (effX - prevEffX) / 2.0
            val dz = effZ - prevEffZ
            val dy = (effY - prevEffY) / 2.0
            val dist = sqrt(radialDx * radialDx + dy * dy + dz * dz)
            val isYorC = abs(toY - curY) > 1e-4 || abs(toC - curC) > 1e-4

            segments.add(
                ToolpathSegment(
                    index = segments.size,
                    lineNumber = block.lineNumber,
                    rawBlock = block.rawLine.trim(),
                    path = path,
                    motionType = motionType,
                    startX = prevEffX,
                    startZ = prevEffZ,
                    endX = effX,
                    endZ = effZ,
                    startY = prevEffY,
                    endY = effY,
                    startC = curC,
                    endC = toC,
                    toolNumber = activeTool,
                    wearOffsetNumber = activeWearOffset,
                    feedRate = feedRate,
                    feedMode = activeFeedMode,
                    spindleRpm = spindleRpm,
                    spindleDirection = spindleDir,
                    workPlane = activePlane,
                    compensationMode = activeComp,
                    distanceMm = dist,
                    estimatedSeconds = estimateSeconds(dist, motionType),
                    materialOperation = classifyMaterialOp(motionType, activeTool, isYorC),
                    hasAlarm = alarm != null,
                    alarmCode = alarm,
                    note = note
                )
            )
            curX = toX
            curY = toY
            curZ = toZ
            curC = toC
        }

        fun appendArcSegment(
            block: ParsedBlock,
            isClockwise: Boolean,
            toX: Double,
            toY: Double,
            toZ: Double,
            toC: Double,
            rParam: Double?,
            iParam: Double?,
            kParam: Double?
        ) {
            val prevWorkZ = curZ + if (path == MachinePath.PATH1) z1WorkShift else z2WorkShift
            val workZ = toZ + if (path == MachinePath.PATH1) z1WorkShift else z2WorkShift
            val (sxDiam, prevEffY, sz) = applyToolOffsets(activeTool, activeWearOffset, curX, curY, prevWorkZ)
            val (exDiam, effY, ez) = applyToolOffsets(activeTool, activeWearOffset, toX, toY, workZ)

            val alarm = checkSoftOverTravel(block.lineNumber, exDiam, effY, ez)
            val sr = sxDiam / 2.0
            val er = exDiam / 2.0

            val dz = ez - sz
            val dr = er - sr
            val chord = hypot(dz, dr)

            var arcError: String? = alarm
            var centerZ = (sz + ez) / 2.0
            var centerR = (sr + er) / 2.0
            var radius = chord / 2.0

            if (rParam != null) {
                val absR = abs(rParam)
                if (chord < 1e-6) {
                    arcError = "PS020"
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = block.lineNumber,
                            code = "PS020",
                            origin = CodeOrigin.ISO_STANDARD,
                            severity = DiagnosticSeverity.ALARM,
                            message = "Busur G02/G03 dengan parameter R tidak boleh memiliki titik awal == titik akhir"
                        )
                    )
                } else if (absR * 2.0 < chord - 0.01) {
                    arcError = "PS020"
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = block.lineNumber,
                            code = "PS020",
                            origin = CodeOrigin.ISO_STANDARD,
                            severity = DiagnosticSeverity.ALARM,
                            message = "Radius busur R=%.3f terlalu kecil untuk jarak chord %.3f mm".format(absR, chord)
                        )
                    )
                } else {
                    radius = absR
                    val midZ = (sz + ez) / 2.0
                    val midR = (sr + er) / 2.0
                    val h = sqrt(max(0.0, radius * radius - (chord / 2.0) * (chord / 2.0)))
                    val ux = -dr / chord
                    val uz = dz / chord
                    // In Z-X plane (Z horizontal right, X vertical up):
                    // Clockwise (G02) center lies to the right of travel vector; CCW (G03) to the left.
                    val sign = if (isClockwise) -1.0 else 1.0
                    val finalSign = if (rParam < 0) -sign else sign
                    centerZ = midZ + finalSign * h * ux
                    centerR = midR + finalSign * h * uz
                }
            } else if (iParam != null || kParam != null) {
                // FANUC Lathe: I is incremental radial X, K is incremental axial Z from start point
                val iVal = iParam ?: 0.0
                val kVal = kParam ?: 0.0
                centerR = sr + iVal
                centerZ = sz + kVal
                val rStart = hypot(sz - centerZ, sr - centerR)
                val rEnd = hypot(ez - centerZ, er - centerR)
                radius = rStart
                if (abs(rStart - rEnd) > 0.15) {
                    arcError = "PS020"
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = block.lineNumber,
                            code = "PS020",
                            origin = CodeOrigin.ISO_STANDARD,
                            severity = DiagnosticSeverity.ALARM,
                            message = "Error titik pusat busur I/K: radius awal (%.3f) != radius akhir (%.3f)".format(rStart, rEnd)
                        )
                    )
                }
            } else {
                arcError = "PS020"
                diagnostics.add(
                    ProgramDiagnostic(
                        lineNumber = block.lineNumber,
                        code = "PS020",
                        origin = CodeOrigin.ISO_STANDARD,
                        severity = DiagnosticSeverity.ALARM,
                        message = "Blok G02/G03 membutuhkan parameter R atau I/K"
                    )
                )
            }

            // Sample smooth arc points in (Z, X_diam)
            val startAngle = atan2(sr - centerR, sz - centerZ)
            val endAngle = atan2(er - centerR, ez - centerZ)
            var sweep = endAngle - startAngle
            if (isClockwise) {
                if (sweep >= 0) sweep -= 2.0 * PI
            } else {
                if (sweep <= 0) sweep += 2.0 * PI
            }
            if (abs(sweep) < 1e-6 && chord < 1e-6) {
                sweep = if (isClockwise) -2.0 * PI else 2.0 * PI
            }

            val steps = max(12, min(48, (abs(sweep) * 24.0 / PI).toInt()))
            val arcPoints = ArrayList<Pair<Double, Double>>(steps + 1)
            for (sIdx in 0..steps) {
                val t = sIdx.toDouble() / steps
                val angle = startAngle + sweep * t
                val pz = centerZ + radius * cos(angle)
                val pr = centerR + radius * sin(angle)
                arcPoints.add(pz to (pr * 2.0))
            }

            val arcLen = abs(sweep) * radius
            val motionType = if (isClockwise) MotionType.ARC_CW else MotionType.ARC_CCW
            val isYorC = abs(toY - curY) > 1e-4 || abs(toC - curC) > 1e-4

            segments.add(
                ToolpathSegment(
                    index = segments.size,
                    lineNumber = block.lineNumber,
                    rawBlock = block.rawLine.trim(),
                    path = path,
                    motionType = motionType,
                    startX = sxDiam,
                    startZ = sz,
                    endX = exDiam,
                    endZ = ez,
                    startY = prevEffY,
                    endY = effY,
                    startC = curC,
                    endC = toC,
                    arcCenter = ArcCenter(centerZ, centerR, radius),
                    arcPoints = arcPoints,
                    toolNumber = activeTool,
                    wearOffsetNumber = activeWearOffset,
                    feedRate = feedRate,
                    feedMode = activeFeedMode,
                    spindleRpm = spindleRpm,
                    spindleDirection = spindleDir,
                    workPlane = activePlane,
                    compensationMode = activeComp,
                    distanceMm = arcLen,
                    estimatedSeconds = estimateSeconds(arcLen, motionType),
                    materialOperation = classifyMaterialOp(motionType, activeTool, isYorC),
                    hasAlarm = arcError != null,
                    alarmCode = arcError
                )
            )
            curX = toX
            curY = toY
            curZ = toZ
            curC = toC
        }

        // Process each parsed block sequentially
        for (block in blocks) {
            if (block.isEmpty) continue
            if (skipBlockSkipLines && block.isBlockSkip) continue

            // Report syntax errors from parser
            for (err in block.syntaxErrors) {
                diagnostics.add(
                    ProgramDiagnostic(
                        lineNumber = block.lineNumber,
                        code = "SYNTAX",
                        origin = CodeOrigin.ISO_STANDARD,
                        severity = DiagnosticSeverity.ALARM,
                        message = err
                    )
                )
            }

            // Report unknown / unverified codes from parser
            for (unknown in block.unknownCodes) {
                val numericCode = unknown.drop(1).toIntOrNull()
                val customNote = if (unknown.startsWith("G") && numericCode != null) {
                    Sb20rManualCatalog.unverifiedOrUnsupportedNotes[numericCode]
                } else null
                diagnostics.add(
                    ProgramDiagnostic(
                        lineNumber = block.lineNumber,
                        code = "PS010",
                        origin = CodeOrigin.UNKNOWN_NEED_VERIFICATION,
                        severity = DiagnosticSeverity.WARNING,
                        message = customNote ?: "Kode '$unknown' belum terverifikasi di manual STAR SB-20R type G (UNKNOWN / NEED VERIFICATION)"
                    )
                )
            }

            // Apply macro variable assignments
            block.macroAssignments.forEach { (k, v) -> macros[k] = v }

            // Handle Feedrate F and Spindle S words
            resolveWord(block, 'F')?.let { fVal ->
                if (fVal > 0) feedRate = fVal * unitScale()
            }
            val blockSpindleS = resolveWord(block, 'S')?.toInt()
            if (blockSpindleS != null) {
                spindleRpm = blockSpindleS
                val maxAllowed = if (path == MachinePath.PATH1) config.maxMainSpindleRpm else config.maxSubSpindleRpm
                if (spindleRpm > maxAllowed && !block.mCodes.any { it in setOf(36, 37, 56, 57) }) {
                    diagnostics.add(
                        ProgramDiagnostic(
                            lineNumber = block.lineNumber,
                            code = "RPM_LIMIT",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.WARNING,
                            message = "Putaran S$spindleRpm melebihi batas maksimum spindle ($maxAllowed rpm)"
                        )
                    )
                }
            }

            // Handle Tool commands (Txxxx tool selection & Txx wear offset — multiple T words allowed in 1 block e.g. T200 T02)
            val tWords = block.words.filter { it.letter == 'T' }
            for (tw in tWords) {
                val tInt = tw.numericValue?.toInt() ?: continue
                if (tInt == 0) {
                    activeWearOffset = 0
                } else if (tInt in 1..99) {
                    activeWearOffset = tInt
                } else {
                    // Tool Station Selection (3-digit T100..T900 or 4-digit T1100..T3523)
                    val normalizedTool = tInt
                    if (activeComp != CompensationMode.G40) {
                        diagnostics.add(
                            ProgramDiagnostic(
                                lineNumber = block.lineNumber,
                                code = "MC3602",
                                origin = CodeOrigin.STAR_UNIQUE,
                                severity = DiagnosticSeverity.ALARM,
                                message = "Alarm MC3602: Pemilihan tool T$normalizedTool dilarang saat kompensasi G41/G42 aktif"
                            )
                        )
                    }
                    if (!Sb20rManualCatalog.isValidToolNumber(normalizedTool, config.gangStations)) {
                        diagnostics.add(
                            ProgramDiagnostic(
                                lineNumber = block.lineNumber,
                                code = "MC3604",
                                origin = CodeOrigin.STAR_UNIQUE,
                                severity = DiagnosticSeverity.ALARM,
                                message = "Alarm MC3604: Nomor tool T$normalizedTool di luar konfigurasi mesin (${config.gangStations}-Station)"
                            )
                        )
                    }
                    if (normalizedTool in 3100..3523 && cssMode) {
                        diagnostics.add(
                            ProgramDiagnostic(
                                lineNumber = block.lineNumber,
                                code = "MC3612",
                                origin = CodeOrigin.STAR_UNIQUE,
                                severity = DiagnosticSeverity.ALARM,
                                message = "Alarm MC3612: Power-driven tool T$normalizedTool tidak boleh dipilih saat mode G96 (CSS) aktif"
                            )
                        )
                    }

                    if (normalizedTool != activeTool) {
                        toolChangeCount++
                    }
                    activeTool = normalizedTool
                    usedTools.add(activeTool)

                    // Add a lightweight tool-change marker segment
                    val curWorkZ = curZ + if (path == MachinePath.PATH1) z1WorkShift else z2WorkShift
                    val (ex, ey, ez) = applyToolOffsets(activeTool, activeWearOffset, curX, curY, curWorkZ)
                    segments.add(
                        ToolpathSegment(
                            index = segments.size,
                            lineNumber = block.lineNumber,
                            rawBlock = block.rawLine.trim(),
                            path = path,
                            motionType = MotionType.TOOL_CHANGE,
                            startX = ex,
                            startZ = ez,
                            endX = ex,
                            endZ = ez,
                            startY = ey,
                            endY = ey,
                            startC = curC,
                            endC = curC,
                            toolNumber = activeTool,
                            wearOffsetNumber = activeWearOffset,
                            feedRate = feedRate,
                            feedMode = activeFeedMode,
                            spindleRpm = spindleRpm,
                            spindleDirection = spindleDir,
                            workPlane = activePlane,
                            compensationMode = activeComp,
                            distanceMm = 0.0,
                            estimatedSeconds = 0.4,
                            note = "Tool Select T$activeTool (G$directToolPathMode)"
                        )
                    )
                }
            }

            // Handle M-Codes & Star Interlocks
            for (m in block.mCodes) {
                when (m) {
                    3 -> {
                        if (cAxisMode) {
                            diagnostics.add(
                                ProgramDiagnostic(
                                    lineNumber = block.lineNumber,
                                    code = "EX1027",
                                    origin = CodeOrigin.STAR_UNIQUE,
                                    severity = DiagnosticSeverity.ALARM,
                                    message = "Alarm EX1027: Putaran spindle M3 dilarang saat C-axis (M8) aktif"
                                )
                            )
                        }
                        spindleDir = SpindleDirection.CW
                    }
                    4 -> {
                        if (cAxisMode) {
                            diagnostics.add(
                                ProgramDiagnostic(
                                    lineNumber = block.lineNumber,
                                    code = "EX1027",
                                    origin = CodeOrigin.STAR_UNIQUE,
                                    severity = DiagnosticSeverity.ALARM,
                                    message = "Alarm EX1027: Putaran spindle M4 dilarang saat C-axis (M8) aktif"
                                )
                            )
                        }
                        spindleDir = SpindleDirection.CCW
                    }
                    5 -> spindleDir = SpindleDirection.STOP
                    6 -> {
                        if (spindleDir != SpindleDirection.STOP) {
                            diagnostics.add(
                                ProgramDiagnostic(
                                    lineNumber = block.lineNumber,
                                    code = "EX1005",
                                    origin = CodeOrigin.STAR_UNIQUE,
                                    severity = DiagnosticSeverity.ALARM,
                                    message = "Alarm EX1005: Spindle clamp M6 membutuhkan M5 (spindle stop) terlebih dahulu"
                                )
                            )
                        }
                    }
                    8 -> cAxisMode = true
                    9 -> cAxisMode = false
                    27 -> {
                        if (path == MachinePath.PATH1 && activeTool != 100) {
                            diagnostics.add(
                                ProgramDiagnostic(
                                    lineNumber = block.lineNumber,
                                    code = "EX1024",
                                    origin = CodeOrigin.STAR_UNIQUE,
                                    severity = DiagnosticSeverity.ALARM,
                                    message = "Alarm EX1024: Deteksi pahat potong M27 (PATH1) hanya valid saat T100 aktif"
                                )
                            )
                        }
                    }
                    36, 37, 56, 57 -> {
                        if (blockSpindleS == null && spindleRpm <= 0) {
                            diagnostics.add(
                                ProgramDiagnostic(
                                    lineNumber = block.lineNumber,
                                    code = "EX1104",
                                    origin = CodeOrigin.STAR_UNIQUE,
                                    severity = DiagnosticSeverity.ALARM,
                                    message = "Alarm EX1104: Perintah power-driven tool M$m membutuhkan nilai putaran S"
                                )
                            )
                        }
                    }
                    82 -> {
                        spindleSyncM82 = true
                        if (spindleRpm > config.maxSubSpindleRpm) {
                            diagnostics.add(
                                ProgramDiagnostic(
                                    lineNumber = block.lineNumber,
                                    code = "EX1133",
                                    origin = CodeOrigin.STAR_UNIQUE,
                                    severity = DiagnosticSeverity.ALARM,
                                    message = "Alarm EX1133: RPM spindle ($spindleRpm) melebihi batas sub-spindle (${config.maxSubSpindleRpm}) saat sinkronisasi M82"
                                )
                            )
                        }
                    }
                    83 -> spindleSyncM82 = false
                    in 200..899, 40, 41, 54, 55, 142, 143 -> {
                        val curWorkZ = curZ + if (path == MachinePath.PATH1) z1WorkShift else z2WorkShift
                        val (ex, ey, ez) = applyToolOffsets(activeTool, activeWearOffset, curX, curY, curWorkZ)
                        segments.add(
                            ToolpathSegment(
                                index = segments.size,
                                lineNumber = block.lineNumber,
                                rawBlock = block.rawLine.trim(),
                                path = path,
                                motionType = MotionType.SYNC_WAIT,
                                startX = ex,
                                startZ = ez,
                                endX = ex,
                                endZ = ez,
                                startY = ey,
                                endY = ey,
                                startC = curC,
                                endC = curC,
                                toolNumber = activeTool,
                                wearOffsetNumber = activeWearOffset,
                                feedRate = feedRate,
                                feedMode = activeFeedMode,
                                spindleRpm = spindleRpm,
                                spindleDirection = spindleDir,
                                workPlane = activePlane,
                                compensationMode = activeComp,
                                distanceMm = 0.0,
                                estimatedSeconds = 0.2,
                                note = Sb20rManualCatalog.describeMCode(m)
                            )
                        )
                    }
                }
            }

            // Handle Non-Motion Modal & Star G-Codes first
            var isDwellBlock = false
            var isRefReturnBlock = false
            var isG266Block = false
            var isG300Block = false
            var isWorkShiftBlock = false

            for (g in block.gCodes) {
                when (g) {
                    0, 1, 2, 3, 32, 34, 90, 92, 94 -> activeMotionG = g
                    4 -> isDwellBlock = true
                    17 -> activePlane = WorkPlane.G17
                    18 -> activePlane = WorkPlane.G18
                    19 -> activePlane = WorkPlane.G19
                    20 -> currentUnit = UnitSystem.INCH
                    21 -> currentUnit = UnitSystem.MM
                    28, 30 -> isRefReturnBlock = true
                    40 -> activeComp = CompensationMode.G40
                    41 -> activeComp = CompensationMode.G41
                    42 -> activeComp = CompensationMode.G42
                    50 -> {
                        // G50 Sxxxx clamps max RPM; G50 X/Z sets work shift
                        val zShift = resolveWord(block, 'Z')
                        if (zShift != null) {
                            if (path == MachinePath.PATH1) z1WorkShift = zShift * unitScale()
                            else z2WorkShift = zShift * unitScale()
                            isWorkShiftBlock = true
                        }
                    }
                    80 -> activeCannedDrillG = 80
                    83, 84, 85, 87, 89 -> activeCannedDrillG = g
                    96 -> cssMode = true
                    97 -> cssMode = false
                    98 -> activeFeedMode = FeedMode.G98
                    99 -> activeFeedMode = FeedMode.G99
                    125 -> {
                        val zVal = resolveWord(block, 'Z')
                        if (zVal != null) {
                            z1WorkShift = 0.0
                            curZ = zVal * unitScale()
                        }
                        isWorkShiftBlock = true
                    }
                    130 -> {
                        z2WorkShift = 0.0
                        isWorkShiftBlock = true
                    }
                    131, 132 -> {
                        val zVal = resolveWord(block, 'Z')
                        if (zVal != null) z2WorkShift = zVal * unitScale()
                        isWorkShiftBlock = true
                    }
                    170, 171, 172 -> directToolPathMode = g
                    266 -> {
                        isG266Block = true
                        resolveWord(block, 'A')?.let { a ->
                            macros[531] = a * unitScale()
                            effectiveBarDia = a * unitScale()
                        }
                        resolveWord(block, 'W')?.let { w ->
                            macros[530] = w * unitScale()
                            effectivePartLen = w * unitScale()
                        }
                        resolveWord(block, 'S')?.let { s -> macros[529] = s }
                        resolveWord(block, 'B')?.let { b -> macros[528] = b * unitScale() }
                        resolveWord(block, 'Z')?.let { z -> macros[525] = z * unitScale() }
                        resolveWord(block, 'X')?.let { x -> macros[524] = x * unitScale() }
                        resolveWord(block, 'F')?.let { f -> macros[522] = f * unitScale() }
                    }
                    300 -> isG300Block = true
                }
            }

            // Skip axis movement on G266/G125/G130/G131/G132 parameter setup blocks
            if (isG266Block || isWorkShiftBlock) continue

            // Handle G04 Dwell
            if (isDwellBlock) {
                val dwellSec = resolveWord(block, 'U')
                    ?: resolveWord(block, 'X')
                    ?: resolveWord(block, 'P')?.let { it / 1000.0 }
                    ?: 0.5
                val curWorkZ = curZ + if (path == MachinePath.PATH1) z1WorkShift else z2WorkShift
                val (ex, ey, ez) = applyToolOffsets(activeTool, activeWearOffset, curX, curY, curWorkZ)
                segments.add(
                    ToolpathSegment(
                        index = segments.size,
                        lineNumber = block.lineNumber,
                        rawBlock = block.rawLine.trim(),
                        path = path,
                        motionType = MotionType.DWELL,
                        startX = ex,
                        startZ = ez,
                        endX = ex,
                        endZ = ez,
                        startY = ey,
                        endY = ey,
                        startC = curC,
                        endC = curC,
                        toolNumber = activeTool,
                        wearOffsetNumber = activeWearOffset,
                        feedRate = feedRate,
                        feedMode = activeFeedMode,
                        spindleRpm = spindleRpm,
                        spindleDirection = spindleDir,
                        workPlane = activePlane,
                        compensationMode = activeComp,
                        distanceMm = 0.0,
                        estimatedSeconds = max(0.05, dwellSec),
                        note = "Dwell G04 (%.2fs)".format(dwellSec)
                    )
                )
                continue
            }

            // Handle Star G300 Automatic Cut-off Cycle (PATH1)
            if (isG300Block) {
                val prevFeed = feedRate
                val cutX = macros[524] ?: -0.8
                val cutFeed = macros[522] ?: 0.04
                val barDia = macros[531] ?: config.barStockDiameterMm
                feedRate = cutFeed
                appendLinearSegment(block, MotionType.RAPID, barDia + 1.5, curY, curZ, curC, "G300 Cut-off Approach")
                appendLinearSegment(block, MotionType.LINEAR, cutX, curY, curZ, curC, "G300 Auto Cut-off Feed")
                appendLinearSegment(block, MotionType.RAPID, barDia + 2.0, curY, curZ, curC, "G300 Cut-off Retract")
                feedRate = prevFeed
                continue
            }

            // Handle G28 / G30 Reference Return
            if (isRefReturnBlock) {
                val uVal = resolveWord(block, 'U')
                val vVal = resolveWord(block, 'V')
                val wVal = resolveWord(block, 'W')
                val refX = if (uVal != null) (if (path == MachinePath.PATH1) 24.0 else 0.0) else curX
                val refY = if (vVal != null) 0.0 else curY
                val refZ = if (wVal != null) 0.0 else curZ
                appendLinearSegment(block, MotionType.RAPID, refX, refY, refZ, curC, "Reference Return G28/G30")
                continue
            }

            // Compute target coordinates from Absolute (X/Y/Z/C) and Incremental (U/V/W/H)
            val xAbs = resolveWord(block, 'X')?.times(unitScale())
            val yAbs = resolveWord(block, 'Y')?.times(unitScale())
            val zAbs = resolveWord(block, 'Z')?.times(unitScale())
            val cAbs = resolveWord(block, 'C')

            val uInc = resolveWord(block, 'U')?.times(unitScale())
            val vInc = resolveWord(block, 'V')?.times(unitScale())
            val wInc = resolveWord(block, 'W')?.times(unitScale())
            val hInc = resolveWord(block, 'H')

            val hasCoordinateWord = xAbs != null || yAbs != null || zAbs != null || cAbs != null ||
                uInc != null || vInc != null || wInc != null || hInc != null

            if (!hasCoordinateWord) continue

            val targetX = (xAbs ?: curX) + (uInc ?: 0.0)
            val targetY = (yAbs ?: curY) + (vInc ?: 0.0)
            val targetZ = (zAbs ?: curZ) + (wInc ?: 0.0)
            val targetC = (cAbs ?: curC) + (hInc ?: 0.0)

            // Expand Canned Drilling Cycle (G83/G84/G85)
            if (activeCannedDrillG in setOf(83, 84, 85)) {
                val startZ = curZ
                val rRetract = resolveWord(block, 'R')?.times(unitScale()) ?: startZ
                val qPeck = resolveWord(block, 'Q')?.times(unitScale())?.let { if (it > 0.05) it else it / 1000.0 }
                appendLinearSegment(block, MotionType.RAPID, targetX, targetY, rRetract, targetC, "G$activeCannedDrillG R-Point")
                if (activeCannedDrillG == 83 && qPeck != null && qPeck > 0.1 && targetZ > rRetract) {
                    var depth = rRetract
                    while (depth < targetZ - 1e-4) {
                        depth = min(targetZ, depth + qPeck)
                        appendLinearSegment(block, MotionType.LINEAR, targetX, targetY, depth, targetC, "G83 Peck Z=%.2f".format(depth))
                        appendLinearSegment(block, MotionType.RAPID, targetX, targetY, rRetract, targetC, "G83 Chip Break")
                    }
                } else {
                    appendLinearSegment(block, MotionType.LINEAR, targetX, targetY, targetZ, targetC, "G$activeCannedDrillG Feed")
                    appendLinearSegment(block, MotionType.RAPID, targetX, targetY, startZ, targetC, "G$activeCannedDrillG Return")
                }
                continue
            }

            // Expand FANUC Type A Canned Cycles (G90 OD Turning, G92 Threading, G94 Facing)
            when (activeMotionG) {
                90 -> {
                    val startX = curX
                    val startZ = curZ
                    appendLinearSegment(block, MotionType.RAPID, targetX, targetY, startZ, targetC, "G90 Turning Depth")
                    appendLinearSegment(block, MotionType.LINEAR, targetX, targetY, targetZ, targetC, "G90 Turning Cut")
                    appendLinearSegment(block, MotionType.LINEAR, startX, targetY, targetZ, targetC, "G90 Turning Retract X")
                    appendLinearSegment(block, MotionType.RAPID, startX, targetY, startZ, targetC, "G90 Turning Return")
                }
                92 -> {
                    val startX = curX
                    val startZ = curZ
                    appendLinearSegment(block, MotionType.RAPID, targetX, targetY, startZ, targetC, "G92 Thread Infeed")
                    appendLinearSegment(block, MotionType.LINEAR, targetX, targetY, targetZ, targetC, "G92 Thread Pass")
                    appendLinearSegment(block, MotionType.RAPID, startX, targetY, targetZ, targetC, "G92 Thread Pullout")
                    appendLinearSegment(block, MotionType.RAPID, startX, targetY, startZ, targetC, "G92 Thread Return")
                }
                94 -> {
                    val startX = curX
                    val startZ = curZ
                    appendLinearSegment(block, MotionType.RAPID, startX, targetY, targetZ, targetC, "G94 Face Depth")
                    appendLinearSegment(block, MotionType.LINEAR, targetX, targetY, targetZ, targetC, "G94 Face Cut")
                    appendLinearSegment(block, MotionType.LINEAR, targetX, targetY, startZ, targetC, "G94 Face Retract")
                    appendLinearSegment(block, MotionType.RAPID, startX, targetY, startZ, targetC, "G94 Face Return")
                }
                0 -> appendLinearSegment(block, MotionType.RAPID, targetX, targetY, targetZ, targetC)
                1, 32, 34 -> appendLinearSegment(block, MotionType.LINEAR, targetX, targetY, targetZ, targetC)
                2 -> appendArcSegment(
                    block = block,
                    isClockwise = true,
                    toX = targetX,
                    toY = targetY,
                    toZ = targetZ,
                    toC = targetC,
                    rParam = resolveWord(block, 'R')?.times(unitScale()),
                    iParam = resolveWord(block, 'I')?.times(unitScale()),
                    kParam = resolveWord(block, 'K')?.times(unitScale())
                )
                3 -> appendArcSegment(
                    block = block,
                    isClockwise = false,
                    toX = targetX,
                    toY = targetY,
                    toZ = targetZ,
                    toC = targetC,
                    rParam = resolveWord(block, 'R')?.times(unitScale()),
                    iParam = resolveWord(block, 'I')?.times(unitScale()),
                    kParam = resolveWord(block, 'K')?.times(unitScale())
                )
                else -> appendLinearSegment(block, MotionType.LINEAR, targetX, targetY, targetZ, targetC)
            }
        }

        return ToolpathBuildOutput(
            segments = segments,
            diagnostics = diagnostics,
            usedTools = usedTools.toList(),
            toolChangeCount = toolChangeCount,
            effectiveBarDiameterMm = effectiveBarDia,
            effectivePartLengthMm = effectivePartLen
        )
    }
}
