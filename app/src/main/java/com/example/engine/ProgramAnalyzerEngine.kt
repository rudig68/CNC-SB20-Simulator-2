package com.example.engine

import com.example.domain.model.MachineConfig
import com.example.domain.model.MachinePath
import com.example.domain.model.MaterialOperationType
import com.example.domain.model.MaterialProfile
import com.example.domain.model.MotionType
import com.example.domain.model.ParsedBlock
import com.example.domain.model.ProgramAnalysisReport
import com.example.domain.model.ToolDefinition
import com.example.domain.model.ToolpathSegment
import com.example.domain.model.UnitSystem
import kotlin.math.max
import kotlin.math.min

data class SimulationBuildResult(
    val path: MachinePath,
    val parsedBlocks: List<ParsedBlock>,
    val segments: List<ToolpathSegment>,
    val report: ProgramAnalysisReport,
    val finalMaterialProfile: MaterialProfile,
    val effectiveBarDiameterMm: Double,
    val effectivePartLengthMm: Double
)

/**
 * Orchestrates GCodeParserEngine -> CoordinateAndToolpathEngine -> MaterialRemovalEngine
 * to produce a complete, verified ProgramAnalysisReport and ready-to-render 2D toolpath.
 */
class ProgramAnalyzerEngine(
    private val parser: GCodeParserEngine = GCodeParserEngine(),
    private val coordinateEngine: CoordinateAndToolpathEngine = CoordinateAndToolpathEngine(),
    private val materialEngine: MaterialRemovalEngine = MaterialRemovalEngine()
) {

    fun analyzeAndBuild(
        programText: String,
        path: MachinePath,
        config: MachineConfig,
        tools: List<ToolDefinition>,
        unitSystem: UnitSystem = UnitSystem.MM,
        skipBlockSkipLines: Boolean = false
    ): SimulationBuildResult {
        val parsedBlocks = parser.parse(programText)
        val nonEmptyBlocks = parsedBlocks.filter { !it.isEmpty }

        val toolpathOutput = coordinateEngine.generateToolpath(
            blocks = parsedBlocks,
            path = path,
            config = config,
            tools = tools,
            defaultUnit = unitSystem,
            skipBlockSkipLines = skipBlockSkipLines
        )

        val materialOutput = materialEngine.evaluateMaterial(
            segments = toolpathOutput.segments,
            tools = tools,
            barDiameterMm = toolpathOutput.effectiveBarDiameterMm,
            barLengthMm = max(config.barStockLengthMm, toolpathOutput.effectivePartLengthMm + 4.0),
            upToSegmentIndex = toolpathOutput.segments.lastIndex,
            segmentProgress = 1.0f,
            detectCollisions = true
        )

        val collisionLineSet = materialOutput.rapidCollisions.map { it.lineNumber }.toSet()
        val annotatedSegments = toolpathOutput.segments.map { seg ->
            if (seg.lineNumber in collisionLineSet && !seg.hasAlarm) {
                seg.copy(hasAlarm = true, alarmCode = "COLLISION")
            } else seg
        }

        val allDiagnostics = (toolpathOutput.diagnostics + materialOutput.rapidCollisions)
            .sortedBy { it.lineNumber }

        var g00Count = 0
        var g01Count = 0
        var g02Count = 0
        var g03Count = 0
        var rapidDist = 0.0
        var cutDist = 0.0
        var totalTime = 0.0
        var minX = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var minZ = Double.POSITIVE_INFINITY
        var maxZ = Double.NEGATIVE_INFINITY
        var hasNon2D = false

        for (seg in annotatedSegments) {
            when (seg.motionType) {
                MotionType.RAPID -> {
                    g00Count++
                    rapidDist += seg.distanceMm
                }
                MotionType.LINEAR -> {
                    g01Count++
                    cutDist += seg.distanceMm
                }
                MotionType.ARC_CW -> {
                    g02Count++
                    cutDist += seg.distanceMm
                }
                MotionType.ARC_CCW -> {
                    g03Count++
                    cutDist += seg.distanceMm
                }
                else -> Unit
            }
            if (seg.materialOperation == MaterialOperationType.UNSUPPORTED_NON_2D) {
                hasNon2D = true
            }
            totalTime += seg.estimatedSeconds
            minX = min(minX, min(seg.startX, seg.endX))
            maxX = max(maxX, max(seg.startX, seg.endX))
            minZ = min(minZ, min(seg.startZ, seg.endZ))
            maxZ = max(maxZ, max(seg.startZ, seg.endZ))
        }

        if (minX.isInfinite()) {
            minX = 0.0; maxX = 0.0; minZ = 0.0; maxZ = 0.0
        }

        val unknownCodes = parsedBlocks.flatMap { it.unknownCodes }.distinct()

        val report = ProgramAnalysisReport(
            path = path,
            totalLines = parsedBlocks.size,
            totalBlocks = nonEmptyBlocks.size,
            g00Count = g00Count,
            g01Count = g01Count,
            g02Count = g02Count,
            g03Count = g03Count,
            rapidDistanceMm = rapidDist,
            cuttingDistanceMm = cutDist,
            toolChangeCount = toolpathOutput.toolChangeCount,
            usedTools = toolpathOutput.usedTools,
            estimatedCycleSeconds = totalTime,
            minX = minX,
            maxX = maxX,
            minZ = minZ,
            maxZ = maxZ,
            unknownCodes = unknownCodes,
            diagnostics = allDiagnostics,
            hasNon2DOperations = hasNon2D
        )

        return SimulationBuildResult(
            path = path,
            parsedBlocks = parsedBlocks,
            segments = annotatedSegments,
            report = report,
            finalMaterialProfile = materialOutput.profile,
            effectiveBarDiameterMm = toolpathOutput.effectiveBarDiameterMm,
            effectivePartLengthMm = toolpathOutput.effectivePartLengthMm
        )
    }
}
