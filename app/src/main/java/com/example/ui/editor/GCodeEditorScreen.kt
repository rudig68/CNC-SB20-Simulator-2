package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.domain.model.CodeOrigin
import com.example.domain.model.DiagnosticSeverity
import com.example.domain.model.MachinePath
import com.example.domain.model.ProgramAnalysisReport
import com.example.domain.model.Sb20rManualCatalog
import com.example.ui.StudioUiState
import com.example.ui.components.PathSwitcherBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.CncBackground
import com.example.ui.theme.CncBluePrimary
import com.example.ui.theme.CncBorder
import com.example.ui.theme.CncGreenNormal
import com.example.ui.theme.CncMonoMedium
import com.example.ui.theme.CncMonoSmall
import com.example.ui.theme.CncOrangeActive
import com.example.ui.theme.CncPanel
import com.example.ui.theme.CncPanelElevated
import com.example.ui.theme.CncPanelSubtle
import com.example.ui.theme.CncPurpleStar
import com.example.ui.theme.CncRedAlarm
import com.example.ui.theme.CncTextMuted
import com.example.ui.theme.CncTextPrimary
import com.example.ui.theme.CncTextSecondary
import com.example.ui.theme.CncYellowArc
import kotlinx.coroutines.launch

@Composable
fun GCodeEditorScreen(
    uiState: StudioUiState,
    onSelectPath: (MachinePath) -> Unit,
    onCodeChanged: (String) -> Unit,
    onOpenFile: () -> Unit,
    onExportFile: () -> Unit,
    onSaveProgram: (String) -> Unit,
    onValidate: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearJumpRequest: () -> Unit,
    onStartSimulation: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val clipboardManager = LocalClipboardManager.current
    var isEditMode by remember { mutableStateOf(false) }
    var showAnalyzerDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveTitleInput by remember(uiState.activeProgramTitle) { mutableStateOf(uiState.activeProgramTitle) }

    val lines = remember(uiState.activeCodeText) { uiState.activeCodeText.lines() }
    val report = uiState.activeBuildResult?.report
    val diagByLine = remember(report) { report?.diagnostics?.groupBy { it.lineNumber }.orEmpty() }
    val listState = rememberLazyListState()

    val searchQuery = uiState.editorSearchQuery
    val matchedLineIndices = remember(lines, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else lines.mapIndexedNotNull { idx, text ->
            if (text.contains(searchQuery, ignoreCase = true)) idx else null
        }
    }

    LaunchedEffect(uiState.jumpToLineRequest) {
        val target = uiState.jumpToLineRequest ?: return@LaunchedEffect
        isEditMode = false
        val idx = (target - 1).coerceIn(0, (lines.size - 1).coerceAtLeast(0))
        listState.animateScrollToItem(idx)
        onClearJumpRequest()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CncBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("gcode_editor_screen"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Header + Dual-Path Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.activeProgramTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${lines.size} baris • ${report?.totalBlocks ?: 0} blok aktif • ${uiState.activePath.axesLabel}",
                    style = CncMonoSmall,
                    color = CncTextSecondary
                )
            }
            if (report != null) {
                StatusPill(
                    label = report.statusLabel,
                    color = when {
                        report.alarmCount > 0 -> CncRedAlarm
                        report.warningCount > 0 -> CncYellowArc
                        else -> CncGreenNormal
                    },
                    modifier = Modifier
                        .clickable { showAnalyzerDialog = true }
                        .testTag("editor_status_pill")
                )
            }
        }

        PathSwitcherBar(
            activePath = uiState.activePath,
            onSelectPath = onSelectPath,
            modifier = Modifier.fillMaxWidth()
        )

        // Action Toolbar (Open, Paste, Edit/Inspect Toggle, Validate, Save, Export, Sim)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = CncPanel,
            border = BorderStroke(1.dp, CncBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onOpenFile, modifier = Modifier.testTag("btn_editor_open")) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "Buka file G-code", tint = CncBluePrimary)
                }
                IconButton(
                    onClick = {
                        val pasted = clipboardManager.getText()?.text
                        if (!pasted.isNullOrBlank()) {
                            onCodeChanged(pasted)
                        }
                    },
                    modifier = Modifier.testTag("btn_editor_paste")
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = "Tempel program G-code", tint = CncTextPrimary)
                }
                IconButton(
                    onClick = { isEditMode = !isEditMode },
                    modifier = Modifier.testTag("btn_editor_toggle_edit")
                ) {
                    Icon(
                        imageVector = if (isEditMode) Icons.Filled.Visibility else Icons.Filled.Edit,
                        contentDescription = if (isEditMode) "Mode Syntax Highlight" else "Mode Edit Teks",
                        tint = if (isEditMode) CncOrangeActive else CncBluePrimary
                    )
                }
                IconButton(
                    onClick = {
                        onValidate()
                        showAnalyzerDialog = true
                    },
                    modifier = Modifier.testTag("btn_editor_validate")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "Validasi & Analisis program", tint = CncGreenNormal)
                }
                IconButton(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier.testTag("btn_editor_save")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Simpan ke database", tint = CncTextPrimary)
                }
                IconButton(
                    onClick = onExportFile,
                    modifier = Modifier.testTag("btn_editor_export")
                ) {
                    Icon(Icons.Filled.FileDownload, contentDescription = "Export file G-code", tint = CncTextPrimary)
                }
                IconButton(
                    onClick = onStartSimulation,
                    modifier = Modifier.testTag("btn_editor_run_sim")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Mulai simulasi 2D", tint = CncOrangeActive)
                }
            }
        }

        // Search Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_search_input"),
                placeholder = { Text("Cari kode (mis. T200, G92, M82)...", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Cari kode", modifier = Modifier.size(18.dp)) },
                singleLine = true,
                textStyle = CncMonoSmall.copy(color = CncTextPrimary)
            )
            if (searchQuery.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CncPanelElevated,
                    border = BorderStroke(1.dp, CncBorder)
                ) {
                    Text(
                        text = "${matchedLineIndices.size} cocok",
                        style = CncMonoSmall,
                        color = CncBluePrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Main Code Area: Syntax-Highlighted Line-Numbered Inspector OR Raw Editable Text Field
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(10.dp),
            color = CncPanelSubtle,
            border = BorderStroke(1.dp, if (isEditMode) CncOrangeActive else CncBorder)
        ) {
            if (isEditMode) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CncPanel)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MODE EDIT LANGSUNG (${uiState.activePath.label})",
                            style = CncMonoSmall,
                            color = CncOrangeActive,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { isEditMode = false }) {
                            Text("Selesai & Highlight", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    BasicTextField(
                        value = uiState.activeCodeText,
                        onValueChange = onCodeChanged,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .testTag("gcode_raw_text_field"),
                        textStyle = CncMonoMedium.copy(color = CncTextPrimary),
                        cursorBrush = SolidColor(CncBluePrimary)
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("gcode_highlighted_list"),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    itemsIndexed(lines) { index, lineText ->
                        val lineNo = index + 1
                        val isActiveSimLine = uiState.simulation.activeLineNumber == lineNo
                        val lineDiags = diagByLine[lineNo].orEmpty()
                        val hasAlarm = lineDiags.any { it.severity == DiagnosticSeverity.ALARM }
                        val hasWarn = lineDiags.any { it.severity == DiagnosticSeverity.WARNING }
                        val isSearchMatch = searchQuery.isNotBlank() && lineText.contains(searchQuery, ignoreCase = true)

                        val rowBg = when {
                            isActiveSimLine -> CncOrangeActive.copy(alpha = 0.20f)
                            hasAlarm -> CncRedAlarm.copy(alpha = 0.16f)
                            isSearchMatch -> CncBluePrimary.copy(alpha = 0.18f)
                            hasWarn -> CncYellowArc.copy(alpha = 0.10f)
                            else -> Color.Transparent
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .clickable { isEditMode = true }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = lineNo.toString().padStart(3, ' '),
                                style = CncMonoSmall,
                                color = if (isActiveSimLine) CncOrangeActive else CncTextMuted,
                                fontWeight = if (isActiveSimLine) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.width(34.dp)
                            )
                            Text(
                                text = highlightGCodeLine(lineText),
                                style = CncMonoMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (hasAlarm) {
                                Icon(
                                    imageVector = Icons.Filled.Error,
                                    contentDescription = "Alarm pada baris $lineNo",
                                    tint = CncRedAlarm,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else if (hasWarn) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = "Peringatan pada baris $lineNo",
                                    tint = CncYellowArc,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Save Program Dialog
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = CncPanel,
            title = { Text("Simpan Program ke Room Database") },
            text = {
                OutlinedTextField(
                    value = saveTitleInput,
                    onValueChange = { saveTitleInput = it },
                    label = { Text("Nama Program") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveProgram(saveTitleInput)
                        showSaveDialog = false
                    }
                ) { Text("Simpan", color = CncBluePrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Batal") }
            }
        )
    }

    // Program Analyzer & Diagnostics Modal
    if (showAnalyzerDialog && report != null) {
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        ProgramAnalyzerDialog(
            report = report,
            onDismiss = { showAnalyzerDialog = false },
            onJumpToLine = { lineNo ->
                showAnalyzerDialog = false
                isEditMode = false
                val targetIdx = (lineNo - 1).coerceIn(0, (lines.size - 1).coerceAtLeast(0))
                scope.launch { listState.animateScrollToItem(targetIdx) }
                onClearJumpRequest()
            }
        )
    }
}

@Composable
fun ProgramAnalyzerDialog(
    report: ProgramAnalysisReport,
    onDismiss: () -> Unit,
    onJumpToLine: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CncPanel,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Program Analyzer (${report.path.label})", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CncPanelElevated,
                        border = BorderStroke(1.dp, CncBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Blok aktif: ${report.totalBlocks} / ${report.totalLines} baris", style = CncMonoSmall)
                            Text("G00: ${report.g00Count}  •  G01: ${report.g01Count}  •  G02: ${report.g02Count}  •  G03: ${report.g03Count}", style = CncMonoSmall, color = CncBluePrimary)
                            Text("Jarak Rapid: ${"%.2f".format(report.rapidDistanceMm)} mm  •  Cutting: ${"%.2f".format(report.cuttingDistanceMm)} mm", style = CncMonoSmall)
                            Text("Pergantian Tool: ${report.toolChangeCount} (${report.usedTools.joinToString { "T$it" }})", style = CncMonoSmall, color = CncOrangeActive)
                            Text("Estimasi Waktu Siklus: ${"%.1f".format(report.estimatedCycleSeconds)} detik", style = CncMonoSmall, color = CncGreenNormal)
                            Text("Rentang X: ${"%.2f".format(report.minX)}..${"%.2f".format(report.maxX)} mm | Z: ${"%.2f".format(report.minZ)}..${"%.2f".format(report.maxZ)} mm", style = CncMonoSmall, color = CncTextSecondary)
                        }
                    }
                }

                if (report.unknownCodes.isNotEmpty()) {
                    item {
                        Text(
                            text = "Kode Belum Terverifikasi: ${report.unknownCodes.joinToString()}",
                            style = CncMonoSmall,
                            color = CncYellowArc
                        )
                    }
                }

                if (report.diagnostics.isEmpty()) {
                    item {
                        StatusPill(label = "TIDAK ADA ALARM / ERROR SINTAKS", color = CncGreenNormal)
                    }
                } else {
                    items(report.diagnostics.size) { idx ->
                        val diag = report.diagnostics[idx]
                        val color = when (diag.severity) {
                            DiagnosticSeverity.ALARM -> CncRedAlarm
                            DiagnosticSeverity.WARNING -> CncYellowArc
                            DiagnosticSeverity.INFO -> CncBluePrimary
                        }
                        Surface(
                            onClick = { onJumpToLine(diag.lineNumber) },
                            shape = RoundedCornerShape(8.dp),
                            color = color.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Baris ${diag.lineNumber} • ${diag.code}", style = CncMonoSmall, color = color, fontWeight = FontWeight.Bold)
                                    Text(diag.origin.badge, style = CncMonoSmall, color = CncTextSecondary)
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(diag.message, style = MaterialTheme.typography.bodySmall, color = CncTextPrimary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup", color = CncBluePrimary) }
        }
    )
}

fun highlightGCodeLine(line: String): AnnotatedString = buildAnnotatedString {
    if (line.isEmpty()) return@buildAnnotatedString

    var i = 0
    while (i < line.length) {
        val ch = line[i]
        when {
            ch == '(' -> {
                val end = line.indexOf(')', i).let { if (it < 0) line.length else it + 1 }
                withStyle(SpanStyle(color = CncTextMuted)) {
                    append(line.substring(i, end))
                }
                i = end
            }
            ch == ';' -> {
                withStyle(SpanStyle(color = CncTextMuted)) {
                    append(line.substring(i))
                }
                i = line.length
            }
            ch == '#' -> {
                var j = i + 1
                while (j < line.length && (line[j].isDigit() || line[j] == '=' || line[j] == '.' || line[j] == '-')) j++
                withStyle(SpanStyle(color = CncPurpleStar, fontWeight = FontWeight.SemiBold)) {
                    append(line.substring(i, j))
                }
                i = j
            }
            ch.isLetter() -> {
                val upper = ch.uppercaseChar()
                var j = i + 1
                while (j < line.length && (line[j].isDigit() || line[j] == '.' || line[j] == '-' || line[j] == '+')) j++
                val token = line.substring(i, j)
                val num = token.drop(1).toDoubleOrNull()?.toInt()
                val styleColor = when (upper) {
                    'G' -> when (num?.let { Sb20rManualCatalog.classifyGCode(it) }) {
                        CodeOrigin.STAR_UNIQUE -> CncPurpleStar
                        CodeOrigin.UNKNOWN_NEED_VERIFICATION -> CncRedAlarm
                        else -> CncBluePrimary
                    }
                    'M' -> when (num?.let { Sb20rManualCatalog.classifyMCode(it) }) {
                        CodeOrigin.STAR_UNIQUE -> CncPurpleStar
                        CodeOrigin.UNKNOWN_NEED_VERIFICATION -> CncRedAlarm
                        else -> CncYellowArc
                    }
                    'T' -> CncOrangeActive
                    'X', 'Y', 'Z', 'C', 'U', 'V', 'W', 'H' -> CncGreenNormal
                    'F', 'S', 'I', 'J', 'K', 'R' -> Color(0xFF93C5FD)
                    'O', 'N' -> CncTextSecondary
                    else -> CncTextPrimary
                }
                withStyle(SpanStyle(color = styleColor, fontWeight = if (upper in setOf('G', 'M', 'T')) FontWeight.Bold else FontWeight.Normal)) {
                    append(token)
                }
                i = j
            }
            else -> {
                withStyle(SpanStyle(color = CncTextPrimary)) { append(ch) }
                i++
            }
        }
    }
}
