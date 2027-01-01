package graph

import kotlinx.serialization.json.Json
import model.AppPreference
import ui.screen.builtInRamps
import ui.screen.parseRamp
import ui.screen.savedRamp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReviewTest {
    @Test
    fun defaultsOff() {
        assertEquals("Off", Json.decodeFromString(AppPreference.serializer(), "{}").spectrogramPalette)
        assertEquals("Off", savedRamp(builtInRamps, null).name)
        assertEquals("Viridis", savedRamp(builtInRamps, "Viridis").name)
    }

    @Test
    fun removedPaletteDisablesAnalysis() {
        val custom = parseRamp(
            """{"name":"Trial","items":[{"color":"#000000","weight":0},{"color":"#FFFFFF","weight":1}]}""",
        )
        assertTrue(savedRamp(builtInRamps + custom, custom.name).enabled)
        val removed = savedRamp(builtInRamps, custom.name)
        assertEquals("Off", removed.name)
        assertFalse(removed.enabled)
        assertFalse(savedRamp(builtInRamps, null).enabled)
        assertTrue(savedRamp(builtInRamps, "Viridis").enabled)
    }

    @Test
    fun skippedSegments() {
        val text = """{"name":"Test","items":[{"color":"#000000","weight":0},""" +
            """{"color":"#FF0000","weight":0},{"color":"#FFFFFF","weight":1}]}"""
        val colors = parseRamp(text).colors
        assertEquals(colors[128].red, colors[128].green)
        assertEquals(0f, colors.first().red)
        assertEquals(1f, colors.last().blue)
        assertFails { parseRamp(text.replace(":1}", ":-1}")) }
    }
}
