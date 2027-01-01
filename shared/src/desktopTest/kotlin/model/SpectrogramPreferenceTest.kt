package model

import kotlin.test.Test
import kotlin.test.assertEquals

class SpectrogramPreferenceTest {
    @Test
    fun resetRestoresOnlyTheDivider() {
        for (palette in listOf("Off", "Viridis", "Custom")) {
            val original = AppPreference(spectrogramPalette = palette, guideAudioVolume = 0.4f)
            for (height in listOf(0.1f, 0.5f, 0.9f)) {
                val reset = original.copy(spectrogramHeight = height).resetSpectrogramDivider()
                assertEquals(original, reset)
                assertEquals(reset, reset.resetSpectrogramDivider())
            }
        }
    }
}
