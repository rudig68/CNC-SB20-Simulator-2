package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.StudioPreferences
import com.example.domain.model.MachineConfig
import com.example.domain.model.Sb20rManualCatalog
import com.example.domain.model.UnitSystem
import com.example.ui.StudioUiState
import com.example.ui.components.SafetyDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CncBackground
import com.example.ui.theme.CncBluePrimary
import com.example.ui.theme.CncBorder
import com.example.ui.theme.CncGreenNormal
import com.example.ui.theme.CncMonoSmall
import com.example.ui.theme.CncOrangeActive
import com.example.ui.theme.CncPanel
import com.example.ui.theme.CncPanelElevated
import com.example.ui.theme.CncPurpleStar
import com.example.ui.theme.CncRedAlarm
import com.example.ui.theme.CncTextSecondary

@Composable
fun MachineSettingsScreen(
    uiState: StudioUiState,
    onSelectPreset: (MachineConfig) -> Unit,
    onUpdateConfig: ((MachineConfig) -> MachineConfig) -> Unit,
    onUpdatePrefs: ((StudioPreferences) -> StudioPreferences) -> Unit,
    onExportConfigJson: () -> Unit,
    onImportConfigJson: () -> Unit,
    onResetFactory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showManualReferenceDialog by remember { mutableStateOf(false) }
    val cfg = uiState.activeConfig
    val prefs = uiState.preferences

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CncBackground)
            .testTag("machine_settings_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Machine Configuration Presets (Manual Verified)
        item {
            SettingsCard(
                title = "1. Machine Configuration (STAR SB-20R type G)",
                subtitle = "Pilih varian Guide Bush / Non-Guide Bush & Gang Tool Post"
            ) {
                uiState.machineConfigs.forEach { preset ->
                    val selected = preset.id == cfg.id
                    Surface(
                        onClick = { onSelectPreset(preset) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CncBluePrimary.copy(alpha = 0.16f) else CncPanelElevated,
                        border = BorderStroke(1.dp, if (selected) CncBluePrimary else CncBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preset_${preset.id}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) CncBluePrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Z1: ${preset.strokes.z1Min}..${preset.strokes.z1Max} mm • Pitch ${preset.gangPitchMm}mm • Max Ø${preset.maxBarDiameterMm}mm • J=${preset.jDimensionMm}mm",
                                style = CncMonoSmall,
                                color = CncTextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CncBackground.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Batas Stroke & Soft OT Terverifikasi (Manual Bab 8-5):", style = CncMonoSmall, color = CncBluePrimary, fontWeight = FontWeight.Bold)
                        Text("PATH1: X1 [${cfg.strokes.x1Min}..${cfg.strokes.x1Max}]  Y1 [${cfg.strokes.y1Min}..${cfg.strokes.y1Max}]  Z1 [${cfg.strokes.z1Min}..${cfg.strokes.z1Max}]", style = CncMonoSmall)
                        Text("PATH2: X2 [${cfg.strokes.x2Min}..${cfg.strokes.x2Max}]  Z2 [${cfg.strokes.z2Min}..${cfg.strokes.z2Max}]", style = CncMonoSmall)
                        Text("3rd Soft OT (OT504): Zona larangan X2 > 1.0 & Z2 > 50.0 mm", style = CncMonoSmall, color = CncRedAlarm)
                        Text("Spindle Max: Main ${cfg.maxMainSpindleRpm} rpm • Sub ${cfg.maxSubSpindleRpm} rpm • Rapid ${cfg.rapidTraverseMmMin.toInt()} mm/min", style = CncMonoSmall, color = CncTextSecondary)
                    }
                }
            }
        }

        // 2. Material & Bar Stock Settings
        item {
            SettingsCard(
                title = "2. Material / Bar Stock Settings",
                subtitle = "Ukuran stok silinder awal untuk simulasi pemotongan 2D"
            ) {
                Text(
                    text = "Diameter Bar Stock: Ø${"%.1f".format(cfg.barStockDiameterMm)} mm (Std maks Ø20, Opt Ø23)",
                    style = CncMonoSmall,
                    color = CncOrangeActive
                )
                Slider(
                    value = cfg.barStockDiameterMm.toFloat().coerceIn(4f, 23f),
                    onValueChange = { d ->
                        val snapped = (d * 2f).toInt() / 2.0
                        onUpdateConfig { it.copy(barStockDiameterMm = snapped) }
                    },
                    valueRange = 4f..23f,
                    modifier = Modifier.testTag("slider_bar_diameter")
                )

                Text(
                    text = "Panjang Tampilan Stok Z: ${"%.0f".format(cfg.barStockLengthMm)} mm",
                    style = CncMonoSmall,
                    color = CncBluePrimary
                )
                Slider(
                    value = cfg.barStockLengthMm.toFloat().coerceIn(15f, if (cfg.isGuideBush) 205f else 50f),
                    onValueChange = { len ->
                        onUpdateConfig { it.copy(barStockLengthMm = len.toInt().toDouble()) }
                    },
                    valueRange = 15f..(if (cfg.isGuideBush) 205f else 50f),
                    modifier = Modifier.testTag("slider_bar_length")
                )
            }
        }

        // 3. Coordinate & Unit Settings
        item {
            SettingsCard(
                title = "3. Coordinate & Unit Settings",
                subtitle = "Sistem koordinat FANUC 0i-TD Tipe A (X/Y diametral, U/V/W/H inkremental)"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Unit Tampilan:", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    UnitSystem.entries.forEach { u ->
                        FilterChip(
                            selected = prefs.unitSystem == u,
                            onClick = { onUpdatePrefs { it.copy(unitSystem = u) } },
                            label = { Text(u.name) },
                            modifier = Modifier.testTag("chip_unit_${u.name.lowercase()}")
                        )
                    }
                }
                SettingToggleRow(
                    label = "Tampilan Skala X Diametral (Ø)",
                    subtitle = "Standar mesin bubut FANUC SB-20R",
                    checked = prefs.displayDiameterMode,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(displayDiameterMode = v) } }
                )
                SettingToggleRow(
                    label = "Aktifkan Block Skip (/)",
                    subtitle = "Lewati baris G-code yang diawali tanda '/'",
                    checked = prefs.skipBlockSkipLines,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(skipBlockSkipLines = v) } }
                )
            }
        }

        // 4. Simulation & Display Settings
        item {
            SettingsCard(
                title = "4. Simulation & Display Settings",
                subtitle = "Grid, visibilitas lintasan, panah arah, dan zona Soft OT"
            ) {
                SettingToggleRow("Coordinate Grid", "Garis skala X dan Z pada kanvas", prefs.showGrid) { v ->
                    onUpdatePrefs { it.copy(showGrid = v) }
                }
                SettingToggleRow("Toolpath Lines", "Tampilkan lintasan G00/G01/G02/G03", prefs.showToolpath) { v ->
                    onUpdatePrefs { it.copy(showToolpath = v) }
                }
                SettingToggleRow("Material 2D Removal", "Tampilkan pemotongan bar stock", prefs.showMaterial) { v ->
                    onUpdatePrefs { it.copy(showMaterial = v) }
                }
                SettingToggleRow("Panah Arah Toolpath", "Tampilkan chevron arah gerakan potong", prefs.showDirectionArrows) { v ->
                    onUpdatePrefs { it.copy(showDirectionArrows = v) }
                }
                SettingToggleRow("Zona Larangan Soft OT 3 (PATH2)", "Tandai area OT504 (X2 > 1 & Z2 > 50)", prefs.showSoftOtZones) { v ->
                    onUpdatePrefs { it.copy(showSoftOtZones = v) }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Grid Spacing:", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    listOf(2.0, 5.0, 10.0).forEach { sp ->
                        FilterChip(
                            selected = prefs.gridSpacingMm == sp,
                            onClick = { onUpdatePrefs { it.copy(gridSpacingMm = sp) } },
                            label = { Text("${sp.toInt()} mm") }
                        )
                    }
                }
            }
        }

        // 5. Offline Database & Manual Reference
        item {
            SettingsCard(
                title = "5. Database Configuration & Manual Reference",
                subtitle = "100% Offline JSON + Room Database tanpa izin INTERNET"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onImportConfigJson,
                        modifier = Modifier.weight(1f).testTag("btn_settings_import_json")
                    ) {
                        Icon(Icons.Filled.FileUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Impor JSON")
                    }
                    OutlinedButton(
                        onClick = onExportConfigJson,
                        modifier = Modifier.weight(1f).testTag("btn_settings_export_json")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ekspor JSON")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showManualReferenceDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CncBluePrimary, contentColor = CncBackground),
                        modifier = Modifier.weight(1f).testTag("btn_settings_manual_ref")
                    ) {
                        Icon(Icons.Filled.Book, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tabel G/M Manual")
                    }
                    OutlinedButton(
                        onClick = onResetFactory,
                        modifier = Modifier.weight(1f).testTag("btn_settings_reset_factory")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = CncRedAlarm)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Pabrik", color = CncRedAlarm)
                    }
                }
            }
        }

        item {
            SafetyDisclaimerBanner(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp)
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showManualReferenceDialog) {
        ManualReferenceDialog(onDismiss = { showManualReferenceDialog = false })
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 920.dp),
        colors = CardDefaults.cardColors(containerColor = CncPanel),
        border = BorderStroke(1.dp, CncBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionHeader(title = title, subtitle = subtitle)
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CncTextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ManualReferenceDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CncPanel,
        title = { Text("Referensi G-Code & M-Code SB-20R (No.201L0E/1-1)") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Text("STAR-UNIQUE G-CODES (TERVERIFIKASI)", style = CncMonoSmall, color = CncPurpleStar, fontWeight = FontWeight.Bold)
                }
                items(Sb20rManualCatalog.verifiedStarGCodes.entries.toList().size) { idx ->
                    val (code, desc) = Sb20rManualCatalog.verifiedStarGCodes.entries.elementAt(idx)
                    Text("G$code — $desc", style = CncMonoSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("ISO / FANUC 0i-TD G-CODES (TERVERIFIKASI)", style = CncMonoSmall, color = CncBluePrimary, fontWeight = FontWeight.Bold)
                }
                items(Sb20rManualCatalog.verifiedIsoGCodes.entries.toList().size) { idx ->
                    val (code, desc) = Sb20rManualCatalog.verifiedIsoGCodes.entries.elementAt(idx)
                    Text("G$code — $desc", style = CncMonoSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("M-CODES TERVERIFIKASI (M200-M899 = WAIT SYNC)", style = CncMonoSmall, color = CncGreenNormal, fontWeight = FontWeight.Bold)
                }
                items(Sb20rManualCatalog.verifiedMCodes.entries.toList().size) { idx ->
                    val (code, desc) = Sb20rManualCatalog.verifiedMCodes.entries.elementAt(idx)
                    Text("M$code — $desc", style = CncMonoSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup", color = CncBluePrimary) }
        }
    )
}
