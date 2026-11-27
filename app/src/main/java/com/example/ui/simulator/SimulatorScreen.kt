package com.example.ui.simulator

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.MachinePath
import com.example.ui.StudioUiState
import com.example.ui.components.PathSwitcherBar
import com.example.ui.components.StatusPill
import com.example.ui.editor.highlightGCodeLine
import com.example.ui.theme.CncBackground
import com.example.ui.theme.CncBlueG01
import com.example.ui.theme.CncBluePrimary
import com.example.ui.theme.CncBorder
import com.example.ui.theme.CncGreenNormal
import com.example.ui.theme.CncMaterialGray
import com.example.ui.theme.CncMonoLarge
import com.example.ui.theme.CncMonoSmall
import com.example.ui.theme.CncOrangeActive
import com.example.ui.theme.CncPanel
import com.example.ui.theme.CncPanelElevated
import com.example.ui.theme.CncPanelSubtle
import com.example.ui.theme.CncRedAlarm
import com.example.ui.theme.CncTextMuted
import com.example.ui.theme.CncTextSecondary
import com.example.ui.theme.CncYellowArc
import com.example.ui.theme.CncYellowContainer

private val SPEED_OPTIONS = listOf(0.25f, 0.5f, 1.0f, 2.0f, 5.0f, 10.0f)

@Composable
fun SimulatorScreen(
    uiState: StudioUiState,
    onSelectPath: (MachinePath) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onResetStart: () -> Unit,
    onPrevBlock: () -> Unit,
    onNextBlock: () -> Unit,
    onSeekSegment: (Int) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleToolpath: () -> Unit,
    onToggleMaterial: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var viewport by remember { mutableStateOf(CanvasViewport()) }
    var canvasWidthPx by remember { mutableFloatStateOf(800f) }
    var canvasHeightPx by remember { mutableFloatStateOf(500f) }
    var hasAutoFitted by remember(uiState.activeProgramId, uiState.activePath) { mutableStateOf(false) }

    val segments = uiState.activeSegments
    val build = uiState.activeBuildResult
    val barDia = build?.effectiveBarDiameterMm ?: uiState.activeConfig.barStockDiameterMm
    val barLen = maxOf(uiState.activeConfig.barStockLengthMm, (build?.effectivePartLengthMm ?: 40.0) + 4.0)

    fun fitToScreen() {
        viewport = CanvasViewport.fitToBounds(canvasWidthPx, canvasHeightPx, segments, barDia, barLen)
    }

    LaunchedEffect(segments.size, canvasWidthPx, canvasHeightPx, hasAutoFitted) {
        if (!hasAutoFitted && canvasWidthPx > 60f && canvasHeightPx > 60f) {
            fitToScreen()
            hasAutoFitted = true
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(CncBackground)
            .padding(8.dp)
            .testTag("simulator_screen")
    ) {
        val containerWidth = maxWidth
        val isWideLandscapeOrTablet = containerWidth >= 680.dp

        if (isWideLandscapeOrTablet) {
            // LANDSCAPE / TABLET 3-PANEL LAYOUT: Editor (Left) | 2D Canvas (Center) | Machine Info DRO (Right) + Controls (Bottom)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left Panel: Synchronized Live G-Code Block List
                    LiveGCodeSidePanel(
                        codeText = uiState.activeCodeText,
                        activeLineNumber = uiState.simulation.activeLineNumber,
                        activePath = uiState.activePath,
                        onSelectPath = onSelectPath,
                        modifier = Modifier
                            .width(if (containerWidth >= 960.dp) 260.dp else 210.dp)
                            .fillMaxHeight()
                    )

                    // Center Panel: 2D Canvas + Floating Viewport Controls
                    SimulatorCanvasCard(
                        uiState = uiState,
                        viewport = viewport,
                        onViewportChange = { viewport = it },
                        onCanvasSizeMeasured = { w, h -> canvasWidthPx = w; canvasHeightPx = h },
                        onZoomIn = { viewport = viewport.zoomBy(1.25f) },
                        onZoomOut = { viewport = viewport.zoomBy(0.8f) },
                        onFitScreen = { fitToScreen() },
                        onResetView = { viewport = CanvasViewport() },
                        onToggleGrid = onToggleGrid,
                        onToggleToolpath = onToggleToolpath,
                        onToggleMaterial = onToggleMaterial,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    // Right Panel: Machine Info / 7-Axis DRO
                    MachineDroPanel(
                        uiState = uiState,
                        modifier = Modifier
                            .width(if (containerWidth >= 960.dp) 250.dp else 205.dp)
                            .fillMaxHeight()
                    )
                }

                // Bottom Playback Control Bar
                SimulationControlBar(
                    uiState = uiState,
                    onPlay = onPlay,
                    onPause = onPause,
                    onStop = onStop,
                    onResetStart = onResetStart,
                    onPrevBlock = onPrevBlock,
                    onNextBlock = onNextBlock,
                    onSeekSegment = onSeekSegment,
                    onSpeedSelected = onSpeedSelected
                )
            }
        } else {
            // PORTRAIT LAYOUT: Top Switcher + Compact DRO -> Large 2D Canvas -> Playback Controls
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PathSwitcherBar(
                    activePath = uiState.activePath,
                    onSelectPath = onSelectPath,
                    modifier = Modifier.fillMaxWidth()
                )

                CompactDroStrip(uiState = uiState)

                SimulatorCanvasCard(
                    uiState = uiState,
                    viewport = viewport,
                    onViewportChange = { viewport = it },
                    onCanvasSizeMeasured = { w, h -> canvasWidthPx = w; canvasHeightPx = h },
                    onZoomIn = { viewport = viewport.zoomBy(1.25f) },
                    onZoomOut = { viewport = viewport.zoomBy(0.8f) },
                    onFitScreen = { fitToScreen() },
                    onResetView = { viewport = CanvasViewport() },
                    onToggleGrid = onToggleGrid,
                    onToggleToolpath = onToggleToolpath,
                    onToggleMaterial = onToggleMaterial,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                SimulationControlBar(
                    uiState = uiState,
                    onPlay = onPlay,
                    onPause = onPause,
                    onStop = onStop,
                    onResetStart = onResetStart,
                    onPrevBlock = onPrevBlock,
                    onNextBlock = onNextBlock,
                    onSeekSegment = onSeekSegment,
                    onSpeedSelected = onSpeedSelected
                )
            }
        }
    }
}

@Composable
private fun SimulatorCanvasCard(
    uiState: StudioUiState,
    viewport: CanvasViewport,
    onViewportChange: (CanvasViewport) -> Unit,
    onCanvasSizeMeasured: (Float, Float) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onFitScreen: () -> Unit,
    onResetView: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleToolpath: () -> Unit,
    onToggleMaterial: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = CncBackground,
        border = BorderStroke(1.dp, CncBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Toolpath2DCanvas(
                segments = uiState.activeSegments,
                materialProfile = uiState.liveMaterialProfile ?: uiState.activeBuildResult?.finalMaterialProfile,
                simulation = uiState.simulation,
                activePath = uiState.activePath,
                config = uiState.activeConfig,
                tools = uiState.tools,
                preferences = uiState.preferences,
                compareModeEnabled = uiState.compareModeEnabled,
                highlightActiveToolOnly = uiState.highlightActiveToolOnly,
                viewport = viewport,
                onViewportChange = onViewportChange,
                onCanvasSizeMeasured = onCanvasSizeMeasured,
                modifier = Modifier.fillMaxSize()
            )

            // Top-Left Toolpath Color Legend Overlay
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(8.dp),
                color = CncPanel.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, CncBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot("G00", CncGreenNormal)
                    LegendDot("G01", CncBlueG01)
                    LegendDot("G02/03", CncYellowArc)
                    LegendDot("Tool", CncOrangeActive)
                    LegendDot("Alarm", CncRedAlarm)
                }
            }

            // Top-Right Viewport Controls (Zoom In/Out, Fit, Reset, Grid, Toolpath, Material)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = RoundedCornerShape(10.dp),
                color = CncPanel.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, CncBorder)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onZoomIn, modifier = Modifier.size(40.dp).testTag("btn_sim_zoom_in")) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = stringResource(R.string.cd_zoom_in), tint = CncBluePrimary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onZoomOut, modifier = Modifier.size(40.dp).testTag("btn_sim_zoom_out")) {
                        Icon(Icons.Filled.ZoomOut, contentDescription = stringResource(R.string.cd_zoom_out), tint = CncBluePrimary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onFitScreen, modifier = Modifier.size(40.dp).testTag("btn_sim_fit")) {
                        Icon(Icons.Filled.CenterFocusStrong, contentDescription = stringResource(R.string.cd_fit_screen), tint = CncGreenNormal, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onResetView, modifier = Modifier.size(40.dp).testTag("btn_sim_reset_view")) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.cd_reset_view), tint = CncTextSecondary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onToggleGrid, modifier = Modifier.size(40.dp).testTag("btn_sim_toggle_grid")) {
                        Icon(
                            imageVector = if (uiState.preferences.showGrid) Icons.Filled.GridOn else Icons.Filled.GridOff,
                            contentDescription = stringResource(R.string.cd_toggle_grid),
                            tint = if (uiState.preferences.showGrid) CncBluePrimary else CncTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onToggleToolpath, modifier = Modifier.size(40.dp).testTag("btn_sim_toggle_toolpath")) {
                        Icon(
                            imageVector = Icons.Filled.Timeline,
                            contentDescription = stringResource(R.string.cd_toggle_toolpath),
                            tint = if (uiState.preferences.showToolpath) CncBluePrimary else CncTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onToggleMaterial, modifier = Modifier.size(40.dp).testTag("btn_sim_toggle_material")) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = stringResource(R.string.cd_toggle_material),
                            tint = if (uiState.preferences.showMaterial) CncMaterialGray else CncTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Honest Non-2D Process Notice Banner (when encountering Cross Mill/C-axis/Sub Transfer)
            val non2DNotice = uiState.simulation.activeNon2DNotice
            if (!non2DNotice.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, end = 64.dp, bottom = 34.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = CncYellowContainer.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, CncYellowArc)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = CncYellowArc, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = non2DNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, RoundedCornerShape(2.dp))
        )
        Text(text = label, style = CncMonoSmall, color = color)
    }
}

@Composable
private fun CompactDroStrip(uiState: StudioUiState) {
    val sim = uiState.simulation
    val unit = uiState.preferences.unitSystem
    val xVal = unit.fromMm(sim.currentPosition.xFor(uiState.activePath))
    val zVal = unit.fromMm(sim.currentPosition.zFor(uiState.activePath))
    val xLabel = if (uiState.activePath == MachinePath.PATH1) "X1" else "X2"
    val zLabel = if (uiState.activePath == MachinePath.PATH1) "Z1" else "Z2"

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CncPanel,
        border = BorderStroke(1.dp, CncBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DroValueChip(xLabel, "${"%.3f".format(xVal)} ${unit.suffix}", CncGreenNormal)
            DroValueChip(zLabel, "${"%.3f".format(zVal)} ${unit.suffix}", CncBluePrimary)
            DroValueChip("TOOL", "T${sim.activeToolNumber}", CncOrangeActive)
            DroValueChip("LINE", "L${sim.activeLineNumber}", CncYellowArc)
            DroValueChip("RPM", "${sim.currentSpindleRpm}", MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun DroValueChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = CncTextSecondary)
        Text(text = value, style = CncMonoSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MachineDroPanel(uiState: StudioUiState, modifier: Modifier = Modifier) {
    val sim = uiState.simulation
    val unit = uiState.preferences.unitSystem
    val pos = sim.currentPosition
    val report = uiState.activeBuildResult?.report

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = CncPanel,
        border = BorderStroke(1.dp, CncBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("MACHINE DRO (${uiState.activePath.label})", style = MaterialTheme.typography.labelMedium, color = CncBluePrimary, fontWeight = FontWeight.Bold)

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CncPanelSubtle,
                border = BorderStroke(1.dp, CncBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (uiState.activePath == MachinePath.PATH1) {
                        DroAxisRow("X1 (Ø)", unit.fromMm(pos.x1), unit.suffix, CncGreenNormal)
                        DroAxisRow("Y1 (Ø)", unit.fromMm(pos.y1), unit.suffix, CncGreenNormal)
                        DroAxisRow("Z1", unit.fromMm(pos.z1), unit.suffix, CncBluePrimary)
                        DroAxisRow("C1", pos.c1, "°", CncYellowArc)
                    } else {
                        DroAxisRow("X2 (Ø)", unit.fromMm(pos.x2), unit.suffix, CncGreenNormal)
                        DroAxisRow("Z2", unit.fromMm(pos.z2), unit.suffix, CncBluePrimary)
                        DroAxisRow("C2", pos.c2, "°", CncYellowArc)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CncPanelElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tool Aktif: T${sim.activeToolNumber} (Wear T${sim.activeWearOffset.toString().padStart(2, '0')})", style = CncMonoSmall, color = CncOrangeActive, fontWeight = FontWeight.Bold)
                    Text("Feed: ${"%.3f".format(sim.currentFeedRate)} ${sim.currentFeedMode.unitLabel}", style = CncMonoSmall)
                    Text("Spindle: ${sim.currentSpindleRpm} rpm (${sim.currentSpindleDir.code})", style = CncMonoSmall)
                    Text("Modal: ${sim.currentPlane.code} • ${sim.currentCompMode.code}", style = CncMonoSmall, color = CncTextSecondary)
                    Text("Operasi: ${sim.activeMaterialOperation.label}", style = CncMonoSmall, color = CncBluePrimary)
                }
            }

            if (report != null) {
                StatusPill(
                    label = report.statusLabel,
                    color = if (report.alarmCount > 0) CncRedAlarm else if (report.warningCount > 0) CncYellowArc else CncGreenNormal
                )
            }
        }
    }
}

@Composable
private fun DroAxisRow(axis: String, value: Double, suffix: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(axis, style = CncMonoSmall, color = CncTextSecondary)
        Text("${"%8.3f".format(value)} $suffix", style = CncMonoLarge, color = color)
    }
}

@Composable
private fun LiveGCodeSidePanel(
    codeText: String,
    activeLineNumber: Int,
    activePath: MachinePath,
    onSelectPath: (MachinePath) -> Unit,
    modifier: Modifier = Modifier
) {
    val lines = remember(codeText) { codeText.lines() }
    val listState = rememberLazyListState()

    LaunchedEffect(activeLineNumber) {
        val target = (activeLineNumber - 1).coerceIn(0, (lines.size - 1).coerceAtLeast(0))
        listState.animateScrollToItem(maxOf(0, target - 2))
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = CncPanel,
        border = BorderStroke(1.dp, CncBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PathSwitcherBar(activePath = activePath, onSelectPath = onSelectPath, modifier = Modifier.fillMaxWidth())
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                itemsIndexed(lines) { idx, txt ->
                    val lineNo = idx + 1
                    val isActive = lineNo == activeLineNumber
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isActive) CncOrangeActive.copy(alpha = 0.22f) else Color.Transparent)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = lineNo.toString().padStart(3, ' '),
                            style = CncMonoSmall,
                            color = if (isActive) CncOrangeActive else CncTextMuted,
                            modifier = Modifier.width(26.dp)
                        )
                        Text(
                            text = highlightGCodeLine(txt),
                            style = CncMonoSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulationControlBar(
    uiState: StudioUiState,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onResetStart: () -> Unit,
    onPrevBlock: () -> Unit,
    onNextBlock: () -> Unit,
    onSeekSegment: (Int) -> Unit,
    onSpeedSelected: (Float) -> Unit
) {
    val segCount = uiState.activeSegments.size
    val currentIdx = uiState.simulation.currentSegmentIndex.coerceAtLeast(0)
    val maxSlider = (segCount - 1).coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CncPanel,
        border = BorderStroke(1.dp, CncBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Segment progress scrubber + active block readout
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (segCount > 0) "BLK ${currentIdx + 1}/$segCount" else "BLK 0/0",
                    style = CncMonoSmall,
                    color = CncBluePrimary,
                    fontWeight = FontWeight.Bold
                )
                Slider(
                    value = currentIdx.toFloat().coerceIn(0f, maxSlider.toFloat()),
                    onValueChange = { onSeekSegment(it.toInt()) },
                    valueRange = 0f..maxSlider.toFloat(),
                    enabled = segCount > 1,
                    colors = SliderDefaults.colors(
                        thumbColor = CncOrangeActive,
                        activeTrackColor = CncBluePrimary,
                        inactiveTrackColor = CncBorder
                    ),
                    modifier = Modifier.weight(1f).height(28.dp)
                )
                Text(
                    text = "L${uiState.simulation.activeLineNumber}",
                    style = CncMonoSmall,
                    color = CncOrangeActive
                )
            }

            // Playback Transport Buttons + Speed Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onResetStart, modifier = Modifier.testTag("btn_sim_reset")) {
                        Icon(Icons.Filled.Replay, contentDescription = stringResource(R.string.cd_reset_sim), tint = CncTextSecondary)
                    }
                    IconButton(onClick = onPrevBlock, modifier = Modifier.testTag("btn_sim_prev")) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.cd_prev_block), tint = CncBluePrimary)
                    }
                    Surface(
                        onClick = { if (uiState.simulation.isPlaying) onPause() else onPlay() },
                        shape = RoundedCornerShape(10.dp),
                        color = if (uiState.simulation.isPlaying) CncOrangeActive else CncGreenNormal,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("btn_sim_play_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (uiState.simulation.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (uiState.simulation.isPlaying) stringResource(R.string.cd_pause_sim) else stringResource(R.string.cd_play_sim),
                                tint = CncBackground
                            )
                        }
                    }
                    IconButton(onClick = onStop, modifier = Modifier.testTag("btn_sim_stop")) {
                        Icon(Icons.Filled.Stop, contentDescription = stringResource(R.string.cd_stop_sim), tint = CncRedAlarm)
                    }
                    IconButton(onClick = onNextBlock, modifier = Modifier.testTag("btn_sim_next")) {
                        Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.cd_next_block), tint = CncBluePrimary)
                    }
                }

                // Speed Selector (0.25x, 0.5x, 1x, 2x, 5x, 10x)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SPEED_OPTIONS.forEach { spd ->
                        val selected = uiState.simulation.speedMultiplier == spd
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (selected) CncBluePrimary.copy(alpha = 0.25f) else CncPanelElevated,
                            border = BorderStroke(1.dp, if (selected) CncBluePrimary else CncBorder),
                            modifier = Modifier
                                .clickable { onSpeedSelected(spd) }
                                .testTag("btn_speed_${spd}x")
                        ) {
                            Text(
                                text = "${if (spd >= 1f) spd.toInt().toString() else spd.toString()}x",
                                style = CncMonoSmall,
                                color = if (selected) CncBluePrimary else CncTextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
