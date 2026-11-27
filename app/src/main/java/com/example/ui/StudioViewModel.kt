package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.StudioPreferences
import com.example.data.repository.StarSb20Repository
import com.example.domain.model.AxisPosition
import com.example.domain.model.CompensationMode
import com.example.domain.model.FeedMode
import com.example.domain.model.GCodeProgramSummary
import com.example.domain.model.MachineConfig
import com.example.domain.model.MachinePath
import com.example.domain.model.MaterialOperationType
import com.example.domain.model.MaterialProfile
import com.example.domain.model.MotionType
import com.example.domain.model.Sb20rManualCatalog
import com.example.domain.model.SimulationSnapshot
import com.example.domain.model.SpindleDirection
import com.example.domain.model.ToolDefinition
import com.example.domain.model.ToolpathSegment
import com.example.domain.model.UnitSystem
import com.example.domain.model.WorkPlane
import com.example.engine.MaterialRemovalEngine
import com.example.engine.ProgramAnalyzerEngine
import com.example.engine.SimulationBuildResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

enum class StudioScreen(val routeId: String) {
    DASHBOARD("dashboard"),
    EDITOR("gcode_editor"),
    SIMULATOR("simulator_2d"),
    TOOLS("tool_library"),
    SETTINGS("machine_settings")
}

data class StudioUiState(
    val currentScreen: StudioScreen = StudioScreen.DASHBOARD,
    val backStack: List<StudioScreen> = listOf(StudioScreen.DASHBOARD),
    val programs: List<GCodeProgramSummary> = emptyList(),
    val tools: List<ToolDefinition> = emptyList(),
    val machineConfigs: List<MachineConfig> = emptyList(),
    val activeConfig: MachineConfig = Sb20rManualCatalog.defaultPresets().first(),
    val preferences: StudioPreferences = StudioPreferences(),
    val activeProgramId: Long = 0L,
    val activeProgramTitle: String = "O1234 - Manual Sec 8-15 Test Piece (SUS303 Ø12)",
    val activePath: MachinePath = MachinePath.PATH1,
    val path1Code: String = "",
    val path2Code: String = "",
    val path1Result: SimulationBuildResult? = null,
    val path2Result: SimulationBuildResult? = null,
    val simulation: SimulationSnapshot = SimulationSnapshot(),
    val liveMaterialProfile: MaterialProfile? = null,
    val compareModeEnabled: Boolean = false,
    val highlightActiveToolOnly: Boolean = false,
    val editorSearchQuery: String = "",
    val jumpToLineRequest: Int? = null,
    val statusBannerMessage: String? = null,
    val isInitialized: Boolean = false
) {
    val activeBuildResult: SimulationBuildResult?
        get() = if (activePath == MachinePath.PATH1) path1Result else path2Result

    val activeCodeText: String
        get() = if (activePath == MachinePath.PATH1) path1Code else path2Code

    val activeSegments: List<ToolpathSegment>
        get() = activeBuildResult?.segments.orEmpty()
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StarSb20Repository(application.applicationContext)
    private val analyzerEngine = ProgramAnalyzerEngine()
    private val materialEngine = MaterialRemovalEngine()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var rebuildJob: Job? = null
    private var playbackJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()

            combine(
                repository.programsFlow,
                repository.toolsFlow,
                repository.configsFlow,
                repository.preferencesFlow
            ) { programs, tools, configs, prefs ->
                Quadruple(programs, tools, configs, prefs)
            }.collect { (programs, tools, configs, prefs) ->
                val activeCfg = configs.firstOrNull { it.isActive }
                    ?: configs.firstOrNull()
                    ?: Sb20rManualCatalog.defaultPresets().first()

                val current = _uiState.value
                val shouldLoadInitial = !current.isInitialized && programs.isNotEmpty()
                val firstProgram = if (shouldLoadInitial) programs.first() else null

                _uiState.update { state ->
                    state.copy(
                        programs = programs,
                        tools = tools,
                        machineConfigs = configs,
                        activeConfig = activeCfg,
                        preferences = prefs,
                        activeProgramId = firstProgram?.id ?: state.activeProgramId,
                        activeProgramTitle = firstProgram?.title ?: state.activeProgramTitle,
                        path1Code = firstProgram?.path1Code ?: state.path1Code,
                        path2Code = firstProgram?.path2Code ?: state.path2Code,
                        simulation = if (shouldLoadInitial) {
                            state.simulation.copy(speedMultiplier = prefs.defaultSimSpeed)
                        } else state.simulation,
                        isInitialized = true
                    )
                }
                scheduleRebuild()
            }
        }
    }

    // --- Navigation with explicit backstack ---

    fun navigateTo(screen: StudioScreen) {
        _uiState.update { state ->
            if (state.currentScreen == screen) return@update state
            val updatedStack = if (screen == StudioScreen.DASHBOARD) {
                listOf(StudioScreen.DASHBOARD)
            } else {
                (state.backStack + screen).takeLast(12)
            }
            state.copy(currentScreen = screen, backStack = updatedStack)
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        if (state.backStack.size <= 1) {
            if (state.currentScreen != StudioScreen.DASHBOARD) {
                _uiState.update {
                    it.copy(currentScreen = StudioScreen.DASHBOARD, backStack = listOf(StudioScreen.DASHBOARD))
                }
                return true
            }
            return false
        }
        val popped = state.backStack.dropLast(1)
        _uiState.update {
            it.copy(currentScreen = popped.last(), backStack = popped)
        }
        return true
    }

    // --- Program & Editor Management ---

    fun selectPath(path: MachinePath) {
        if (_uiState.value.activePath == path) return
        pauseSimulation()
        _uiState.update { it.copy(activePath = path) }
        resetSimulationToEnd(showFullToolpath = true)
    }

    fun openProgram(program: GCodeProgramSummary, goToScreen: StudioScreen? = null) {
        pauseSimulation()
        _uiState.update { state ->
            val updatedCfg = state.activeConfig.copy(
                barStockDiameterMm = program.barDiameterMm,
                barStockLengthMm = program.barLengthMm
            )
            state.copy(
                activeProgramId = program.id,
                activeProgramTitle = program.title,
                activeConfig = updatedCfg,
                path1Code = program.path1Code,
                path2Code = program.path2Code,
                statusBannerMessage = "Program '${program.title}' dimuat"
            )
        }
        viewModelScope.launch {
            repository.updateMachineConfig(_uiState.value.activeConfig)
        }
        scheduleRebuild(resetToFullPreview = true)
        if (goToScreen != null) navigateTo(goToScreen)
    }

    fun updateActiveCode(newCode: String) {
        _uiState.update { state ->
            if (state.activePath == MachinePath.PATH1) {
                state.copy(path1Code = newCode)
            } else {
                state.copy(path2Code = newCode)
            }
        }
        scheduleRebuild(resetToFullPreview = false)
    }

    fun importGCodeFromFile(fileName: String, content: String) {
        pauseSimulation()
        val cleanTitle = fileName.substringBeforeLast('.').ifBlank { "Imported Program" }
        _uiState.update { state ->
            if (state.activePath == MachinePath.PATH1) {
                state.copy(
                    activeProgramId = 0L,
                    activeProgramTitle = cleanTitle,
                    path1Code = content,
                    statusBannerMessage = "File '$fileName' berhasil dibuka ke ${state.activePath.label}"
                )
            } else {
                state.copy(
                    activeProgramId = 0L,
                    activeProgramTitle = cleanTitle,
                    path2Code = content,
                    statusBannerMessage = "File '$fileName' berhasil dibuka ke ${state.activePath.label}"
                )
            }
        }
        scheduleRebuild(resetToFullPreview = true)
    }

    fun saveCurrentProgram(customTitle: String? = null) {
        val state = _uiState.value
        val title = (customTitle?.trim()?.takeIf { it.isNotEmpty() }) ?: state.activeProgramTitle
        val p1Blocks = state.path1Result?.report?.totalBlocks ?: 0
        val p2Blocks = state.path2Result?.report?.totalBlocks ?: 0
        val alarms = (state.path1Result?.report?.alarmCount ?: 0) + (state.path2Result?.report?.alarmCount ?: 0)
        val existing = state.programs.firstOrNull { it.id == state.activeProgramId }

        viewModelScope.launch {
            val savedId = repository.saveProgram(
                GCodeProgramSummary(
                    id = existing?.id ?: 0L,
                    title = title,
                    description = existing?.description ?: "Program G-Code STAR SB-20R (PATH1 + PATH2)",
                    path1Code = state.path1Code,
                    path2Code = state.path2Code,
                    barDiameterMm = state.activeConfig.barStockDiameterMm,
                    barLengthMm = state.activeConfig.barStockLengthMm,
                    updatedAtEpochMs = System.currentTimeMillis(),
                    isBuiltInSample = existing?.isBuiltInSample ?: false,
                    blockCount = p1Blocks + p2Blocks,
                    alarmCount = alarms
                )
            )
            _uiState.update {
                it.copy(
                    activeProgramId = savedId,
                    activeProgramTitle = title,
                    statusBannerMessage = "Program '$title' tersimpan ke Room Database"
                )
            }
        }
    }

    fun createNewBlankProgram() {
        pauseSimulation()
        val templateP1 = """
            O3000 (NEW STAR SB-20R PROGRAM - PATH1)
            G18 G99 G97 G40 M25
            G125 Z-1.0
            T200 T02
            M3 S3000
            G00 X13.0 Z-1.0
            G01 X10.0 Z0.0 F0.08
            G01 Z18.0 F0.08
            G00 X14.0
            M26 M5
            M99
        """.trimIndent()
        val templateP2 = """
            O3000 (PATH2 SUB-SPINDLE)
            G130
            G00 X0.0 Z0.0
            M99
        """.trimIndent()
        _uiState.update {
            it.copy(
                activeProgramId = 0L,
                activeProgramTitle = "O3000 - Program Baru",
                path1Code = templateP1,
                path2Code = templateP2,
                statusBannerMessage = "Program baru dibuat"
            )
        }
        scheduleRebuild(resetToFullPreview = true)
    }

    fun deleteProgram(id: Long) {
        viewModelScope.launch {
            repository.deleteProgram(id)
            _uiState.update { it.copy(statusBannerMessage = "Program dihapus") }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(editorSearchQuery = query) }
    }

    fun jumpToEditorLine(lineNumber: Int) {
        _uiState.update { it.copy(jumpToLineRequest = lineNumber) }
        navigateTo(StudioScreen.EDITOR)
    }

    fun clearJumpToLineRequest() {
        _uiState.update { it.copy(jumpToLineRequest = null) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun showStatusMessage(msg: String) {
        _uiState.update { it.copy(statusBannerMessage = msg) }
    }

    // --- Analysis & Rebuild Pipeline ---

    private fun scheduleRebuild(resetToFullPreview: Boolean = false) {
        rebuildJob?.cancel()
        rebuildJob = viewModelScope.launch {
            delay(80) // Responsive debounce while typing
            val snap = _uiState.value
            val p1 = withContext(Dispatchers.Default) {
                analyzerEngine.analyzeAndBuild(
                    programText = snap.path1Code,
                    path = MachinePath.PATH1,
                    config = snap.activeConfig,
                    tools = snap.tools,
                    unitSystem = snap.preferences.unitSystem,
                    skipBlockSkipLines = snap.preferences.skipBlockSkipLines
                )
            }
            val p2 = withContext(Dispatchers.Default) {
                analyzerEngine.analyzeAndBuild(
                    programText = snap.path2Code,
                    path = MachinePath.PATH2,
                    config = snap.activeConfig,
                    tools = snap.tools,
                    unitSystem = snap.preferences.unitSystem,
                    skipBlockSkipLines = snap.preferences.skipBlockSkipLines
                )
            }

            _uiState.update { st ->
                st.copy(path1Result = p1, path2Result = p2)
            }

            if (resetToFullPreview || _uiState.value.simulation.currentSegmentIndex < 0) {
                resetSimulationToEnd(showFullToolpath = true)
            } else {
                val activeSegs = _uiState.value.activeSegments
                val clampedIdx = _uiState.value.simulation.currentSegmentIndex.coerceIn(
                    -1,
                    activeSegs.lastIndex
                )
                applySimulationPosition(clampedIdx, _uiState.value.simulation.segmentProgress)
            }
        }
    }

    fun validateNow(): String {
        scheduleRebuild(resetToFullPreview = false)
        val report = _uiState.value.activeBuildResult?.report
        val msg = if (report == null) {
            "Validasi sedang diproses..."
        } else {
            "${report.path.label}: ${report.statusLabel} • ${report.totalBlocks} blok • ${report.alarmCount} alarm • ${report.warningCount} peringatan"
        }
        _uiState.update { it.copy(statusBannerMessage = msg) }
        return msg
    }

    // --- Coroutine Simulation Engine ---

    fun playSimulation() {
        val segs = _uiState.value.activeSegments
        if (segs.isEmpty()) {
            showStatusMessage("Tidak ada blok gerak untuk disimulasikan pada ${_uiState.value.activePath.label}")
            return
        }
        if (_uiState.value.simulation.isPlaying) return

        // If already at end, restart from block 0
        if (_uiState.value.simulation.currentSegmentIndex >= segs.lastIndex &&
            _uiState.value.simulation.segmentProgress >= 0.99f
        ) {
            applySimulationPosition(0, 0f)
        } else if (_uiState.value.simulation.currentSegmentIndex < 0) {
            applySimulationPosition(0, 0f)
        }

        _uiState.update { it.copy(simulation = it.simulation.copy(isPlaying = true)) }

        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            while (_uiState.value.simulation.isPlaying) {
                val state = _uiState.value
                val segments = state.activeSegments
                if (segments.isEmpty()) break

                var idx = state.simulation.currentSegmentIndex.coerceIn(0, segments.lastIndex)
                val seg = segments[idx]
                val speed = state.simulation.speedMultiplier
                // Base segment playback duration scaled nicely for visual clarity
                val segDurationSec = max(0.18, seg.estimatedSeconds.coerceIn(0.15, 2.5))
                val frameMs = 33L
                val stepDelta = ((frameMs / 1000.0) * speed / segDurationSec).toFloat().coerceIn(0.02f, 1.0f)

                var nextProgress = state.simulation.segmentProgress + stepDelta
                if (nextProgress >= 1.0f) {
                    if (idx < segments.lastIndex) {
                        idx += 1
                        nextProgress = 0.0f
                    } else {
                        applySimulationPosition(idx, 1.0f, keepPlaying = false)
                        break
                    }
                }
                applySimulationPosition(idx, nextProgress, keepPlaying = true)
                delay(frameMs)
            }
        }
    }

    fun pauseSimulation() {
        playbackJob?.cancel()
        _uiState.update { it.copy(simulation = it.simulation.copy(isPlaying = false)) }
    }

    fun stopSimulation() {
        pauseSimulation()
        resetSimulationToEnd(showFullToolpath = true)
    }

    fun resetSimulationToStart() {
        pauseSimulation()
        val segs = _uiState.value.activeSegments
        if (segs.isEmpty()) return
        applySimulationPosition(0, 0f, keepPlaying = false)
    }

    fun resetSimulationToEnd(showFullToolpath: Boolean = true) {
        pauseSimulation()
        val segs = _uiState.value.activeSegments
        if (segs.isEmpty()) {
            val cfg = _uiState.value.activeConfig
            val stock = materialEngine.createInitialStock(cfg.barStockDiameterMm, cfg.barStockLengthMm)
            _uiState.update {
                it.copy(
                    simulation = it.simulation.copy(
                        isPlaying = false,
                        currentSegmentIndex = -1,
                        segmentProgress = 0f,
                        activeLineNumber = 1
                    ),
                    liveMaterialProfile = stock
                )
            }
            return
        }
        val targetIdx = if (showFullToolpath) segs.lastIndex else 0
        applySimulationPosition(targetIdx, 1.0f, keepPlaying = false)
    }

    fun stepNextBlock() {
        pauseSimulation()
        val segs = _uiState.value.activeSegments
        if (segs.isEmpty()) return
        val next = (_uiState.value.simulation.currentSegmentIndex + 1).coerceIn(0, segs.lastIndex)
        applySimulationPosition(next, 1.0f, keepPlaying = false)
    }

    fun stepPrevBlock() {
        pauseSimulation()
        val segs = _uiState.value.activeSegments
        if (segs.isEmpty()) return
        val prev = (_uiState.value.simulation.currentSegmentIndex - 1).coerceIn(0, segs.lastIndex)
        applySimulationPosition(prev, 1.0f, keepPlaying = false)
    }

    fun seekToSegment(index: Int) {
        pauseSimulation()
        val segs = _uiState.value.activeSegments
        if (segs.isEmpty()) return
        applySimulationPosition(index.coerceIn(0, segs.lastIndex), 1.0f, keepPlaying = false)
    }

    fun setSimulationSpeed(speed: Float) {
        _uiState.update {
            it.copy(simulation = it.simulation.copy(speedMultiplier = speed))
        }
        viewModelScope.launch {
            repository.updatePreferences { it.copy(defaultSimSpeed = speed) }
        }
    }

    private fun applySimulationPosition(
        segmentIndex: Int,
        progress: Float,
        keepPlaying: Boolean = _uiState.value.simulation.isPlaying
    ) {
        val state = _uiState.value
        val segs = state.activeSegments
        if (segs.isEmpty() || segmentIndex !in segs.indices) return

        val seg = segs[segmentIndex]
        val p = progress.coerceIn(0f, 1f).toDouble()

        val (interpZ, interpX) = if (seg.arcPoints.size >= 2) {
            val fIdx = p * seg.arcPoints.lastIndex
            val i0 = fIdx.toInt().coerceIn(0, seg.arcPoints.lastIndex)
            val i1 = (i0 + 1).coerceIn(0, seg.arcPoints.lastIndex)
            val localT = fIdx - i0
            val z0 = seg.arcPoints[i0].first
            val x0 = seg.arcPoints[i0].second
            val z1 = seg.arcPoints[i1].first
            val x1 = seg.arcPoints[i1].second
            (z0 + (z1 - z0) * localT) to (x0 + (x1 - x0) * localT)
        } else {
            (seg.startZ + (seg.endZ - seg.startZ) * p) to (seg.startX + (seg.endX - seg.startX) * p)
        }
        val interpY = seg.startY + (seg.endY - seg.startY) * p
        val interpC = seg.startC + (seg.endC - seg.startC) * p

        val prevAxis = state.simulation.currentPosition
        val updatedAxis = if (state.activePath == MachinePath.PATH1) {
            prevAxis.copy(x1 = interpX, y1 = interpY, z1 = interpZ, c1 = interpC)
        } else {
            prevAxis.copy(x2 = interpX, z2 = interpZ, c2 = interpC)
        }

        val build = state.activeBuildResult
        val barDia = build?.effectiveBarDiameterMm ?: state.activeConfig.barStockDiameterMm
        val barLen = max(state.activeConfig.barStockLengthMm, (build?.effectivePartLengthMm ?: 40.0) + 4.0)

        val matOut = materialEngine.evaluateMaterial(
            segments = segs,
            tools = state.tools,
            barDiameterMm = barDia,
            barLengthMm = barLen,
            upToSegmentIndex = segmentIndex,
            segmentProgress = progress,
            detectCollisions = false
        )

        _uiState.update { st ->
            st.copy(
                simulation = SimulationSnapshot(
                    isPlaying = keepPlaying,
                    speedMultiplier = st.simulation.speedMultiplier,
                    currentSegmentIndex = segmentIndex,
                    segmentProgress = progress,
                    activeLineNumber = seg.lineNumber,
                    currentPosition = updatedAxis,
                    activeToolNumber = seg.toolNumber,
                    activeWearOffset = seg.wearOffsetNumber,
                    currentFeedRate = seg.feedRate,
                    currentFeedMode = seg.feedMode,
                    currentSpindleRpm = seg.spindleRpm,
                    currentSpindleDir = seg.spindleDirection,
                    currentMotionType = seg.motionType,
                    currentPlane = seg.workPlane,
                    currentCompMode = seg.compensationMode,
                    activeMaterialOperation = seg.materialOperation,
                    activeNon2DNotice = matOut.profile.activeNon2DNotice
                ),
                liveMaterialProfile = matOut.profile
            )
        }
    }

    // --- Tool Library Actions ---

    fun toggleToolVisibility(tool: ToolDefinition) {
        viewModelScope.launch {
            repository.updateTool(tool.copy(isVisible = !tool.isVisible))
        }
    }

    fun toggleToolCompare(tool: ToolDefinition) {
        viewModelScope.launch {
            val nextCompared = !tool.isCompared
            repository.updateTool(tool.copy(isCompared = nextCompared, isVisible = if (nextCompared) true else tool.isVisible))
            val anyCompared = _uiState.value.tools.any { if (it.id == tool.id) nextCompared else it.isCompared }
            _uiState.update { it.copy(compareModeEnabled = anyCompared) }
        }
    }

    fun showAllTools() {
        viewModelScope.launch {
            repository.setAllToolsVisibility(true)
            _uiState.update { it.copy(highlightActiveToolOnly = false) }
        }
    }

    fun hideAllTools() {
        viewModelScope.launch {
            repository.setAllToolsVisibility(false)
            _uiState.update { it.copy(highlightActiveToolOnly = false) }
        }
    }

    fun setCompareMode(enabled: Boolean) {
        _uiState.update { it.copy(compareModeEnabled = enabled) }
        if (!enabled) {
            viewModelScope.launch { repository.clearAllToolComparisons() }
        }
    }

    fun toggleHighlightActiveToolOnly() {
        _uiState.update { it.copy(highlightActiveToolOnly = !it.highlightActiveToolOnly) }
    }

    fun saveToolEdits(updatedTool: ToolDefinition) {
        viewModelScope.launch {
            repository.updateTool(updatedTool)
            _uiState.update { it.copy(statusBannerMessage = "Offset & geometri ${updatedTool.formattedCode} diperbarui") }
        }
    }

    // --- Machine & Display Settings ---

    fun selectMachinePreset(preset: MachineConfig) {
        viewModelScope.launch {
            repository.selectMachinePreset(preset.id, preset.gangStations)
            _uiState.update { it.copy(statusBannerMessage = "Preset aktif: ${preset.name}") }
        }
    }

    fun updateActiveMachineConfig(transform: (MachineConfig) -> MachineConfig) {
        val updated = transform(_uiState.value.activeConfig)
        viewModelScope.launch {
            repository.updateMachineConfig(updated)
        }
    }

    fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        viewModelScope.launch {
            repository.updatePreferences(transform)
        }
    }

    fun exportMachineConfigJson(): String {
        val s = _uiState.value
        return repository.exportConfigToJson(s.activeConfig, s.tools)
    }

    fun importMachineConfigJson(jsonText: String) {
        viewModelScope.launch {
            val res = repository.importConfigFromJson(jsonText)
            val msg = res.getOrElse { "Gagal impor JSON: ${it.message}" }
            _uiState.update { it.copy(statusBannerMessage = msg) }
        }
    }

    fun resetFactoryDatabase() {
        viewModelScope.launch {
            repository.resetFactoryDatabase()
            _uiState.update { it.copy(statusBannerMessage = "Database konfigurasi pabrik STAR SB-20R dipulihkan") }
        }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
