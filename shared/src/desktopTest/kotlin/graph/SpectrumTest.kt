package graph

import kotlinx.coroutines.runBlocking
import ui.screen.parseRamp
import kotlin.math.*
import kotlin.test.*

class SpectrumTest {
    @Test
    fun toneAndIncrementalFrames() =
        runBlocking {
            for (rate in listOf(44100, 48000, 96000)) {
                val n = if (rate == 96000) 2048 else 1024
                val tone = Array(rate / 5) { floatArrayOf((.5 * sin(2 * PI * 1000 * it / rate)).toFloat()) }
                val analyzer = Spectrum(rate)
                analyzer.update(tone.copyOfRange(0, tone.size / 2))
                val columns = analyzer.update(tone)
                val reference = Spectrum(rate).update(tone)
                assertEquals(20, columns.size)
                columns.forEachIndexed { i, col -> assertContentEquals(reference[i], col) }
                val peak = columns[8].indices.maxBy { columns[8][it].toInt() and 255 }
                assertEquals((1000.0 * n / rate).roundToInt(), peak)
                assertTrue(analyzer.update(emptyArray()).isEmpty())
            }
        }

    @Test
    fun weightedStops() {
        val ramp = parseRamp(
            """{"name":"Test","items":[{"color":"#000000","weight":0},""" +
                """{"color":"#80FF0000","weight":1},{"color":"#FFFFFF","weight":2}]}""",
        )
        assertEquals(1f, ramp.colors[85].red)
        assertEquals(0f, ramp.colors[85].green)
        assertEquals(128f / 255, ramp.colors[85].alpha, .001f)
    }
}
