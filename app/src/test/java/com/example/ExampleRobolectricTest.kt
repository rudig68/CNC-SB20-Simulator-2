package com.example

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Offline JVM verification of app resources, bundled SB-20R JSON database,
 * and strict 100% offline manifest policy (zero INTERNET permission).
 */
class ExampleRobolectricTest {

    private fun resolveAppFile(relativePath: String): File {
        val direct = File(relativePath)
        if (direct.exists()) return direct
        return File("app/$relativePath")
    }

    @Test
    fun `strings xml contains Star SB20 Toolpath Studio app name`() {
        val stringsXml = resolveAppFile("src/main/res/values/strings.xml").readText()
        assertTrue(stringsXml.contains("<string name=\"app_name\">Star SB20 Toolpath Studio</string>"))
    }

    @Test
    fun `bundled offline SB20R config JSON asset contains verified presets`() {
        val jsonText = resolveAppFile("src/main/assets/sb20r_type_g_config.json").readText()
        assertTrue(jsonText.contains("\"sb20r_gb_6sta\""))
        assertTrue(jsonText.contains("\"sb20r_gb_7sta\""))
        assertTrue(jsonText.contains("\"sb20r_ngb_6sta\""))
        assertTrue(jsonText.contains("\"G125\""))
        assertTrue(jsonText.contains("\"G300\""))
    }

    @Test
    fun `manifest declares zero INTERNET permission for 100 percent offline guarantee`() {
        val manifest = resolveAppFile("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("android.permission.INTERNET"))
    }
}
