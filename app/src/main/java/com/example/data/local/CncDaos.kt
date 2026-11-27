package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgramDao {
    @Query("SELECT * FROM gcode_programs ORDER BY updatedAtEpochMs DESC")
    fun observeAllPrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT COUNT(*) FROM gcode_programs")
    suspend fun countPrograms(): Int

    @Query("SELECT * FROM gcode_programs WHERE id = :id LIMIT 1")
    suspend fun getProgramById(id: Long): ProgramEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgram(program: ProgramEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<ProgramEntity>)

    @Update
    suspend fun updateProgram(program: ProgramEntity)

    @Query("DELETE FROM gcode_programs WHERE id = :id")
    suspend fun deleteProgramById(id: Long)
}

@Dao
interface ToolDao {
    @Query("SELECT * FROM machine_tools ORDER BY toolNumber ASC")
    fun observeAllTools(): Flow<List<ToolEntity>>

    @Query("SELECT COUNT(*) FROM machine_tools")
    suspend fun countTools(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tools: List<ToolEntity>)

    @Update
    suspend fun updateTool(tool: ToolEntity)

    @Query("UPDATE machine_tools SET isVisible = :visible")
    suspend fun setAllToolsVisibility(visible: Boolean)

    @Query("UPDATE machine_tools SET isCompared = 0")
    suspend fun clearAllComparisons()

    @Query("DELETE FROM machine_tools")
    suspend fun deleteAllTools()
}

@Dao
interface MachineConfigDao {
    @Query("SELECT * FROM machine_configs ORDER BY isActive DESC, name ASC")
    fun observeAllConfigs(): Flow<List<MachineConfigEntity>>

    @Query("SELECT COUNT(*) FROM machine_configs")
    suspend fun countConfigs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(configs: List<MachineConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: MachineConfigEntity)

    @Query("UPDATE machine_configs SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun setActiveConfig(activeId: String)

    @Query("DELETE FROM machine_configs")
    suspend fun deleteAllConfigs()
}
