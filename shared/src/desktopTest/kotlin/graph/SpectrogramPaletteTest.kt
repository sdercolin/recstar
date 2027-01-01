package graph

import kotlinx.serialization.json.Json
import model.AppPreference
import ui.screen.SpectrogramPalettes
import ui.screen.builtInRamps
import ui.screen.parseRamp
import ui.screen.savedRamp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SpectrogramPaletteTest {
    @Test
    fun defaultsOff() {
        assertNull(Json.decodeFromString(AppPreference.serializer(), "{}").spectrogramPalette)
        assertNull(savedRamp(builtInRamps, null))
        assertEquals("Viridis", savedRamp(builtInRamps, "Viridis")?.name)
    }

    @Test
    fun removedPaletteDisablesAnalysis() {
        val custom = parseRamp(
            """{"name":"Trial","items":[{"color":"#000000","weight":0},{"color":"#FFFFFF","weight":1}]}""",
        )
        var loads = 0
        val catalog = SpectrogramPalettes {
            loads++
            if (loads == 1) builtInRamps + custom else builtInRamps
        }
        assertNull(catalog.resolve(null))
        assertNotNull(catalog.resolve("Viridis"))
        assertEquals(0, loads)
        repeat(5) { assertNotNull(catalog.resolve(custom.name)) }
        assertEquals(1, loads)
        catalog.refresh()
        assertNull(catalog.resolve(custom.name))
        assertEquals(2, loads)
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
