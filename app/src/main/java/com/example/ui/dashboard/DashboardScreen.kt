package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.GCodeProgramSummary
import com.example.ui.StudioScreen
import com.example.ui.StudioUiState
import com.example.ui.components.SafetyDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StarSb20LogoMark
import com.example.ui.components.StatusPill
import com.example.ui.theme.CncBluePrimary
import com.example.ui.theme.CncBorder
import com.example.ui.theme.CncGreenNormal
import com.example.ui.theme.CncMonoLarge
import com.example.ui.theme.CncMonoSmall
import com.example.ui.theme.CncOrangeActive
import com.example.ui.theme.CncPanel
import com.example.ui.theme.CncPanelElevated
import com.example.ui.theme.CncRedAlarm
import com.example.ui.theme.CncTextSecondary
import com.example.ui.theme.CncYellowArc

@Composable
fun DashboardScreen(
    uiState: StudioUiState,
    onOpenGCodeFile: () -> Unit,
    onNavigate: (StudioScreen) -> Unit,
    onOpenProgram: (GCodeProgramSummary, StudioScreen) -> Unit,
    onNewProgram: () -> Unit,
    onDeleteProgram: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeReport = uiState.activeBuildResult?.report
    val totalAlarms = (uiState.path1Result?.report?.alarmCount ?: 0) +
        (uiState.path2Result?.report?.alarmCount ?: 0)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Hero Header Card — Logo, Machine Model, Status
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp),
                colors = CardDefaults.cardColors(containerColor = CncPanel),
                border = BorderStroke(1.dp, CncBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            StarSb20LogoMark(size = 48.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.machine_model_title) + " • " +
                                        stringResource(R.string.control_system_label),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CncBluePrimary
                                )
                            }
                        }
                        StatusPill(
                            label = if (totalAlarms > 0) "ALARM ($totalAlarms)" else stringResource(R.string.status_offline_ready),
                            color = if (totalAlarms > 0) CncRedAlarm else CncGreenNormal
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Telemetry Summary Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "KONFIGURASI",
                            value = if (uiState.activeConfig.isGuideBush) "GB 205mm" else "NGB 50mm",
                            sub = "${uiState.activeConfig.gangStations}-Sta [${uiState.activeConfig.gangHolderCode}]",
                            accent = CncBluePrimary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "PROGRAM",
                            value = "${uiState.programs.size}",
                            sub = "Tersimpan Lokal",
                            accent = CncGreenNormal,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "BAR STOCK",
                            value = "Ø${"%.1f".format(uiState.activeConfig.barStockDiameterMm)}",
                            sub = "L=${"%.0f".format(uiState.activeConfig.barStockLengthMm)} mm",
                            accent = CncOrangeActive,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Safety Learning Disclaimer
        item {
            SafetyDisclaimerBanner(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp)
            )
        }

        // 3. Quick Action Grid (Open G-Code, Start Simulation, Tool Library, Machine Config)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Aksi Cepat Operator",
                    subtitle = "Program aktif: ${uiState.activeProgramTitle}"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        title = stringResource(R.string.action_open_gcode),
                        subtitle = ".NC / .TXT / .GCODE",
                        icon = Icons.Filled.FolderOpen,
                        accent = CncBluePrimary,
                        testTag = "btn_dashboard_open_gcode",
                        onClick = onOpenGCodeFile,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionCard(
                        title = stringResource(R.string.action_start_simulation),
                        subtitle = "${activeReport?.totalBlocks ?: 0} blok siap jalan",
                        icon = Icons.Filled.PlayArrow,
                        accent = CncGreenNormal,
                        testTag = "btn_dashboard_start_sim",
                        onClick = { onNavigate(StudioScreen.SIMULATOR) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        title = stringResource(R.string.action_tool_library),
                        subtitle = "${uiState.tools.size} tool SB-20R",
                        icon = Icons.Filled.Build,
                        accent = CncOrangeActive,
                        testTag = "btn_dashboard_tool_library",
                        onClick = { onNavigate(StudioScreen.TOOLS) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionCard(
                        title = stringResource(R.string.action_machine_config),
                        subtitle = "Stroke, Soft OT, Unit",
                        icon = Icons.Filled.Tune,
                        accent = CncYellowArc,
                        testTag = "btn_dashboard_machine_config",
                        onClick = { onNavigate(StudioScreen.SETTINGS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Recent Programs Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionHeader(
                    title = "Recent Programs (Offline Room DB)",
                    subtitle = "Termasuk Test Piece resmi manual O1234 & latihan dasar",
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        onNewProgram()
                        onNavigate(StudioScreen.EDITOR)
                    },
                    modifier = Modifier.testTag("btn_dashboard_new_program")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Buat program baru", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Baru")
                }
            }
        }

        // 5. Recent Programs List
        items(uiState.programs, key = { it.id }) { program ->
            val isActive = program.id == uiState.activeProgramId
            ProgramCard(
                program = program,
                isActive = isActive,
                onEdit = { onOpenProgram(program, StudioScreen.EDITOR) },
                onSimulate = { onOpenProgram(program, StudioScreen.SIMULATOR) },
                onDelete = { onDeleteProgram(program.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp)
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = CncPanelElevated,
        border = BorderStroke(1.dp, CncBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CncTextSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = CncMonoLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = CncTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(84.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = CncPanel,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CncTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProgramCard(
    program: GCodeProgramSummary,
    isActive: Boolean,
    onEdit: () -> Unit,
    onSimulate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.testTag("program_card_${program.id}"),
        colors = CardDefaults.cardColors(containerColor = if (isActive) CncPanelElevated else CncPanel),
        border = BorderStroke(1.dp, if (isActive) CncBluePrimary else CncBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PrecisionManufacturing,
                        contentDescription = null,
                        tint = if (isActive) CncBluePrimary else CncTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = program.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isActive) {
                    StatusPill(label = "AKTIF", color = CncBluePrimary)
                } else if (program.isBuiltInSample) {
                    StatusPill(label = "SAMPLE", color = CncGreenNormal)
                }
            }

            if (program.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = program.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = CncTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ø${"%.1f".format(program.barDiameterMm)} mm • L=${"%.0f".format(program.barLengthMm)} mm • Dual-Path",
                    style = CncMonoSmall,
                    color = CncTextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Filled.Code, contentDescription = "Edit G-Code", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit")
                    }
                    TextButton(onClick = onSimulate) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Simulasikan program",
                            tint = CncGreenNormal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Simulasi", color = CncGreenNormal)
                    }
                    if (!program.isBuiltInSample) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Hapus program",
                                tint = CncRedAlarm,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
