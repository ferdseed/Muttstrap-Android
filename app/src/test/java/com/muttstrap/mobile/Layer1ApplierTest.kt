package com.muttstrap.mobile

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class Layer1ApplierTest {
    @Test
    fun normalizesBooleanNumberAndStringValues() {
        val out = Layer1Applier.normalizeFlags(
            """
            {
              "FFlagDebugDisplayFPS": true,
              "DFIntTaskSchedulerTargetFps": 240,
              "FIntRobloxGuiBlurIntensity": "0",
              "FFlagDisabled": false
            }
            """.trimIndent(),
        )

        assertEquals("True", out.getString("FFlagDebugDisplayFPS"))
        assertEquals("240", out.getString("DFIntTaskSchedulerTargetFps"))
        assertEquals("0", out.getString("FIntRobloxGuiBlurIntensity"))
        assertEquals("False", out.getString("FFlagDisabled"))
    }

    @Test
    fun dropsUnsupportedAndBlankValues() {
        val out = Layer1Applier.normalizeFlags(
            """
            {
              "FFlagGood": "yes",
              "FFlagNull": null,
              "FFlagObject": {"nested": true},
              "FFlagArray": [1, 2, 3],
              "FFlagEmpty": ""
            }
            """.trimIndent(),
        )

        assertEquals(setOf("FFlagGood"), out.keys().asSequence().toSet())
    }

    @Test
    fun repairsCommonDFlagTypo() {
        assertEquals("DFFlagTest", Layer1Applier.normalizeFlagName("DFlagTest"))
        assertEquals("DFFlagTest", Layer1Applier.normalizeFlagName("DFFlagTest"))
        assertEquals("FFlagTest", Layer1Applier.normalizeFlagName(" FFlagTest "))
    }

    @Test
    fun rejectsInvalidJson() {
        assertThrows(Exception::class.java) {
            Layer1Applier.normalizeFlags("not json")
        }
    }

    @Test
    fun recognizesFlagNames() {
        assertTrue(Layer1Applier.looksLikeFlagName("FFlagAnything"))
        assertTrue(Layer1Applier.looksLikeFlagName("DFIntTaskSchedulerTargetFps"))
        assertTrue(Layer1Applier.looksLikeFlagName("CustomFlag"))
        assertFalse(Layer1Applier.looksLikeFlagName(""))
        assertFalse(Layer1Applier.looksLikeFlagName("lowercase"))
    }

    @Test
    fun serializesNormalizedJson() {
        val out = Layer1Applier.normalizeFlags("""{"FFlagA":"1"}""")
        val reparsed = JSONObject(out.toString(2))
        assertEquals("1", reparsed.getString("FFlagA"))
    }
}
