package com.example.ui.simulator

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.data.local.StudioPreferences
import com.example.domain.model.MachineConfig
import com.example.domain.model.MachinePath
import com.example.domain.model.MaterialProfile
import com.example.domain.model.MotionType
import com.example.domain.model.SimulationSnapshot
import com.example.domain.model.ToolDefinition
import com.example.domain.model.ToolType
import com.example.domain.model.ToolpathSegment
import com.example.ui.theme.CncBackground
import com.example.ui.theme.CncBlueG01
import com.example.ui.theme.CncBluePrimary
import com.example.ui.theme.CncBorderBright
import com.example.ui.theme.CncCenterline
import com.example.ui.theme.CncGreenNormal
import com.example.ui.theme.CncGridMajor
import com.example.ui.theme.CncGridMinor
import com.example.ui.theme.CncMaterialGray
import com.example.ui.theme.CncMaterialHatch
import com.example.ui.theme.CncMaterialLight
import com.example.ui.theme.CncOrangeActive
import com.example.ui.theme.CncPanelElevated
import com.example.ui.theme.CncRedAlarm
import com.example.ui.theme.CncYellowArc
import com.example.ui.theme.ToolComparePalette
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

data class CanvasViewport(
    val zoomPxPerMm: Float = 16f,
    val centerWorldZ: Float = 16f,
    val centerWorldXRadius: Float = 2f
) {
    fun zoomBy(factor: Float): CanvasViewport =
        copy(zoomPxPerMm = (zoomPxPerMm * factor).coerceIn(3f, 160f))

    fun panByPixels(dxPx: Float, dyPx: Float): CanvasViewport =
        copy(
            centerWorldZ = centerWorldZ - dxPx / zoomPxPerMm,
            centerWorldXRadius = centerWorldXRadius + dyPx / zoomPxPerMm
        )

    companion object {
        fun fitToBounds(
            canvasWidthPx: Float,
            canvasHeightPx: Float,
            segments: List<ToolpathSegment>,
            barDiameterMm: Double,
            barLengthMm: Double
        ): CanvasViewport {
            if (canvasWidthPx <= 10f || canvasHeightPx <= 10f) return CanvasViewport()
            var minZ = -4.0
            var maxZ = max(barLengthMm + 4.0, 32.0)
            var minR = -(barDiameterMm / 2.0) - 4.0
            var maxR = (barDiameterMm / 2.0) + 6.0

            for (seg in segments) {
                minZ = min(minZ, min(seg.startZ, seg.endZ) - 3.0)
                maxZ = max(maxZ, max(seg.startZ, seg.endZ) + 3.0)
                maxR = max(maxR, max(abs(seg.startX), abs(seg.endX)) / 2.0 + 4.0)
                minR = min(minR, -(barDiameterMm / 2.0) - 3.0)
            }

            val spanZ = max(12.0, maxZ - minZ)
            val spanR = max(12.0, maxR - minR)
            val zoomZ = (canvasWidthPx * 0.84) / spanZ
            val zoomR = (canvasHeightPx * 0.78) / spanR
            val zoom = min(zoomZ, zoomR).toFloat().coerceIn(3f, 120f)
            return CanvasViewport(
                zoomPxPerMm = zoom,
                centerWorldZ = ((minZ + maxZ) / 2.0).toFloat(),
                centerWorldXRadius = ((minR + maxR) / 2.0).toFloat()
            )
        }
    }
}

@Composable
fun Toolpath2DCanvas(
    segments: List<ToolpathSegment>,
    materialProfile: MaterialProfile?,
    simulation: SimulationSnapshot,
    activePath: MachinePath,
    config: MachineConfig,
    tools: List<ToolDefinition>,
    preferences: StudioPreferences,
    compareModeEnabled: Boolean,
    highlightActiveToolOnly: Boolean,
    viewport: CanvasViewport,
    onViewportChange: (CanvasViewport) -> Unit,
    onCanvasSizeMeasured: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val toolMap = remember(tools) { tools.associateBy { it.toolNumber } }
    val comparedToolNumbers = remember(tools) { tools.filter { it.isCompared }.map { it.toolNumber }.toSet() }
    val axisLabelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 26f
            typeface = Typeface.MONOSPACE
        }
    }
    val badgePaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#38BDF8")
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .background(CncBackground)
            .testTag("simulator_2d_canvas")
            .semantics {
                contentDescription = "Kanvas simulasi 2D STAR SB-20R ${activePath.label}"
            }
            .pointerInput(viewport) {
                detectTransformGestures { _, pan, zoom, _ ->
                    var next = viewport
                    if (zoom != 1f) next = next.zoomBy(zoom)
                    if (pan != Offset.Zero) next = next.panByPixels(pan.x, pan.y)
                    onViewportChange(next)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            onCanvasSizeMeasured(size.width, size.height)

            val zScale = viewport.zoomPxPerMm
            val halfW = size.width / 2f
            val halfH = size.height / 2f

            fun worldToScreen(zMm: Double, xRadiusMm: Double): Offset {
                val sx = halfW + ((zMm - viewport.centerWorldZ) * zScale).toFloat()
                val sy = halfH - ((xRadiusMm - viewport.centerWorldXRadius) * zScale).toFloat()
                return Offset(sx, sy)
            }

            // 1. Coordinate Grid & Scale Rulers
            if (preferences.showGrid) {
                drawCoordinateGrid(
                    viewport = viewport,
                    gridStepMm = preferences.gridSpacingMm.coerceAtLeast(1.0),
                    unitSystem = preferences.unitSystem,
                    diameterMode = preferences.displayDiameterMode,
                    worldToScreen = ::worldToScreen,
                    labelPaint = axisLabelPaint
                )
            }

            // 2. Third Soft OT Prohibition Zone (PATH2: X2 > 1.0 & Z2 > 50.0)
            if (activePath == MachinePath.PATH2 && preferences.showSoftOtZones) {
                val topLeft = worldToScreen(50.0, 260.0)
                val bottomRight = worldToScreen(215.0, 0.5)
                val rectW = max(0f, bottomRight.x - topLeft.x)
                val rectH = max(0f, bottomRight.y - topLeft.y)
                if (rectW > 2f && rectH > 2f) {
                    drawRect(
                        color = CncRedAlarm.copy(alpha = 0.10f),
                        topLeft = topLeft,
                        size = Size(rectW, rectH)
                    )
                    drawRect(
                        color = CncRedAlarm.copy(alpha = 0.5f),
                        topLeft = topLeft,
                        size = Size(rectW, rectH),
                        style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
                    )
                }
            }

            // 3. Guide Bush / Main Chuck or Sub-Spindle Visual Fixture Block
            drawSpindleFixture(
                activePath = activePath,
                isGuideBush = config.isGuideBush,
                barDiameterMm = materialProfile?.stockDiameterMm ?: config.barStockDiameterMm,
                worldToScreen = ::worldToScreen,
                badgePaint = badgePaint
            )

            // 4. 2D Dynamic Bar Stock / Material Cross-Section
            if (preferences.showMaterial && materialProfile != null) {
                drawMaterialProfile(
                    profile = materialProfile,
                    worldToScreen = ::worldToScreen
                )
            }

            // 5. Spindle Centerline (X = 0) & Z0 Work Face Datum Line
            val centerLeft = worldToScreen(-500.0, 0.0)
            val centerRight = worldToScreen(500.0, 0.0)
            drawLine(
                color = CncCenterline.copy(alpha = 0.7f),
                start = Offset(0f, centerLeft.y),
                end = Offset(size.width, centerRight.y),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 8f, 4f, 8f))
            )

            val z0Top = worldToScreen(0.0, 300.0)
            drawLine(
                color = CncBluePrimary.copy(alpha = 0.35f),
                start = Offset(z0Top.x, 0f),
                end = Offset(z0Top.x, size.height),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )

            // 6. Toolpath Segments (G00 Green, G01 Blue, G02/G03 Yellow, Alarm Red, or Compare Mode colors)
            if (preferences.showToolpath && segments.isNotEmpty()) {
                val activeIdx = simulation.currentSegmentIndex
                val activeToolNo = simulation.activeToolNumber

                segments.forEachIndexed { idx, seg ->
                    val toolDef = toolMap[seg.toolNumber]
                    val visibleByTool = toolDef?.isVisible ?: true
                    if (!visibleByTool) return@forEachIndexed
                    if (highlightActiveToolOnly && seg.toolNumber != activeToolNo) return@forEachIndexed
                    if (seg.motionType == MotionType.TOOL_CHANGE || seg.motionType == MotionType.DWELL || seg.motionType == MotionType.SYNC_WAIT) {
                        return@forEachIndexed
                    }

                    val isExecuted = activeIdx < 0 || idx <= activeIdx
                    val isComparedTool = seg.toolNumber in comparedToolNumbers
                    val baseColor = when {
                        seg.hasAlarm -> CncRedAlarm
                        compareModeEnabled && comparedToolNumbers.isNotEmpty() -> {
                            val cIdx = (toolDef?.colorIndex ?: (seg.toolNumber / 100)) % ToolComparePalette.size
                            ToolComparePalette[abs(cIdx)]
                        }
                        seg.motionType == MotionType.RAPID -> CncGreenNormal
                        seg.motionType == MotionType.ARC_CW || seg.motionType == MotionType.ARC_CCW -> CncYellowArc
                        else -> CncBlueG01
                    }

                    val alpha = when {
                        seg.hasAlarm -> 1.0f
                        compareModeEnabled && comparedToolNumbers.isNotEmpty() && !isComparedTool -> 0.16f
                        !isExecuted -> 0.25f
                        else -> 0.95f
                    }

                    val strokeW = when {
                        seg.hasAlarm -> 4.5f
                        idx == activeIdx -> 4.2f
                        compareModeEnabled && isComparedTool -> 3.6f
                        seg.motionType == MotionType.RAPID -> 2.0f
                        else -> 2.8f
                    }

                    val dashEffect = if (seg.motionType == MotionType.RAPID) {
                        PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
                    } else null

                    if (seg.arcPoints.size >= 2) {
                        val arcPath = Path()
                        val maxPoint = if (idx == activeIdx && activeIdx >= 0) {
                            max(1, (seg.arcPoints.lastIndex * simulation.segmentProgress).toInt())
                        } else {
                            seg.arcPoints.lastIndex
                        }
                        seg.arcPoints.forEachIndexed { pIdx, (pz, pxDiam) ->
                            if (pIdx <= maxPoint) {
                                val pt = worldToScreen(pz, pxDiam / 2.0)
                                if (pIdx == 0) arcPath.moveTo(pt.x, pt.y) else arcPath.lineTo(pt.x, pt.y)
                            }
                        }
                        drawPath(
                            path = arcPath,
                            color = baseColor.copy(alpha = alpha),
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    } else {
                        val frac = if (idx == activeIdx && activeIdx >= 0) simulation.segmentProgress.toDouble() else 1.0
                        val pStart = worldToScreen(seg.startZ, seg.startX / 2.0)
                        val endZ = seg.startZ + (seg.endZ - seg.startZ) * frac
                        val endX = seg.startX + (seg.endX - seg.startX) * frac
                        val pEnd = worldToScreen(endZ, endX / 2.0)
                        drawLine(
                            color = baseColor.copy(alpha = alpha),
                            start = pStart,
                            end = pEnd,
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                            pathEffect = dashEffect
                        )
                        // Subtle direction arrow at midpoint on long cutting segments
                        if (preferences.showDirectionArrows && isExecuted && seg.distanceMm > 2.5 &&
                            (pEnd - pStart).getDistance() > 28f
                        ) {
                            drawDirectionChevron(pStart, pEnd, baseColor.copy(alpha = alpha * 0.85f))
                        }
                    }

                    // Alarm marker diamond
                    if (seg.hasAlarm) {
                        val ep = worldToScreen(seg.endZ, seg.endX / 2.0)
                        drawCircle(color = CncRedAlarm.copy(alpha = 0.25f), radius = 14f, center = ep)
                        drawCircle(color = CncRedAlarm, radius = 6f, center = ep)
                    }
                }

                // 7. Start & End Point Markers
                val firstMove = segments.firstOrNull {
                    it.motionType != MotionType.TOOL_CHANGE && it.motionType != MotionType.SYNC_WAIT
                }
                val lastMove = segments.lastOrNull {
                    it.motionType != MotionType.TOOL_CHANGE && it.motionType != MotionType.SYNC_WAIT
                }
                if (firstMove != null) {
                    val sp = worldToScreen(firstMove.startZ, firstMove.startX / 2.0)
                    drawCircle(color = CncGreenNormal, radius = 7f, center = sp)
                    drawCircle(color = CncBackground, radius = 3f, center = sp)
                }
                if (lastMove != null) {
                    val ep = worldToScreen(lastMove.endZ, lastMove.endX / 2.0)
                    drawRect(
                        color = CncBluePrimary,
                        topLeft = Offset(ep.x - 6f, ep.y - 6f),
                        size = Size(12f, 12f)
                    )
                }
            }

            // 8. Active Tool Position & Geometry Silhouette (Orange #FF8A2B)
            val toolX = simulation.currentPosition.xFor(activePath)
            val toolZ = simulation.currentPosition.zFor(activePath)
            val toolPos = worldToScreen(toolZ, toolX / 2.0)
            val activeToolDef = toolMap[simulation.activeToolNumber]
            drawActiveToolIndicator(
                tip = toolPos,
                toolType = activeToolDef?.type ?: ToolType.OD_TURNING,
                toolCode = activeToolDef?.formattedCode ?: "T${simulation.activeToolNumber}",
                badgePaint = badgePaint
            )

            // 9. Axis Legend & Coordinate Scale Bar (Bottom-Right)
            drawScaleIndicator(
                zoomPxPerMm = zScale,
                unitSystem = preferences.unitSystem,
                labelPaint = axisLabelPaint
            )
        }
    }
}

private fun DrawScope.drawCoordinateGrid(
    viewport: CanvasViewport,
    gridStepMm: Double,
    unitSystem: com.example.domain.model.UnitSystem,
    diameterMode: Boolean,
    worldToScreen: (Double, Double) -> Offset,
    labelPaint: Paint
) {
    // Choose readable adaptive step based on zoom
    val minPxPerLine = 42f
    var step = gridStepMm
    while (step * viewport.zoomPxPerMm < minPxPerLine) step *= 2.0
    while (step * viewport.zoomPxPerMm > minPxPerLine * 3.5 && step > 0.5) step /= 2.0

    val halfWorldZ = (size.width / 2f) / viewport.zoomPxPerMm
    val halfWorldR = (size.height / 2f) / viewport.zoomPxPerMm

    val zStart = floor((viewport.centerWorldZ - halfWorldZ) / step) * step
    val zEnd = ceil((viewport.centerWorldZ + halfWorldZ) / step) * step
    val rStart = floor((viewport.centerWorldXRadius - halfWorldR) / step) * step
    val rEnd = ceil((viewport.centerWorldXRadius + halfWorldR) / step) * step

    var z = zStart
    while (z <= zEnd + 0.001) {
        val sx = worldToScreen(z, 0.0).x
        val isMajor = abs(z % (step * 2.0)) < 0.01 || abs(z) < 0.01
        drawLine(
            color = if (isMajor) CncGridMajor else CncGridMinor,
            start = Offset(sx, 0f),
            end = Offset(sx, size.height),
            strokeWidth = if (isMajor) 1.4f else 0.8f
        )
        if (sx in 40f..(size.width - 24f)) {
            val valDisplay = unitSystem.fromMm(z)
            val txt = "Z${"%.1f".format(valDisplay).removeSuffix(".0")}"
            drawContext.canvas.nativeCanvas.drawText(txt, sx + 4f, size.height - 12f, labelPaint)
        }
        z += step
    }

    var r = rStart
    while (r <= rEnd + 0.001) {
        val sy = worldToScreen(0.0, r).y
        val isMajor = abs(r % (step * 2.0)) < 0.01 || abs(r) < 0.01
        drawLine(
            color = if (isMajor) CncGridMajor else CncGridMinor,
            start = Offset(0f, sy),
            end = Offset(size.width, sy),
            strokeWidth = if (isMajor) 1.4f else 0.8f
        )
        if (sy in 28f..(size.height - 32f) && abs(r) > 0.01) {
            val rawX = if (diameterMode) r * 2.0 else r
            val valDisplay = unitSystem.fromMm(rawX)
            val prefix = if (diameterMode) "Ø" else "R"
            val txt = "$prefix${"%.1f".format(abs(valDisplay)).removeSuffix(".0")}"
            drawContext.canvas.nativeCanvas.drawText(txt, 10f, sy - 5f, labelPaint)
        }
        r += step
    }
}

private fun DrawScope.drawSpindleFixture(
    activePath: MachinePath,
    isGuideBush: Boolean,
    barDiameterMm: Double,
    worldToScreen: (Double, Double) -> Offset,
    badgePaint: Paint
) {
    val halfDia = barDiameterMm / 2.0
    if (activePath == MachinePath.PATH1) {
        // Draw Guide Bush / Main Spindle nose to the left of Z = 0
        val topLeft = worldToScreen(-8.0, halfDia + 5.0)
        val bottomRight = worldToScreen(0.0, -(halfDia + 5.0))
        val w = max(12f, bottomRight.x - topLeft.x)
        val h = max(24f, bottomRight.y - topLeft.y)
        drawRect(
            color = CncPanelElevated.copy(alpha = 0.85f),
            topLeft = Offset(bottomRight.x - w, topLeft.y),
            size = Size(w, h)
        )
        drawRect(
            color = CncBorderBright,
            topLeft = Offset(bottomRight.x - w, topLeft.y),
            size = Size(w, h),
            style = Stroke(width = 2f)
        )
        val label = if (isGuideBush) "GUIDE BUSH" else "MAIN CHUCK"
        drawContext.canvas.nativeCanvas.drawText(label, bottomRight.x - w + 4f, topLeft.y - 8f, badgePaint)
    } else {
        // PATH2 Sub-spindle fixture marker on Z = 0
        val topLeft = worldToScreen(-7.0, halfDia + 5.0)
        val bottomRight = worldToScreen(0.0, -(halfDia + 5.0))
        val w = max(12f, bottomRight.x - topLeft.x)
        val h = max(24f, bottomRight.y - topLeft.y)
        drawRect(
            color = CncPanelElevated.copy(alpha = 0.85f),
            topLeft = Offset(bottomRight.x - w, topLeft.y),
            size = Size(w, h)
        )
        drawRect(
            color = CncOrangeActive.copy(alpha = 0.7f),
            topLeft = Offset(bottomRight.x - w, topLeft.y),
            size = Size(w, h),
            style = Stroke(width = 2f)
        )
        drawContext.canvas.nativeCanvas.drawText("SUB-SPINDLE", bottomRight.x - w + 4f, topLeft.y - 8f, badgePaint)
    }
}

private fun DrawScope.drawMaterialProfile(
    profile: MaterialProfile,
    worldToScreen: (Double, Double) -> Offset
) {
    val n = profile.outerRadii.size
    if (n < 2) return

    // Build upper (+R) and lower (-R) solid cross-section polygons (accounting for inner bore!)
    val upperPath = Path()
    val lowerPath = Path()

    val p0Upper = worldToScreen(profile.zMinMm, profile.outerRadii[0].toDouble())
    upperPath.moveTo(p0Upper.x, p0Upper.y)
    for (i in 1 until n) {
        val z = profile.zMinMm + i * profile.zStepMm
        val pt = worldToScreen(z, profile.outerRadii[i].toDouble())
        upperPath.lineTo(pt.x, pt.y)
    }
    for (i in n - 1 downTo 0) {
        val z = profile.zMinMm + i * profile.zStepMm
        val pt = worldToScreen(z, profile.innerRadii[i].toDouble())
        upperPath.lineTo(pt.x, pt.y)
    }
    upperPath.close()

    val p0Lower = worldToScreen(profile.zMinMm, -profile.outerRadii[0].toDouble())
    lowerPath.moveTo(p0Lower.x, p0Lower.y)
    for (i in 1 until n) {
        val z = profile.zMinMm + i * profile.zStepMm
        val pt = worldToScreen(z, -profile.outerRadii[i].toDouble())
        lowerPath.lineTo(pt.x, pt.y)
    }
    for (i in n - 1 downTo 0) {
        val z = profile.zMinMm + i * profile.zStepMm
        val pt = worldToScreen(z, -profile.innerRadii[i].toDouble())
        lowerPath.lineTo(pt.x, pt.y)
    }
    lowerPath.close()

    drawPath(upperPath, color = CncMaterialGray.copy(alpha = 0.42f))
    drawPath(lowerPath, color = CncMaterialGray.copy(alpha = 0.34f))
    drawPath(upperPath, color = CncMaterialLight.copy(alpha = 0.85f), style = Stroke(width = 2.0f))
    drawPath(lowerPath, color = CncMaterialLight.copy(alpha = 0.65f), style = Stroke(width = 1.6f))

    // Subtle vertical machined grain lines every ~4mm
    val stepIdx = max(1, (4.0 / profile.zStepMm).toInt())
    for (i in stepIdx until n step stepIdx) {
        val outR = profile.outerRadii[i].toDouble()
        val inR = profile.innerRadii[i].toDouble()
        if (outR > inR + 0.1) {
            val z = profile.zMinMm + i * profile.zStepMm
            drawLine(
                color = CncMaterialHatch.copy(alpha = 0.35f),
                start = worldToScreen(z, outR),
                end = worldToScreen(z, inR),
                strokeWidth = 1f
            )
            drawLine(
                color = CncMaterialHatch.copy(alpha = 0.28f),
                start = worldToScreen(z, -inR),
                end = worldToScreen(z, -outR),
                strokeWidth = 1f
            )
        }
    }
}

private fun DrawScope.drawActiveToolIndicator(
    tip: Offset,
    toolType: ToolType,
    toolCode: String,
    badgePaint: Paint
) {
    // Glowing orange crosshair halo
    drawCircle(color = CncOrangeActive.copy(alpha = 0.22f), radius = 16f, center = tip)
    drawCircle(color = CncOrangeActive, radius = 5.5f, center = tip)

    val holderPath = Path()
    when (toolType) {
        ToolType.DRILL, ToolType.TAP -> {
            // Axial drill pointing left toward Z=0
            holderPath.moveTo(tip.x, tip.y)
            holderPath.lineTo(tip.x + 14f, tip.y - 7f)
            holderPath.lineTo(tip.x + 36f, tip.y - 7f)
            holderPath.lineTo(tip.x + 36f, tip.y + 7f)
            holderPath.lineTo(tip.x + 14f, tip.y + 7f)
            holderPath.close()
        }
        ToolType.CUT_OFF, ToolType.GROOVING -> {
            // Narrow vertical parting / grooving blade entering from +X
            holderPath.moveTo(tip.x - 4f, tip.y)
            holderPath.lineTo(tip.x + 4f, tip.y)
            holderPath.lineTo(tip.x + 5f, tip.y - 34f)
            holderPath.lineTo(tip.x - 5f, tip.y - 34f)
            holderPath.close()
        }
        else -> {
            // Diamond carbide turning insert entering from +X
            holderPath.moveTo(tip.x, tip.y)
            holderPath.lineTo(tip.x - 10f, tip.y - 20f)
            holderPath.lineTo(tip.x + 8f, tip.y - 30f)
            holderPath.lineTo(tip.x + 14f, tip.y - 12f)
            holderPath.close()
        }
    }

    drawPath(holderPath, color = CncOrangeActive.copy(alpha = 0.85f))
    drawPath(holderPath, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = 1.6f))

    val oldColor = badgePaint.color
    badgePaint.color = android.graphics.Color.parseColor("#FF8A2B")
    drawContext.canvas.nativeCanvas.drawText(toolCode, tip.x + 12f, tip.y - 14f, badgePaint)
    badgePaint.color = oldColor
}

private fun DrawScope.drawDirectionChevron(start: Offset, end: Offset, color: Color) {
    val mid = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f)
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len
    val size = 7f
    val left = Offset(mid.x - ux * size - uy * (size * 0.6f), mid.y - uy * size + ux * (size * 0.6f))
    val right = Offset(mid.x - ux * size + uy * (size * 0.6f), mid.y - uy * size - ux * (size * 0.6f))
    drawLine(color = color, start = left, end = mid, strokeWidth = 2f)
    drawLine(color = color, start = right, end = mid, strokeWidth = 2f)
}

private fun DrawScope.drawScaleIndicator(
    zoomPxPerMm: Float,
    unitSystem: com.example.domain.model.UnitSystem,
    labelPaint: Paint
) {
    val targetMm = when {
        zoomPxPerMm >= 35f -> 2.0
        zoomPxPerMm >= 16f -> 5.0
        zoomPxPerMm >= 7f -> 10.0
        else -> 25.0
    }
    val barPx = (targetMm * zoomPxPerMm).toFloat()
    val rightX = size.width - 18f
    val leftX = (rightX - barPx).coerceAtLeast(18f)
    val y = size.height - 34f

    drawLine(color = CncBluePrimary, start = Offset(leftX, y), end = Offset(rightX, y), strokeWidth = 3f)
    drawLine(color = CncBluePrimary, start = Offset(leftX, y - 6f), end = Offset(leftX, y + 6f), strokeWidth = 2.5f)
    drawLine(color = CncBluePrimary, start = Offset(rightX, y - 6f), end = Offset(rightX, y + 6f), strokeWidth = 2.5f)

    val displayVal = unitSystem.fromMm(targetMm)
    val text = "${"%.2f".format(displayVal).trimEnd('0').trimEnd('.')} ${unitSystem.suffix}"
    drawContext.canvas.nativeCanvas.drawText(text, leftX, y - 10f, labelPaint)
}
