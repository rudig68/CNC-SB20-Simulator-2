package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "star_sb20_settings")

data class StudioPreferences(
    val unitSystem: UnitSystem = UnitSystem.MM,
    val defaultSimSpeed: Float = 1.0f,
    val showGrid: Boolean = true,
    val showToolpath: Boolean = true,
    val showMaterial: Boolean = true,
    val showSoftOtZones: Boolean = true,
    val showDirectionArrows: Boolean = true,
    val skipBlockSkipLines: Boolean = false,
    val displayDiameterMode: Boolean = true,
    val gridSpacingMm: Double = 5.0
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val DEFAULT_SIM_SPEED = floatPreferencesKey("default_sim_speed")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val SHOW_TOOLPATH = booleanPreferencesKey("show_toolpath")
        val SHOW_MATERIAL = booleanPreferencesKey("show_material")
        val SHOW_SOFT_OT = booleanPreferencesKey("show_soft_ot")
        val SHOW_ARROWS = booleanPreferencesKey("show_arrows")
        val SKIP_BLOCK_SKIP = booleanPreferencesKey("skip_block_skip")
        val DIAMETER_MODE = booleanPreferencesKey("diameter_mode")
        val GRID_SPACING = doublePreferencesKey("grid_spacing_mm")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        StudioPreferences(
            unitSystem = runCatching {
                UnitSystem.valueOf(prefs[Keys.UNIT_SYSTEM] ?: UnitSystem.MM.name)
            }.getOrDefault(UnitSystem.MM),
            defaultSimSpeed = prefs[Keys.DEFAULT_SIM_SPEED] ?: 1.0f,
            showGrid = prefs[Keys.SHOW_GRID] ?: true,
            showToolpath = prefs[Keys.SHOW_TOOLPATH] ?: true,
            showMaterial = prefs[Keys.SHOW_MATERIAL] ?: true,
            showSoftOtZones = prefs[Keys.SHOW_SOFT_OT] ?: true,
            showDirectionArrows = prefs[Keys.SHOW_ARROWS] ?: true,
            skipBlockSkipLines = prefs[Keys.SKIP_BLOCK_SKIP] ?: false,
            displayDiameterMode = prefs[Keys.DIAMETER_MODE] ?: true,
            gridSpacingMm = prefs[Keys.GRID_SPACING] ?: 5.0
        )
    }

    suspend fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        context.studioDataStore.edit { prefs ->
            val current = StudioPreferences(
                unitSystem = runCatching {
                    UnitSystem.valueOf(prefs[Keys.UNIT_SYSTEM] ?: UnitSystem.MM.name)
                }.getOrDefault(UnitSystem.MM),
                defaultSimSpeed = prefs[Keys.DEFAULT_SIM_SPEED] ?: 1.0f,
                showGrid = prefs[Keys.SHOW_GRID] ?: true,
                showToolpath = prefs[Keys.SHOW_TOOLPATH] ?: true,
                showMaterial = prefs[Keys.SHOW_MATERIAL] ?: true,
                showSoftOtZones = prefs[Keys.SHOW_SOFT_OT] ?: true,
                showDirectionArrows = prefs[Keys.SHOW_ARROWS] ?: true,
                skipBlockSkipLines = prefs[Keys.SKIP_BLOCK_SKIP] ?: false,
                displayDiameterMode = prefs[Keys.DIAMETER_MODE] ?: true,
                gridSpacingMm = prefs[Keys.GRID_SPACING] ?: 5.0
            )
            val updated = transform(current)
            prefs[Keys.UNIT_SYSTEM] = updated.unitSystem.name
            prefs[Keys.DEFAULT_SIM_SPEED] = updated.defaultSimSpeed
            prefs[Keys.SHOW_GRID] = updated.showGrid
            prefs[Keys.SHOW_TOOLPATH] = updated.showToolpath
            prefs[Keys.SHOW_MATERIAL] = updated.showMaterial
            prefs[Keys.SHOW_SOFT_OT] = updated.showSoftOtZones
            prefs[Keys.SHOW_ARROWS] = updated.showDirectionArrows
            prefs[Keys.SKIP_BLOCK_SKIP] = updated.skipBlockSkipLines
            prefs[Keys.DIAMETER_MODE] = updated.displayDiameterMode
            prefs[Keys.GRID_SPACING] = updated.gridSpacingMm
        }
    }
}
