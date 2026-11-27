package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.GCodeProgramSummary
import com.example.domain.model.MachineConfig
import com.example.domain.model.MachinePath
import com.example.domain.model.StrokeLimits
import com.example.domain.model.ToolCategory
import com.example.domain.model.ToolDefinition
import com.example.domain.model.ToolType

@Entity(tableName = "gcode_programs")
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val path1Code: String,
    val path2Code: String,
    val barDiameterMm: Double,
    val barLengthMm: Double,
    val updatedAtEpochMs: Long,
    val isBuiltInSample: Boolean = false,
    val blockCount: Int = 0,
    val alarmCount: Int = 0
) {
    fun toDomain(): GCodeProgramSummary = GCodeProgramSummary(
        id = id,
        title = title,
        description = description,
        path1Code = path1Code,
        path2Code = path2Code,
        barDiameterMm = barDiameterMm,
        barLengthMm = barLengthMm,
        updatedAtEpochMs = updatedAtEpochMs,
        isBuiltInSample = isBuiltInSample,
        blockCount = blockCount,
        alarmCount = alarmCount
    )

    companion object {
        fun fromDomain(model: GCodeProgramSummary): ProgramEntity = ProgramEntity(
            id = model.id,
            title = model.title,
            description = model.description,
            path1Code = model.path1Code,
            path2Code = model.path2Code,
            barDiameterMm = model.barDiameterMm,
            barLengthMm = model.barLengthMm,
            updatedAtEpochMs = model.updatedAtEpochMs,
            isBuiltInSample = model.isBuiltInSample,
            blockCount = model.blockCount,
            alarmCount = model.alarmCount
        )
    }
}

@Entity(tableName = "machine_tools")
data class ToolEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolNumber: Int,
    val wearOffsetNumber: Int,
    val name: String,
    val pathName: String,
    val categoryName: String,
    val typeName: String,
    val holderPosition: String,
    val geometrySummary: String,
    val cutWidthMm: Double,
    val geomOffsetX: Double,
    val geomOffsetY: Double,
    val geomOffsetZ: Double,
    val wearOffsetX: Double,
    val wearOffsetY: Double,
    val wearOffsetZ: Double,
    val noseRadiusMm: Double,
    val imaginaryNoseOrientation: Int,
    val isVisible: Boolean,
    val isCompared: Boolean,
    val colorIndex: Int
) {
    fun toDomain(): ToolDefinition = ToolDefinition(
        id = id,
        toolNumber = toolNumber,
        wearOffsetNumber = wearOffsetNumber,
        name = name,
        path = runCatching { MachinePath.valueOf(pathName) }.getOrDefault(MachinePath.PATH1),
        category = runCatching { ToolCategory.valueOf(categoryName) }.getOrDefault(ToolCategory.GANG_TOOL_POST),
        type = runCatching { ToolType.valueOf(typeName) }.getOrDefault(ToolType.OD_TURNING),
        holderPosition = holderPosition,
        geometrySummary = geometrySummary,
        cutWidthMm = cutWidthMm,
        geomOffsetX = geomOffsetX,
        geomOffsetY = geomOffsetY,
        geomOffsetZ = geomOffsetZ,
        wearOffsetX = wearOffsetX,
        wearOffsetY = wearOffsetY,
        wearOffsetZ = wearOffsetZ,
        noseRadiusMm = noseRadiusMm,
        imaginaryNoseOrientation = imaginaryNoseOrientation,
        isVisible = isVisible,
        isCompared = isCompared,
        colorIndex = colorIndex
    )

    companion object {
        fun fromDomain(tool: ToolDefinition): ToolEntity = ToolEntity(
            id = tool.id,
            toolNumber = tool.toolNumber,
            wearOffsetNumber = tool.wearOffsetNumber,
            name = tool.name,
            pathName = tool.path.name,
            categoryName = tool.category.name,
            typeName = tool.type.name,
            holderPosition = tool.holderPosition,
            geometrySummary = tool.geometrySummary,
            cutWidthMm = tool.cutWidthMm,
            geomOffsetX = tool.geomOffsetX,
            geomOffsetY = tool.geomOffsetY,
            geomOffsetZ = tool.geomOffsetZ,
            wearOffsetX = tool.wearOffsetX,
            wearOffsetY = tool.wearOffsetY,
            wearOffsetZ = tool.wearOffsetZ,
            noseRadiusMm = tool.noseRadiusMm,
            imaginaryNoseOrientation = tool.imaginaryNoseOrientation,
            isVisible = tool.isVisible,
            isCompared = tool.isCompared,
            colorIndex = tool.colorIndex
        )
    }
}

@Entity(tableName = "machine_configs")
data class MachineConfigEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isGuideBush: Boolean,
    val gangStations: Int,
    val gangPitchMm: Double,
    val gangHolderCode: String,
    val crossUnitCode: String,
    val crossSpindleCount: Int,
    val barStockDiameterMm: Double,
    val barStockLengthMm: Double,
    val maxBarDiameterMm: Double,
    val jDimensionMm: Double,
    val maxMainSpindleRpm: Int,
    val maxSubSpindleRpm: Int,
    val maxPowerToolRpm: Int,
    val rapidTraverseMmMin: Double,
    val maxCuttingFeedMmMin: Double,
    val x1Min: Double,
    val x1Max: Double,
    val y1Min: Double,
    val y1Max: Double,
    val z1Min: Double,
    val z1Max: Double,
    val x2Min: Double,
    val x2Max: Double,
    val z2Min: Double,
    val z2Max: Double,
    val isActive: Boolean
) {
    fun toDomain(): MachineConfig = MachineConfig(
        id = id,
        name = name,
        isGuideBush = isGuideBush,
        gangStations = gangStations,
        gangPitchMm = gangPitchMm,
        gangHolderCode = gangHolderCode,
        crossUnitCode = crossUnitCode,
        crossSpindleCount = crossSpindleCount,
        barStockDiameterMm = barStockDiameterMm,
        barStockLengthMm = barStockLengthMm,
        maxBarDiameterMm = maxBarDiameterMm,
        jDimensionMm = jDimensionMm,
        maxMainSpindleRpm = maxMainSpindleRpm,
        maxSubSpindleRpm = maxSubSpindleRpm,
        maxPowerToolRpm = maxPowerToolRpm,
        rapidTraverseMmMin = rapidTraverseMmMin,
        maxCuttingFeedMmMin = maxCuttingFeedMmMin,
        strokes = StrokeLimits(
            x1Min = x1Min, x1Max = x1Max,
            y1Min = y1Min, y1Max = y1Max,
            z1Min = z1Min, z1Max = z1Max,
            x2Min = x2Min, x2Max = x2Max,
            z2Min = z2Min, z2Max = z2Max
        ),
        isActive = isActive
    )

    companion object {
        fun fromDomain(cfg: MachineConfig): MachineConfigEntity = MachineConfigEntity(
            id = cfg.id,
            name = cfg.name,
            isGuideBush = cfg.isGuideBush,
            gangStations = cfg.gangStations,
            gangPitchMm = cfg.gangPitchMm,
            gangHolderCode = cfg.gangHolderCode,
            crossUnitCode = cfg.crossUnitCode,
            crossSpindleCount = cfg.crossSpindleCount,
            barStockDiameterMm = cfg.barStockDiameterMm,
            barStockLengthMm = cfg.barStockLengthMm,
            maxBarDiameterMm = cfg.maxBarDiameterMm,
            jDimensionMm = cfg.jDimensionMm,
            maxMainSpindleRpm = cfg.maxMainSpindleRpm,
            maxSubSpindleRpm = cfg.maxSubSpindleRpm,
            maxPowerToolRpm = cfg.maxPowerToolRpm,
            rapidTraverseMmMin = cfg.rapidTraverseMmMin,
            maxCuttingFeedMmMin = cfg.maxCuttingFeedMmMin,
            x1Min = cfg.strokes.x1Min,
            x1Max = cfg.strokes.x1Max,
            y1Min = cfg.strokes.y1Min,
            y1Max = cfg.strokes.y1Max,
            z1Min = cfg.strokes.z1Min,
            z1Max = cfg.strokes.z1Max,
            x2Min = cfg.strokes.x2Min,
            x2Max = cfg.strokes.x2Max,
            z2Min = cfg.strokes.z2Min,
            z2Max = cfg.strokes.z2Max,
            isActive = cfg.isActive
        )
    }
}
