package com.example

import com.example.domain.model.CodeOrigin
import com.example.domain.model.DiagnosticSeverity
import com.example.domain.model.MachinePath
import com.example.domain.model.MotionType
import com.example.domain.model.Sb20rManualCatalog
import com.example.domain.model.UnitSystem
import com.example.engine.GCodeParserEngine
import com.example.engine.ProgramAnalyzerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StarSb20EngineTest {

    private val parser = GCodeParserEngine()
    private val analyzer = ProgramAnalyzerEngine()
    private val defaultConfig = Sb20rManualCatalog.defaultPresets().first() // GB 205mm + 6-Sta [0M103]
    private val defaultTools = Sb20rManualCatalog.defaultTools(6)

    @Test
    fun test01_g00RapidMovement() {
        val code = """
            T200 T02
            G00 X14.0 Z-1.0
            G00 Z10.0
        """.trimIndent()
        val result = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, defaultTools)
        assertEquals(2, result.report.g00Count)
        assertTrue(result.report.rapidDistanceMm >= 11.0)
        assertEquals(MotionType.RAPID, result.segments.last().motionType)
        assertEquals(10.0, result.segments.last().endZ, 0.001)
    }

    @Test
    fun test02_g01LinearInterpolationAndOdMaterialRemoval() {
        val code = """
            T200 T02
            M3 S3000
            G00 X13.0 Z-1.0
            G01 X8.0 Z0.0 F0.08
            G01 Z15.0 F0.08
        """.trimIndent()
        val result = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, defaultTools)
        assertEquals(2, result.report.g01Count)
        assertTrue(result.report.cuttingDistanceMm > 15.0)
        // Verify bar stock outer radius at Z=10mm reduced from 6.0mm (Ø12) to 4.0mm (Ø8)
        val idxAtZ10 = (10.0 / result.finalMaterialProfile.zStepMm).toInt()
        assertEquals(4.0f, result.finalMaterialProfile.outerRadii[idxAtZ10], 0.15f)
    }

    @Test
    fun test03_g02ClockwiseArcWithRAndIK() {
        val code = """
            T300 T03
            M3 S4000
            G00 X8.0 Z0.0
            G02 X10.0 Z2.0 R2.0 F0.05
            G02 X12.0 Z4.0 I1.0 K1.0 F0.05
        """.trimIndent()
        val result = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, defaultTools)
        assertEquals(2, result.report.g02Count)
        val arcSegs = result.segments.filter { it.motionType == MotionType.ARC_CW }
        assertEquals(2, arcSegs.size)
        assertTrue(arcSegs[0].arcPoints.size >= 12)
        assertFalse(arcSegs[0].hasAlarm)
    }

    @Test
    fun test04_g03CounterClockwiseArcAndInvalidRadiusAlarm() {
        val validCode = """
            T300 T03
            M3 S4000
            G00 X13.0 Z-1.0
            G01 X10.0 Z0.0 F0.06
            G01 Z5.0 F0.06
            G03 X12.0 Z8.0 R2.5 F0.05
        """.trimIndent()
        val validRes = analyzer.analyzeAndBuild(validCode, MachinePath.PATH1, defaultConfig, defaultTools)
        assertEquals(1, validRes.report.g03Count)
        assertEquals(0, validRes.report.alarmCount)

        // Impossible radius: chord is ~10mm, R=1.0mm
        val badArcCode = """
            T300 T03
            G00 X10.0 Z0.0
            G03 X10.0 Z10.0 R1.0 F0.05
        """.trimIndent()
        val badRes = analyzer.analyzeAndBuild(badArcCode, MachinePath.PATH1, defaultConfig, defaultTools)
        assertTrue(badRes.report.diagnostics.any { it.code == "PS020" && it.severity == DiagnosticSeverity.ALARM })
    }

    @Test
    fun test05_g90TurningCannedCycleFanucTypeA() {
        val code = """
            T200 T02
            M3 S3000
            G00 X14.0 Z-1.0
            G90 X10.0 Z12.0 F0.10
        """.trimIndent()
        val result = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, defaultTools)
        // G90 expands into 4 rectangular cycle segments (depth rapid -> Z cut -> X retract -> Z return)
        val g90Segs = result.segments.filter { it.note?.startsWith("G90") == true }
        assertEquals(4, g90Segs.size)
        assertEquals(10.0, g90Segs[1].endX, 0.001)
        assertEquals(12.0, g90Segs[1].endZ, 0.001)
    }

    @Test
    fun test06_incrementalUVWHAndUnsupportedG91G54() {
        val incCode = """
            T200 T02
            G00 X10.0 Z2.0
            G01 U2.0 W5.0 F0.08
        """.trimIndent()
        val incRes = analyzer.analyzeAndBuild(incCode, MachinePath.PATH1, defaultConfig, defaultTools)
        val last = incRes.segments.last()
        assertEquals(12.0, last.endX, 0.001)
        assertEquals(7.0, last.endZ, 0.001)

        // Verify G91 and G54 are honestly flagged as UNKNOWN / NEED VERIFICATION (NOT fabricated!)
        val unsupported = """
            G54
            G91 G01 X2.0 Z5.0 F0.05
        """.trimIndent()
        val unsupRes = analyzer.analyzeAndBuild(unsupported, MachinePath.PATH1, defaultConfig, defaultTools)
        assertTrue(unsupRes.report.unknownCodes.contains("G54"))
        assertTrue(unsupRes.report.unknownCodes.contains("G91"))
        assertTrue(unsupRes.report.diagnostics.any { it.origin == CodeOrigin.UNKNOWN_NEED_VERIFICATION })
    }

    @Test
    fun test07_toolChangeAndStarInterlocks() {
        val code = """
            G171 T200 T02
            G42 G01 X10.0 Z5.0 F0.08
            T300 T03 (ALARM MC3602: T-select during G42!)
            G40
            T700 (ALARM MC3604: T700 invalid on 6-station 0M103!)
            G96 S120
            T3100 (ALARM MC3612: Cross tool during G96!)
        """.trimIndent()
        val res = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, defaultTools)
        assertTrue(res.report.toolChangeCount >= 3)
        assertTrue(res.report.diagnostics.any { it.code == "MC3602" })
        assertTrue(res.report.diagnostics.any { it.code == "MC3604" })
        assertTrue(res.report.diagnostics.any { it.code == "MC3612" })
    }

    @Test
    fun test08_toolGeometryAndWearOffsets() {
        val customTools = defaultTools.map {
            if (it.toolNumber == 200) it.copy(geomOffsetX = 0.5, wearOffsetX = 0.1, geomOffsetZ = -0.2, wearOffsetZ = -0.05)
            else it
        }
        val code = """
            T200 T02
            G00 X10.0 Z5.0
            T00
            G00 X10.0 Z5.0
        """.trimIndent()
        val res = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, customTools)
        val moves = res.segments.filter { it.motionType == MotionType.RAPID }
        // First move includes geom + wear (+0.6 X, -0.25 Z)
        assertEquals(10.6, moves[0].endX, 0.001)
        assertEquals(4.75, moves[0].endZ, 0.001)
        // After T00 cancel, only geom offset applies (+0.5 X, -0.2 Z)
        assertEquals(10.5, moves[1].endX, 0.001)
        assertEquals(4.8, moves[1].endZ, 0.001)
    }

    @Test
    fun test09_coordinateShiftsG125AndG131() {
        val p1 = """
            G125 Z-2.0
            G00 X12.0 W4.0
        """.trimIndent()
        val res1 = analyzer.analyzeAndBuild(p1, MachinePath.PATH1, defaultConfig, defaultTools)
        assertEquals(2.0, res1.segments.last().endZ, 0.001)

        val p2 = """
            G131 Z15.0
            T2000
            G00 X0.0 Z5.0
            G130
            G00 X0.0 Z5.0
        """.trimIndent()
        val res2 = analyzer.analyzeAndBuild(p2, MachinePath.PATH2, defaultConfig, defaultTools)
        val rapids = res2.segments.filter { it.motionType == MotionType.RAPID }
        assertEquals(20.0, rapids[0].endZ, 0.001)
        assertEquals(5.0, rapids[1].endZ, 0.001)
    }

    @Test
    fun test10_fullOfficialManualTestPieceO1234DualPath() {
        val sampleO1234 = Sb20rManualCatalog.builtInSamplePrograms().first()
        val res1 = analyzer.analyzeAndBuild(sampleO1234.path1Code, MachinePath.PATH1, defaultConfig, defaultTools)
        val res2 = analyzer.analyzeAndBuild(sampleO1234.path2Code, MachinePath.PATH2, defaultConfig, defaultTools)

        assertTrue(res1.report.totalBlocks > 40)
        assertTrue(res1.report.usedTools.containsAll(listOf(200, 300, 400, 500, 1100, 1200, 3100, 100)))
        assertEquals(0, res1.report.unknownCodes.size)
        assertEquals(0, res1.report.alarmCount)
        assertNotNull(res1.finalMaterialProfile.partedAtZ)
        assertTrue(res1.report.hasNon2DOperations) // T3100 cross drill cleanly detected

        assertTrue(res2.report.totalBlocks > 20)
        assertTrue(res2.report.usedTools.containsAll(listOf(2000, 2100, 2200, 2900)))
        assertEquals(0, res2.report.unknownCodes.size)
    }

    @Test
    fun test11_unknownCodesFlaggedWithoutFabrication() {
        val code = """
            G777 X10.0 Z5.0
            M950
        """.trimIndent()
        val res = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, defaultTools)
        assertTrue(res.report.unknownCodes.contains("G777"))
        assertTrue(res.report.unknownCodes.contains("M950"))
    }

    @Test
    fun test12_syntaxErrorsDetectedWithLineNumber() {
        val code = """
            G00 X12.0 Z0.0
            (UNCLOSED COMMENT
            G01 X10.0 ??? Z5.0
        """.trimIndent()
        val res = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, defaultTools)
        assertTrue(res.report.diagnostics.any { it.lineNumber == 2 && it.code == "SYNTAX" })
        assertTrue(res.report.diagnostics.any { it.lineNumber == 3 && it.code == "SYNTAX" })
    }

    @Test
    fun test13_emptyAndWhitespaceProgramHandledGracefully() {
        val resEmpty = analyzer.analyzeAndBuild("", MachinePath.PATH1, defaultConfig, defaultTools)
        assertEquals(0, resEmpty.report.totalBlocks)
        assertEquals(0, resEmpty.segments.size)
        assertEquals(0, resEmpty.report.alarmCount)

        val resBlank = analyzer.analyzeAndBuild("   \n%\n   ", MachinePath.PATH1, defaultConfig, defaultTools)
        assertEquals(0, resBlank.report.totalBlocks)
    }

    @Test
    fun test14_commentsBlockSkipSoftOtAndCollisionDetection() {
        val blocks = parser.parse(
            """
            (HEADER COMMENT)
            /G00 X14.0 Z5.0 ; INLINE COMMENT
            """.trimIndent()
        )
        assertEquals("HEADER COMMENT", blocks[0].comments.first())
        assertTrue(blocks[1].isBlockSkip)
        assertEquals("INLINE COMMENT", blocks[1].comments.first())

        // Soft OT 1 on Non-Guide Bush (Z1 max = 50.5)
        val ngbConfig = Sb20rManualCatalog.defaultPresets().first { !it.isGuideBush }
        val ot1 = analyzer.analyzeAndBuild("T200\nG00 X14.0 Z60.0", MachinePath.PATH1, ngbConfig, defaultTools)
        assertTrue(ot1.report.diagnostics.any { it.code == "OT500" })

        // Soft OT 3 on PATH2 (X2 > 1.0 && Z2 > 50.0 -> OT504)
        val ot3 = analyzer.analyzeAndBuild("T2000\nG00 X5.0 Z65.0", MachinePath.PATH2, defaultConfig, defaultTools)
        assertTrue(ot3.report.diagnostics.any { it.code == "OT504" })

        // Rapid collision into solid bar stock (Ø12mm stock, rapid to X4.0 at Z10.0)
        val col = analyzer.analyzeAndBuild("T200\nG00 X14.0 Z10.0\nG00 X4.0 Z10.0", MachinePath.PATH1, defaultConfig, defaultTools)
        assertTrue(col.report.diagnostics.any { it.code == "COLLISION" })
    }

    @Test
    fun test15_inchUnitConversionG20() {
        val code = """
            G20
            T200
            G00 X0.5 Z1.0
        """.trimIndent()
        val res = analyzer.analyzeAndBuild(code, MachinePath.PATH1, defaultConfig, defaultTools, UnitSystem.MM)
        val last = res.segments.last()
        assertEquals(12.7, last.endX, 0.01)
        assertEquals(25.4, last.endZ, 0.01)
    }
}
