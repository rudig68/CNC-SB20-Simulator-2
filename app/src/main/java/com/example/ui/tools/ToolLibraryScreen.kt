package com.example.ui.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ToolCategory
import com.example.domain.model.ToolDefinition
import com.example.ui.StudioUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CncBackground
import com.example.ui.theme.CncBluePrimary
import com.example.ui.theme.CncBorder
import com.example.ui.theme.CncGreenNormal
import com.example.ui.theme.CncMonoLarge
import com.example.ui.theme.CncMonoSmall
import com.example.ui.theme.CncOrangeActive
import com.example.ui.theme.CncPanel
import com.example.ui.theme.CncPanelElevated
import com.example.ui.theme.CncTextSecondary
import com.example.ui.theme.ToolComparePalette
import kotlin.math.abs

@Composable
fun ToolLibraryScreen(
    uiState: StudioUiState,
    onToggleToolVisibility: (ToolDefinition) -> Unit,
    onToggleToolCompare: (ToolDefinition) -> Unit,
    onShowAllTools: () -> Unit,
    onHideAllTools: () -> Unit,
    onToggleHighlightActive: () -> Unit,
    onToggleCompareMode: (Boolean) -> Unit,
    onToggleToolpath: () -> Unit,
    onSaveToolEdits: (ToolDefinition) -> Unit,
    onOpenSimulator: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var selectedCategory by remember { mutableStateOf<ToolCategory?>(null) }
    var editingTool by remember { mutableStateOf<ToolDefinition?>(null) }

    val usedToolsSet = remember(uiState.path1Result, uiState.path2Result) {
        (uiState.path1Result?.report?.usedTools.orEmpty() +
            uiState.path2Result?.report?.usedTools.orEmpty()).toSet()
    }

    val filteredTools = remember(uiState.tools, selectedCategory) {
        if (selectedCategory == null) uiState.tools
        else uiState.tools.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CncBackground)
            .testTag("tool_library_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Tool Library STAR SB-20R",
                        subtitle = "Active Tool: T${uiState.simulation.activeToolNumber} • ${uiState.activeConfig.gangStations}-Station [${uiState.activeConfig.gangHolderCode}]",
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenSimulator,
                        modifier = Modifier.testTag("btn_tools_view_sim")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Lihat di Simulator", tint = CncGreenNormal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Lihat 2D", color = CncGreenNormal)
                    }
                }

                // Batch Visibility & Comparison Action Bar
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CncPanel,
                    border = BorderStroke(1.dp, CncBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = onShowAllTools,
                            label = { Text("Show All") },
                            leadingIcon = { Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("btn_tools_show_all")
                        )
                        FilterChip(
                            selected = false,
                            onClick = onHideAllTools,
                            label = { Text("Hide All") },
                            leadingIcon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("btn_tools_hide_all")
                        )
                        FilterChip(
                            selected = uiState.highlightActiveToolOnly,
                            onClick = onToggleHighlightActive,
                            label = { Text("Active Only") },
                            leadingIcon = { Icon(Icons.Filled.FilterCenterFocus, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CncOrangeActive.copy(alpha = 0.25f)),
                            modifier = Modifier.testTag("btn_tools_highlight_active")
                        )
                        FilterChip(
                            selected = uiState.compareModeEnabled,
                            onClick = { onToggleCompareMode(!uiState.compareModeEnabled) },
                            label = { Text("Compare Toolpath") },
                            leadingIcon = { Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CncBluePrimary.copy(alpha = 0.25f)),
                            modifier = Modifier.testTag("btn_tools_compare_mode")
                        )
                        FilterChip(
                            selected = uiState.preferences.showToolpath,
                            onClick = onToggleToolpath,
                            label = { Text(if (uiState.preferences.showToolpath) "Path: ON" else "Path: OFF") },
                            leadingIcon = { Icon(Icons.Filled.Timeline, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("btn_tools_toggle_path")
                        )
                    }
                }

                // Station Category Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Semua (${uiState.tools.size})") }
                    )
                    ToolCategory.entries.forEach { cat ->
                        val count = uiState.tools.count { it.category == cat }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.label} ($count)") }
                        )
                    }
                }
            }
        }

        items(filteredTools, key = { it.toolNumber }) { tool ->
            val isActive = tool.toolNumber == uiState.simulation.activeToolNumber
            val isUsedInProgram = tool.toolNumber in usedToolsSet
            ToolCard(
                tool = tool,
                isActive = isActive,
                isUsedInProgram = isUsedInProgram,
                onToggleVisible = { onToggleToolVisibility(tool) },
                onToggleCompare = { onToggleToolCompare(tool) },
                onEdit = { editingTool = tool },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp)
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    editingTool?.let { tool ->
        EditToolDialog(
            tool = tool,
            onDismiss = { editingTool = null },
            onSave = { updated ->
                onSaveToolEdits(updated)
                editingTool = null
            }
        )
    }
}

@Composable
private fun ToolCard(
    tool: ToolDefinition,
    isActive: Boolean,
    isUsedInProgram: Boolean,
    onToggleVisible: () -> Unit,
    onToggleCompare: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val swatchColor = ToolComparePalette[abs(tool.colorIndex) % ToolComparePalette.size]

    Card(
        modifier = modifier.testTag("tool_card_${tool.toolNumber}"),
        colors = CardDefaults.cardColors(containerColor = if (isActive) CncPanelElevated else CncPanel),
        border = BorderStroke(
            width = if (isActive || tool.isCompared) 1.5.dp else 1.dp,
            color = when {
                isActive -> CncOrangeActive
                tool.isCompared -> swatchColor
                else -> CncBorder
            }
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tool.formattedCode,
                        style = CncMonoLarge,
                        color = if (isActive) CncOrangeActive else CncBluePrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tool.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isActive) {
                        StatusPill("AKTIF", CncOrangeActive)
                    } else if (isUsedInProgram) {
                        StatusPill("DIPAKAI", CncGreenNormal)
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit offset ${tool.formattedCode}", tint = CncBluePrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Text(
                text = "${tool.type.label} • ${tool.holderPosition} • ${tool.geometrySummary}",
                style = MaterialTheme.typography.bodySmall,
                color = CncTextSecondary
            )

            // Offset & Nose Geometry Strip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CncBackground.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Offset X:${"%.3f".format(tool.geomOffsetX + tool.wearOffsetX)}  Z:${"%.3f".format(tool.geomOffsetZ + tool.wearOffsetZ)}",
                        style = CncMonoSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "R=${"%.2f".format(tool.noseRadiusMm)}  Nose:${tool.imaginaryNoseOrientation}  W:${"%.1f".format(tool.cutWidthMm)}",
                        style = CncMonoSmall,
                        color = CncTextSecondary
                    )
                }
            }

            // Individual Tool Visibility & Compare Switches
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tampilkan Lintasan", style = MaterialTheme.typography.bodySmall, color = CncTextSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = tool.isVisible,
                        onCheckedChange = { onToggleVisible() },
                        modifier = Modifier.testTag("switch_tool_visible_${tool.toolNumber}")
                    )
                }
                FilterChip(
                    selected = tool.isCompared,
                    onClick = onToggleCompare,
                    label = { Text(if (tool.isCompared) "Dibandingkan" else "Bandingkan") },
                    leadingIcon = { Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = swatchColor.copy(alpha = 0.25f)),
                    modifier = Modifier.testTag("btn_tool_compare_${tool.toolNumber}")
                )
            }
        }
    }
}

@Composable
private fun EditToolDialog(
    tool: ToolDefinition,
    onDismiss: () -> Unit,
    onSave: (ToolDefinition) -> Unit
) {
    var name by remember { mutableStateOf(tool.name) }
    var geomX by remember { mutableStateOf(tool.geomOffsetX.toString()) }
    var geomZ by remember { mutableStateOf(tool.geomOffsetZ.toString()) }
    var wearX by remember { mutableStateOf(tool.wearOffsetX.toString()) }
    var wearZ by remember { mutableStateOf(tool.wearOffsetZ.toString()) }
    var noseR by remember { mutableStateOf(tool.noseRadiusMm.toString()) }
    var noseOrient by remember { mutableStateOf(tool.imaginaryNoseOrientation.toString()) }
    var cutWidth by remember { mutableStateOf(tool.cutWidthMm.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CncPanel,
        title = { Text("Edit ${tool.formattedCode} (${tool.holderPosition})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Tool") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = geomX, onValueChange = { geomX = it }, label = { Text("Geom X (mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = geomZ, onValueChange = { geomZ = it }, label = { Text("Geom Z (mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wearX, onValueChange = { wearX = it }, label = { Text("Wear X (mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = wearZ, onValueChange = { wearZ = it }, label = { Text("Wear Z (mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = noseR, onValueChange = { noseR = it }, label = { Text("Nose R") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = noseOrient, onValueChange = { noseOrient = it }, label = { Text("Orient (0-9)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cutWidth, onValueChange = { cutWidth = it }, label = { Text("Width/Ø") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        tool.copy(
                            name = name.ifBlank { tool.name },
                            geomOffsetX = geomX.toDoubleOrNull() ?: tool.geomOffsetX,
                            geomOffsetZ = geomZ.toDoubleOrNull() ?: tool.geomOffsetZ,
                            wearOffsetX = wearX.toDoubleOrNull() ?: tool.wearOffsetX,
                            wearOffsetZ = wearZ.toDoubleOrNull() ?: tool.wearOffsetZ,
                            noseRadiusMm = noseR.toDoubleOrNull()?.coerceIn(0.0, 5.0) ?: tool.noseRadiusMm,
                            imaginaryNoseOrientation = noseOrient.toIntOrNull()?.coerceIn(0, 9) ?: tool.imaginaryNoseOrientation,
                            cutWidthMm = cutWidth.toDoubleOrNull()?.coerceIn(0.1, 20.0) ?: tool.cutWidthMm
                        )
                    )
                }
            ) { Text("Simpan", color = CncBluePrimary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
