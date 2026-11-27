package com.example.data.repository

import android.content.Context
import com.example.data.local.MachineConfigEntity
import com.example.data.local.ProgramEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.StarSb20Database
import com.example.data.local.StudioPreferences
import com.example.data.local.ToolEntity
import com.example.domain.model.GCodeProgramSummary
import com.example.domain.model.MachineConfig
import com.example.domain.model.Sb20rManualCatalog
import com.example.domain.model.StrokeLimits
import com.example.domain.model.ToolDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class StarSb20Repository(
    private val context: Context,
    private val database: StarSb20Database = StarSb20Database.getInstance(context),
    private val settingsDataStore: SettingsDataStore = SettingsDataStore(context)
) {
    private val programDao = database.programDao()
    private val toolDao = database.toolDao()
    private val configDao = database.machineConfigDao()

    val programsFlow: Flow<List<GCodeProgramSummary>> =
        programDao.observeAllPrograms().map { list -> list.map { it.toDomain() } }

    val toolsFlow: Flow<List<ToolDefinition>> =
        toolDao.observeAllTools().map { list -> list.map { it.toDomain() } }

    val configsFlow: Flow<List<MachineConfig>> =
        configDao.observeAllConfigs().map { list -> list.map { it.toDomain() } }

    val preferencesFlow: Flow<StudioPreferences> = settingsDataStore.preferencesFlow

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (configDao.countConfigs() == 0) {
            val presetsFromAsset = loadPresetsFromAssets().ifEmpty { Sb20rManualCatalog.defaultPresets() }
            configDao.insertAll(presetsFromAsset.map { MachineConfigEntity.fromDomain(it) })
        }
        if (toolDao.countTools() == 0) {
            toolDao.insertAll(Sb20rManualCatalog.defaultTools(6).map { ToolEntity.fromDomain(it) })
        }
        if (programDao.countPrograms() == 0) {
            val samples = Sb20rManualCatalog.builtInSamplePrograms()
            programDao.insertAll(samples.map { ProgramEntity.fromDomain(it) })
        }
    }

    suspend fun saveProgram(program: GCodeProgramSummary): Long = withContext(Dispatchers.IO) {
        programDao.insertProgram(ProgramEntity.fromDomain(program.copy(updatedAtEpochMs = System.currentTimeMillis())))
    }

    suspend fun deleteProgram(id: Long) = withContext(Dispatchers.IO) {
        programDao.deleteProgramById(id)
    }

    suspend fun updateTool(tool: ToolDefinition) = withContext(Dispatchers.IO) {
        toolDao.updateTool(ToolEntity.fromDomain(tool))
    }

    suspend fun setAllToolsVisibility(visible: Boolean) = withContext(Dispatchers.IO) {
        toolDao.setAllToolsVisibility(visible)
    }

    suspend fun clearAllToolComparisons() = withContext(Dispatchers.IO) {
        toolDao.clearAllComparisons()
    }

    suspend fun selectMachinePreset(configId: String, gangStations: Int) = withContext(Dispatchers.IO) {
        configDao.setActiveConfig(configId)
        // Ensure T700 exists if switching to 7-station [0M104]
        val currentTools = Sb20rManualCatalog.defaultTools(gangStations)
        if (gangStations >= 7 && toolDao.countTools() < currentTools.size) {
            val t700 = currentTools.firstOrNull { it.toolNumber == 700 }
            if (t700 != null) {
                toolDao.insertAll(listOf(ToolEntity.fromDomain(t700)))
            }
        }
    }

    suspend fun updateMachineConfig(config: MachineConfig) = withContext(Dispatchers.IO) {
        configDao.upsertConfig(MachineConfigEntity.fromDomain(config))
    }

    suspend fun resetFactoryDatabase() = withContext(Dispatchers.IO) {
        configDao.deleteAllConfigs()
        toolDao.deleteAllTools()
        val presets = loadPresetsFromAssets().ifEmpty { Sb20rManualCatalog.defaultPresets() }
        configDao.insertAll(presets.map { MachineConfigEntity.fromDomain(it) })
        toolDao.insertAll(Sb20rManualCatalog.defaultTools(6).map { ToolEntity.fromDomain(it) })
    }

    suspend fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        settingsDataStore.updatePreferences(transform)
    }

    fun exportConfigToJson(config: MachineConfig, tools: List<ToolDefinition>): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("machineModel", "STAR SB-20R type G")
        val cfgObj = JSONObject().apply {
            put("id", config.id)
            put("name", config.name)
            put("isGuideBush", config.isGuideBush)
            put("gangStations", config.gangStations)
            put("gangPitchMm", config.gangPitchMm)
            put("gangHolderCode", config.gangHolderCode)
            put("crossUnitCode", config.crossUnitCode)
            put("barStockDiameterMm", config.barStockDiameterMm)
            put("barStockLengthMm", config.barStockLengthMm)
            put("jDimensionMm", config.jDimensionMm)
            put("maxMainSpindleRpm", config.maxMainSpindleRpm)
            put("maxSubSpindleRpm", config.maxSubSpindleRpm)
            put("rapidTraverseMmMin", config.rapidTraverseMmMin)
            put("strokes", JSONObject().apply {
                put("x1Min", config.strokes.x1Min)
                put("x1Max", config.strokes.x1Max)
                put("y1Min", config.strokes.y1Min)
                put("y1Max", config.strokes.y1Max)
                put("z1Min", config.strokes.z1Min)
                put("z1Max", config.strokes.z1Max)
                put("x2Min", config.strokes.x2Min)
                put("x2Max", config.strokes.x2Max)
                put("z2Min", config.strokes.z2Min)
                put("z2Max", config.strokes.z2Max)
            })
        }
        root.put("activeConfig", cfgObj)

        val toolsArr = JSONArray()
        tools.forEach { t ->
            toolsArr.put(JSONObject().apply {
                put("toolNumber", t.toolNumber)
                put("name", t.name)
                put("geomOffsetX", t.geomOffsetX)
                put("geomOffsetY", t.geomOffsetY)
                put("geomOffsetZ", t.geomOffsetZ)
                put("wearOffsetX", t.wearOffsetX)
                put("wearOffsetY", t.wearOffsetY)
                put("wearOffsetZ", t.wearOffsetZ)
                put("noseRadiusMm", t.noseRadiusMm)
                put("cutWidthMm", t.cutWidthMm)
            })
        }
        root.put("tools", toolsArr)
        return root.toString(2)
    }

    suspend fun importConfigFromJson(jsonText: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(jsonText)
            val cfgObj = root.optJSONObject("activeConfig")
                ?: throw IllegalArgumentException("Objek 'activeConfig' tidak ditemukan di file JSON.")
            val strokesObj = cfgObj.optJSONObject("strokes")
            val imported = MachineConfig(
                id = cfgObj.optString("id", "custom_sb20r"),
                name = cfgObj.optString("name", "Custom STAR SB-20R Config"),
                isGuideBush = cfgObj.optBoolean("isGuideBush", true),
                gangStations = cfgObj.optInt("gangStations", 6),
                gangPitchMm = cfgObj.optDouble("gangPitchMm", 25.0),
                gangHolderCode = cfgObj.optString("gangHolderCode", "0M103"),
                crossUnitCode = cfgObj.optString("crossUnitCode", "0M151"),
                barStockDiameterMm = cfgObj.optDouble("barStockDiameterMm", 12.0),
                barStockLengthMm = cfgObj.optDouble("barStockLengthMm", 60.0),
                jDimensionMm = cfgObj.optDouble("jDimensionMm", 2.0),
                maxMainSpindleRpm = cfgObj.optInt("maxMainSpindleRpm", 10000),
                maxSubSpindleRpm = cfgObj.optInt("maxSubSpindleRpm", 9000),
                rapidTraverseMmMin = cfgObj.optDouble("rapidTraverseMmMin", 35000.0),
                strokes = StrokeLimits(
                    x1Min = strokesObj?.optDouble("x1Min", -3.0) ?: -3.0,
                    x1Max = strokesObj?.optDouble("x1Max", 149.0) ?: 149.0,
                    y1Min = strokesObj?.optDouble("y1Min", -597.0) ?: -597.0,
                    y1Max = strokesObj?.optDouble("y1Max", 37.0) ?: 37.0,
                    z1Min = strokesObj?.optDouble("z1Min", -1.0) ?: -1.0,
                    z1Max = strokesObj?.optDouble("z1Max", 206.0) ?: 206.0,
                    x2Min = strokesObj?.optDouble("x2Min", -1.0) ?: -1.0,
                    x2Max = strokesObj?.optDouble("x2Max", 521.0) ?: 521.0,
                    z2Min = strokesObj?.optDouble("z2Min", -0.5) ?: -0.5,
                    z2Max = strokesObj?.optDouble("z2Max", 210.5) ?: 210.5
                ),
                isActive = true
            )
            configDao.upsertConfig(MachineConfigEntity.fromDomain(imported))
            configDao.setActiveConfig(imported.id)
            "Konfigurasi '${imported.name}' berhasil diimpor."
        }
    }

    private fun loadPresetsFromAssets(): List<MachineConfig> = runCatching {
        val raw = context.assets.open("sb20r_type_g_config.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val presetsArr = root.getJSONArray("presets")
        val list = mutableListOf<MachineConfig>()
        for (i in 0 until presetsArr.length()) {
            val obj = presetsArr.getJSONObject(i)
            val s = obj.getJSONObject("strokes")
            list.add(
                MachineConfig(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    isGuideBush = obj.getBoolean("isGuideBush"),
                    gangStations = obj.getInt("gangStations"),
                    gangPitchMm = obj.getDouble("gangPitchMm"),
                    gangHolderCode = obj.getString("gangHolderCode"),
                    crossUnitCode = obj.getString("crossUnitCode"),
                    crossSpindleCount = obj.optInt("crossSpindleCount", 5),
                    barStockDiameterMm = 12.0,
                    barStockLengthMm = if (obj.getBoolean("isGuideBush")) 60.0 else 45.0,
                    maxBarDiameterMm = obj.optDouble("maxBarDiameterMm", 20.0),
                    jDimensionMm = obj.optDouble("jDimensionMm", 2.0),
                    maxMainSpindleRpm = obj.optInt("maxMainSpindleRpm", 10000),
                    maxSubSpindleRpm = obj.optInt("maxSubSpindleRpm", 9000),
                    maxPowerToolRpm = obj.optInt("maxPowerToolRpm", 8000),
                    rapidTraverseMmMin = obj.optDouble("rapidTraverseMmMin", 35000.0),
                    maxCuttingFeedMmMin = obj.optDouble("maxCuttingFeedMmMin", 10000.0),
                    strokes = StrokeLimits(
                        x1Min = s.getDouble("x1Min"),
                        x1Max = s.getDouble("x1Max"),
                        y1Min = s.getDouble("y1Min"),
                        y1Max = s.getDouble("y1Max"),
                        z1Min = s.getDouble("z1Min"),
                        z1Max = s.getDouble("z1Max"),
                        x2Min = s.getDouble("x2Min"),
                        x2Max = s.getDouble("x2Max"),
                        z2Min = s.getDouble("z2Min"),
                        z2Max = s.getDouble("z2Max")
                    ),
                    isActive = i == 0
                )
            )
        }
        list
    }.getOrDefault(emptyList())
}
