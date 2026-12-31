package graph
import kotlin.test.*
import kotlin.math.*
import model.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class AdvancedSpectrumTest {
    private fun tone(rate:Int) = Array(rate/5) { floatArrayOf((.5*sin(2*PI*1000*it/rate)).toFloat()) }
    @Test fun settings() {
        assertEquals(SpectrumOptions(),Json.decodeFromString(AppPreference.serializer(), "{}").spectrumOptions)
        val p = AppPreference(spectrumOptions=SpectrumOptions(mel=12, contrast=true))
        assertEquals(p,Json.decodeFromString(AppPreference.serializer(),Json.encodeToString(AppPreference.serializer(),p)))
        for (v in listOf(SpectrumOptions(points=0),SpectrumOptions(hop=0),SpectrumOptions(low=0), SpectrumOptions(mel=-1))) assertFalse(v.valid())
    }
    @Test fun windows() = runBlocking {
        for (rate in listOf(44100,48000,96000)) for (w in WindowShape.values()) {
            val config = SpectrumOptions(points=2, hop=110, shape=w, mel=10, limit=20000)
            val a = Spectrum(rate,config)
            val data = tone(rate)
            a.update(data.copyOfRange(0,data.size/2+13))
            val out = a.update(data)
            val reference = Spectrum(rate,config).update(data)
            assertEquals(reference.size,out.size)
            assertTrue(out.size in 40..41)
            out.forEachIndexed { i,v -> assertContentEquals(reference[i],v) }
            val frame = out[12]
            val peak = frame.indices.maxBy { frame[it].toInt() and 255 }
            assertTrue(abs(peak-100) <= 4, "peak $peak at $rate $w")
        }
    }
    @Test fun limitsAndGain() = runBlocking {
        val data = tone(44100)
        val c = SpectrumOptions(limit=48000, size=777)
        val a = Spectrum(44100,c).update(data)[8]
        assertEquals(513,a.size)
        val b = Spectrum(44100,c.copy(high=20)).update(data)[8]
        assertTrue(a.maxOf { it.toInt() and 255 } > b.maxOf { it.toInt() and 255 })
        val silent = Spectrum(44100,c).update(Array(2000){floatArrayOf(0f)})
        assertTrue(silent.all { row -> row.all { it.toInt()==0 } })
    }
}
