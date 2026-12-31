package graph

import audio.WavData
import model.*
import kotlin.math.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// RecStar emits cumulative buffers. Revisit only the unfinished right edge.
internal class Spectrum(private val rate: Int, private val opts: SpectrumOptions = SpectrumOptions()) {
    init { require(opts.valid() && rate > 0) }
    private val scale = if (rate > 48000) 2 else 1
    private val lengthSamples = opts.size * scale
    private val n = generateSequence(128) { it * 2 }.first { it >= lengthSamples }
    private val hop = (opts.hop * rate / 44100.0).roundToInt().coerceAtLeast(1)
    private val window = DoubleArray(lengthSamples) { i ->
        val t = 2 * PI * i / lengthSamples
        val center = (lengthSamples - 1) / 2.0
        when (opts.shape) {
            WindowShape.Hanning -> .5 - .5 * cos(t)
            WindowShape.Hamming -> .54 - .46 * cos(t)
            WindowShape.Rectangular -> 1.0
            WindowShape.Blackman -> .42 - .5 * cos(t) + .08 * cos(2*t)
            WindowShape.BlackmanHarris -> .35875 - .48829*cos(t) + .14128*cos(2*t) - .01168*cos(3*t)
            WindowShape.Triangular -> 1 - abs(i-center) / ((lengthSamples+1)/2.0)
            WindowShape.Bartlett -> 1 - abs(i-center) / center
        }
    }
    private val gain = 4.0 / window.sum().let { it * it }
    private val top = min(rate/2, opts.limit)
    private val bins = ceil(top.toDouble()*n/rate).toInt()+1
    private val levels = DoubleArray(bins)
    private val positions = if (opts.mel == 0) {
        DoubleArray(top*n/rate+1) { it.toDouble() }
    } else {
        val end = 2595*log10(1+top/700.0)
        DoubleArray(ceil(end/opts.mel).toInt()+1) {
            (700*(10.0.pow(min(end,it*opts.mel.toDouble())/2595)-1)*n/rate).coerceIn(0.0,bins-1.0)
        }
    }
    private val re = DoubleArray(n)
    private val im = DoubleArray(n)
    private val complete = mutableListOf<ByteArray>()
    private var length = 0

    suspend fun update(data: WavData): List<ByteArray> {
        if (data.size < length) complete.clear()
        length = data.size
        if (data.isEmpty() || data.first().isEmpty()) return emptyList()
        val context = currentCoroutineContext()
        val stride = hop * opts.points
        while (complete.size * stride + stride - hop + hop / 2 + lengthSamples / 2 <= length) {
            context.ensureActive()
            complete.add(group(data, complete.size * opts.points, opts.points))
        }
        val result = complete.toMutableList()
        while (result.size * stride < length) {
            context.ensureActive()
            val remaining = length - result.size * stride
            result.add(group(data, result.size * opts.points, min(opts.points, (remaining - 1) / hop + 1)))
        }
        return result
    }

    private fun group(data: WavData, start: Int, count: Int): ByteArray {
        levels.fill(0.0)
        repeat(count) { column(data, start + it) }
        return ByteArray(positions.size) {
            val pos = positions[it]
            val left = pos.toInt()
            val right = min(left+1, levels.lastIndex)
            val value = levels[left] + (levels[right]-levels[left])*(pos-left)
            (255*value/count).roundToInt().coerceIn(0,255).toByte()
        }
    }

    private fun column(data: WavData, index: Int) {
        val start = index * hop + hop / 2 - lengthSamples / 2
        im.fill(0.0)
        if (lengthSamples < n) re.fill(0.0, lengthSamples)
        for (i in window.indices) {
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
        for (k in levels.indices) {
            val db = 10 * log10(1e-16 + (re[k]*re[k]+im[k]*im[k])*gain)
            levels[k] += ((db-opts.low)/(opts.high-opts.low)).coerceIn(0.0,1.0)
        }
    }
}
