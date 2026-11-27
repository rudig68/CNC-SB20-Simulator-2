package com.example

import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.StudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.editor.GCodeEditorScreen
import com.example.ui.settings.MachineSettingsScreen
import com.example.ui.simulator.SimulatorScreen
import com.example.ui.theme.CncBackground
import com.example.ui.theme.CncBlueContainer
import com.example.ui.theme.CncBluePrimary
import com.example.ui.theme.CncPanel
import com.example.ui.theme.CncTextSecondary
import com.example.ui.theme.StarSb20Theme
import com.example.ui.tools.ToolLibraryScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            StarSb20Theme {
                StarSb20StudioApp()
            }
        }
    }
}

private data class NavItem(
    val screen: StudioScreen,
    val labelRes: Int,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
)

private val NAV_ITEMS = listOf(
    NavItem(StudioScreen.DASHBOARD, R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavItem(StudioScreen.EDITOR, R.string.nav_editor, Icons.Filled.Code, Icons.Outlined.Code),
    NavItem(StudioScreen.SIMULATOR, R.string.nav_simulator, Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle),
    NavItem(StudioScreen.TOOLS, R.string.nav_tools, Icons.Filled.Build, Icons.Outlined.Build),
    NavItem(StudioScreen.SETTINGS, R.string.nav_settings, Icons.Filled.Tune, Icons.Outlined.Tune)
)

@Composable
fun StarSb20StudioApp(
    viewModel: StudioViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusBanner()
    }

    // Zero-permission Storage Access Framework launchers for .NC / .TXT / .GCODE & JSON configs
    val openGCodeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val fileName = resolveDisplayName(context, uri) ?: "program.nc"
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                viewModel.importGCodeFromFile(fileName, text)
                viewModel.navigateTo(StudioScreen.EDITOR)
            }.onFailure {
                viewModel.showStatusMessage("Gagal membuka file: ${it.message}")
            }
        }
    }

    val exportGCodeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                    writer.write(uiState.activeCodeText)
                }
                viewModel.showStatusMessage("Program berhasil diekspor (${uiState.activePath.label})")
            }.onFailure {
                viewModel.showStatusMessage("Gagal mengekspor file: ${it.message}")
            }
        }
    }

    val importConfigJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                viewModel.importMachineConfigJson(jsonText)
            }.onFailure {
                viewModel.showStatusMessage("Gagal membaca JSON: ${it.message}")
            }
        }
    }

    val exportConfigJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val json = viewModel.exportMachineConfigJson()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                viewModel.showStatusMessage("Konfigurasi JSON STAR SB-20R berhasil diekspor")
            }.onFailure {
                viewModel.showStatusMessage("Gagal mengekspor JSON: ${it.message}")
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CncBackground)
    ) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = CncBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = CncPanel) {
                        NAV_ITEMS.forEach { item ->
                            val selected = uiState.currentScreen == item.screen
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.screen) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.filledIcon else item.outlinedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CncBluePrimary,
                                    selectedTextColor = CncBluePrimary,
                                    indicatorColor = CncBlueContainer,
                                    unselectedIconColor = CncTextSecondary,
                                    unselectedTextColor = CncTextSecondary
                                ),
                                modifier = Modifier.testTag("nav_bottom_${item.screen.routeId}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = CncPanel,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = uiState.currentScreen == item.screen
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.screen) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.filledIcon else item.outlinedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CncBluePrimary,
                                    selectedTextColor = CncBluePrimary,
                                    indicatorColor = CncBlueContainer,
                                    unselectedIconColor = CncTextSecondary,
                                    unselectedTextColor = CncTextSecondary
                                ),
                                modifier = Modifier.testTag("nav_rail_${item.screen.routeId}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (uiState.currentScreen) {
                        StudioScreen.DASHBOARD -> DashboardScreen(
                            uiState = uiState,
                            onOpenGCodeFile = { openGCodeLauncher.launch(arrayOf("*/*")) },
                            onNavigate = viewModel::navigateTo,
                            onOpenProgram = viewModel::openProgram,
                            onNewProgram = viewModel::createNewBlankProgram,
                            onDeleteProgram = viewModel::deleteProgram
                        )
                        StudioScreen.EDITOR -> GCodeEditorScreen(
                            uiState = uiState,
                            onSelectPath = viewModel::selectPath,
                            onCodeChanged = viewModel::updateActiveCode,
                            onOpenFile = { openGCodeLauncher.launch(arrayOf("*/*")) },
                            onExportFile = {
                                val safeName = uiState.activeProgramTitle.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32)
                                exportGCodeLauncher.launch("${safeName}_${uiState.activePath.name}.nc")
                            },
                            onSaveProgram = viewModel::saveCurrentProgram,
                            onValidate = { viewModel.validateNow() },
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onClearJumpRequest = viewModel::clearJumpToLineRequest,
                            onStartSimulation = { viewModel.navigateTo(StudioScreen.SIMULATOR) },
                            onBack = { viewModel.navigateBack() }
                        )
                        StudioScreen.SIMULATOR -> SimulatorScreen(
                            uiState = uiState,
                            onSelectPath = viewModel::selectPath,
                            onPlay = viewModel::playSimulation,
                            onPause = viewModel::pauseSimulation,
                            onStop = viewModel::stopSimulation,
                            onResetStart = viewModel::resetSimulationToStart,
                            onPrevBlock = viewModel::stepPrevBlock,
                            onNextBlock = viewModel::stepNextBlock,
                            onSeekSegment = viewModel::seekToSegment,
                            onSpeedSelected = viewModel::setSimulationSpeed,
                            onToggleGrid = { viewModel.updatePreferences { it.copy(showGrid = !it.showGrid) } },
                            onToggleToolpath = { viewModel.updatePreferences { it.copy(showToolpath = !it.showToolpath) } },
                            onToggleMaterial = { viewModel.updatePreferences { it.copy(showMaterial = !it.showMaterial) } },
                            onBack = { viewModel.navigateBack() }
                        )
                        StudioScreen.TOOLS -> ToolLibraryScreen(
                            uiState = uiState,
                            onToggleToolVisibility = viewModel::toggleToolVisibility,
                            onToggleToolCompare = viewModel::toggleToolCompare,
                            onShowAllTools = viewModel::showAllTools,
                            onHideAllTools = viewModel::hideAllTools,
                            onToggleHighlightActive = viewModel::toggleHighlightActiveToolOnly,
                            onToggleCompareMode = viewModel::setCompareMode,
                            onToggleToolpath = { viewModel.updatePreferences { it.copy(showToolpath = !it.showToolpath) } },
                            onSaveToolEdits = viewModel::saveToolEdits,
                            onOpenSimulator = { viewModel.navigateTo(StudioScreen.SIMULATOR) },
                            onBack = { viewModel.navigateBack() }
                        )
                        StudioScreen.SETTINGS -> MachineSettingsScreen(
                            uiState = uiState,
                            onSelectPreset = viewModel::selectMachinePreset,
                            onUpdateConfig = viewModel::updateActiveMachineConfig,
                            onUpdatePrefs = viewModel::updatePreferences,
                            onExportConfigJson = { exportConfigJsonLauncher.launch("star_sb20r_config.json") },
                            onImportConfigJson = { importConfigJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                            onResetFactory = viewModel::resetFactoryDatabase,
                            onBack = { viewModel.navigateBack() }
                        )
                    }
                }
            }
        }
    }
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}
