package graph

import audio.WavData
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.*

// RecStar emits cumulative buffers. Revisit only the unfinished right edge.
internal class Spectrum(private val rate: Int) {
    private val n = if (rate > 48000) 2048 else 1024
    private val hop = rate / 100
    private val window = DoubleArray(n) { .5 - .5 * cos(2 * PI * it / n) }
    private val re = DoubleArray(n)
    private val im = DoubleArray(n)
    private val complete = mutableListOf<ByteArray>()
    private var length = 0

    suspend fun update(data: WavData): List<ByteArray> {
        if (data.size < length) complete.clear()
        length = data.size
        if (data.isEmpty() || data.first().isEmpty()) return emptyList()
        val context = currentCoroutineContext()
        while (complete.size * hop + hop / 2 + n / 2 <= length) {
            context.ensureActive()
            complete.add(column(data, complete.size))
        }
        val result = complete.toMutableList()
        while (result.size * hop < length) result.add(column(data, result.size))
        return result
    }

    private fun column(
        data: WavData,
        index: Int,
    ): ByteArray {
        val start = index * hop + hop / 2 - n / 2
        im.fill(0.0)
        for (i in re.indices) {
            val frame = data.getOrNull(start + i)
            re[i] = if (frame == null || frame.isEmpty()) 0.0 else frame.average() * window[i]
        }
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tmp = re[i]
                re[i] = re[j]
                re[j] = tmp
            }
        }
        var step = 2
        while (step <= n) {
            val cr = cos(-2 * PI / step)
            val ci = sin(-2 * PI / step)
            var wr = 1.0
            var wi = 0.0
            for (k in 0 until step / 2) {
                for (a in k until n step step) {
                    val b = a + step / 2
                    val r = re[b] * wr - im[b] * wi
                    val s = im[b] * wr + re[b] * wi
                    re[b] = re[a] - r
                    im[b] = im[a] - s
                    re[a] += r
                    im[a] += s
                }
                val next = wr * cr - wi * ci
                wi = wr * ci + wi * cr
                wr = next
            }
            step *= 2
        }
        return ByteArray(n * 10000 / rate + 1) { k ->
            val db = 10 * log10(1e-12 + (re[k] * re[k] + im[k] * im[k]) * 16 / n / n)
            ((db + 85) * 3).toInt().coerceIn(0, 255).toByte()
        }
    }
}
