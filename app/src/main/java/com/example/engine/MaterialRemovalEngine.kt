package com.example.engine

import com.example.domain.model.CodeOrigin
import com.example.domain.model.DiagnosticSeverity
import com.example.domain.model.MaterialOperationType
import com.example.domain.model.MaterialProfile
import com.example.domain.model.MotionType
import com.example.domain.model.ProgramDiagnostic
import com.example.domain.model.ToolDefinition
import com.example.domain.model.ToolpathSegment
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

data class MaterialSimulationOutput(
    val profile: MaterialProfile,
    val rapidCollisions: List<ProgramDiagnostic>
)

/**
 * Modular 2D Material Removal Engine for cylindrical Swiss lathe bar stock in the Z-X plane.
 *
 * Supported verified 2D processes:
 * - OD Turning & Profiling (G01 / G02 / G03 / G90)
 * - Grooving (T400-style plunge slot)
 * - Parting / Cut-off (T100 / G300)
 * - Center / Front Drilling (T1100 / T1200 / G83)
 * - Internal Boring (T1400 / T2300)
 *
 * Non-2D processes (Cross Drilling/Milling Y/C, Polygon, Sub-Spindle Transfer) are never faked;
 * instead the profile explicitly records an informative activeNon2DNotice.
 */
class MaterialRemovalEngine {

    fun createInitialStock(
        barDiameterMm: Double,
        barLengthMm: Double,
        zStepMm: Double = 0.25
    ): MaterialProfile {
        val safeDia = barDiameterMm.coerceIn(1.0, 25.0)
        val safeLen = barLengthMm.coerceIn(5.0, 220.0)
        val count = max(20, ceil(safeLen / zStepMm).toInt() + 1)
        val radius = (safeDia / 2.0).toFloat()
        return MaterialProfile(
            stockDiameterMm = safeDia,
            stockLengthMm = safeLen,
            zMinMm = 0.0,
            zStepMm = zStepMm,
            outerRadii = FloatArray(count) { radius },
            innerRadii = FloatArray(count) { 0f },
            partedAtZ = null,
            activeNon2DNotice = null
        )
    }

    /**
     * Evaluates material state up to [upToSegmentIndex] (inclusive, with [segmentProgress] in 0..1)
     * and optionally records rapid-in-stock collision diagnostics.
     */
    fun evaluateMaterial(
        segments: List<ToolpathSegment>,
        tools: List<ToolDefinition>,
        barDiameterMm: Double,
        barLengthMm: Double,
        upToSegmentIndex: Int = segments.lastIndex,
        segmentProgress: Float = 1.0f,
        detectCollisions: Boolean = false
    ): MaterialSimulationOutput {
        val initial = createInitialStock(barDiameterMm, barLengthMm)
        if (segments.isEmpty() || upToSegmentIndex < 0) {
            return MaterialSimulationOutput(initial, emptyList())
        }

        val outer = initial.outerRadii.copyOf()
        val inner = initial.innerRadii.copyOf()
        val zStep = initial.zStepMm
        val maxIdx = outer.lastIndex
        val toolMap = tools.associateBy { it.toolNumber }
        val collisions = mutableListOf<ProgramDiagnostic>()

        var partedAtZ: Double? = null
        var non2DNotice: String? = null

        val lastIdx = min(upToSegmentIndex, segments.lastIndex)

        fun zToIndex(z: Double): Int = floor(z / zStep).toInt().coerceIn(0, maxIdx)

        fun carveOdLine(z0: Double, r0: Double, z1: Double, r1: Double, halfWidth: Double) {
            val minZ = min(z0, z1) - halfWidth
            val maxZ = max(z0, z1) + halfWidth
            if (maxZ < 0.0 || minZ > barLengthMm) return
            val iStart = zToIndex(max(0.0, minZ))
            val iEnd = zToIndex(min(barLengthMm, maxZ))
            val dz = z1 - z0
            for (i in iStart..iEnd) {
                val z = i * zStep
                val t = if (abs(dz) < 1e-5) 1.0 else ((z - z0) / dz).coerceIn(0.0, 1.0)
                val targetR = max(0.0, r0 + (r1 - r0) * t).toFloat()
                if (targetR < outer[i]) {
                    outer[i] = targetR
                }
            }
        }

        fun carveInternalLine(z0: Double, r0: Double, z1: Double, r1: Double) {
            val minZ = min(z0, z1)
            val maxZ = max(z0, z1)
            if (maxZ < 0.0 || minZ > barLengthMm) return
            val iStart = zToIndex(max(0.0, minZ))
            val iEnd = zToIndex(min(barLengthMm, maxZ))
            val dz = z1 - z0
            for (i in iStart..iEnd) {
                val z = i * zStep
                val t = if (abs(dz) < 1e-5) 1.0 else ((z - z0) / dz).coerceIn(0.0, 1.0)
                val boreR = max(0.0, r0 + (r1 - r0) * t).toFloat()
                val clamped = min(boreR, outer[i])
                if (clamped > inner[i]) {
                    inner[i] = clamped
                }
            }
        }

        for (idx in 0..lastIdx) {
            val seg = segments[idx]
            val progress = if (idx == lastIdx) segmentProgress.coerceIn(0f, 1f).toDouble() else 1.0
            if (progress <= 0.0) continue

            val tool = toolMap[seg.toolNumber]
            val endZ = seg.startZ + (seg.endZ - seg.startZ) * progress
            val endX = seg.startX + (seg.endX - seg.startX) * progress

            // Geometry-based collision check: Rapid (G00) plunging into solid unmachined stock
            // Pure outward radial retracts (increasing |X| at constant Z) move away from the workpiece and are safe.
            val isOutwardRadialRetract = abs(seg.endZ - seg.startZ) < 0.05 && abs(seg.endX) > abs(seg.startX)
            if (detectCollisions && seg.motionType == MotionType.RAPID && seg.distanceMm > 0.2 && !isOutwardRadialRetract) {
                val sampleSteps = max(4, (seg.distanceMm / 1.0).toInt().coerceAtMost(40))
                var collided = false
                for (s in 1..sampleSteps) {
                    val frac = s.toDouble() / sampleSteps
                    val pz = seg.startZ + (seg.endZ - seg.startZ) * frac
                    val pr = abs(seg.startX + (seg.endX - seg.startX) * frac) / 2.0
                    if (pz in 0.2..(barLengthMm - 0.2)) {
                        val bin = zToIndex(pz)
                        // Check if rapid enters solid wall (between inner bore and outer surface minus 0.15mm tolerance)
                        if (pr < outer[bin] - 0.15 && pr > inner[bin] + 0.15 && tool?.type != com.example.domain.model.ToolType.DRILL) {
                            collided = true
                            break
                        }
                    }
                }
                if (collided) {
                    collisions.add(
                        ProgramDiagnostic(
                            lineNumber = seg.lineNumber,
                            code = "COLLISION",
                            origin = CodeOrigin.STAR_UNIQUE,
                            severity = DiagnosticSeverity.ALARM,
                            message = "Potensi tabrakan G00 Rapid masuk ke material solid (T${seg.toolNumber} menuju X%.2f Z%.2f)".format(seg.endX, seg.endZ)
                        )
                    )
                }
            }

            when (seg.materialOperation) {
                MaterialOperationType.OD_TURNING -> {
                    if (seg.arcPoints.size >= 2) {
                        val maxPt = max(1, (seg.arcPoints.lastIndex * progress).toInt())
                        for (p in 0 until maxPt) {
                            val (zA, xA) = seg.arcPoints[p]
                            val (zB, xB) = seg.arcPoints[p + 1]
                            carveOdLine(zA, abs(xA) / 2.0, zB, abs(xB) / 2.0, 0.15)
                        }
                    } else {
                        carveOdLine(seg.startZ, abs(seg.startX) / 2.0, endZ, abs(endX) / 2.0, 0.15)
                    }
                }
                MaterialOperationType.GROOVING -> {
                    val halfW = (tool?.cutWidthMm ?: 1.5) / 2.0
                    carveOdLine(seg.startZ, abs(seg.startX) / 2.0, endZ, abs(endX) / 2.0, halfW)
                }
                MaterialOperationType.PARTING -> {
                    val halfW = (tool?.cutWidthMm ?: 2.0) / 2.0
                    val minR = min(abs(seg.startX), abs(endX)) / 2.0
                    carveOdLine(seg.startZ, abs(seg.startX) / 2.0, endZ, max(0.0, endX) / 2.0, halfW)
                    if (endX <= 0.15 && endZ in 0.0..barLengthMm) {
                        partedAtZ = endZ
                        // Clear tiny sliver at cut-off plane
                        val iStart = zToIndex(max(0.0, endZ - halfW))
                        val iEnd = zToIndex(min(barLengthMm, endZ + halfW))
                        for (i in iStart..iEnd) {
                            outer[i] = 0f
                            inner[i] = 0f
                        }
                    } else if (minR < outer[zToIndex(endZ)]) {
                        carveOdLine(endZ, minR, endZ, minR, halfW)
                    }
                }
                MaterialOperationType.DRILLING -> {
                    val drillRadius = (tool?.cutWidthMm ?: 3.0) / 2.0
                    if (endZ > 0.0) {
                        val startD = max(0.0, min(seg.startZ, endZ))
                        val endD = max(seg.startZ, endZ)
                        carveInternalLine(startD, drillRadius, endD, drillRadius)
                    }
                }
                MaterialOperationType.BORING -> {
                    carveInternalLine(seg.startZ, abs(seg.startX) / 2.0, endZ, abs(endX) / 2.0)
                }
                MaterialOperationType.UNSUPPORTED_NON_2D -> {
                    non2DNotice = "Proses Non-2D terdeteksi pada baris ${seg.lineNumber} (T${seg.toolNumber}): visualisasi pemotongan 3D/C-axis/Sub-Transfer tidak disimulasikan pada profil 2D."
                }
                MaterialOperationType.NONE -> Unit
            }
        }

        val profile = initial.copy(
            outerRadii = outer,
            innerRadii = inner,
            partedAtZ = partedAtZ,
            activeNon2DNotice = non2DNotice
        )
        return MaterialSimulationOutput(profile, collisions)
    }
}
