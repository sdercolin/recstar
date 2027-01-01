package ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.Paths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.*
import model.SPECTROGRAM_OFF
import ui.string.Strings

internal class Ramp(val name: String, val colors: List<Color>) {
    val enabled: Boolean get() = colors.isNotEmpty()
}

internal fun parseRamp(text: String): Ramp {
    val json = Json.parseToJsonElement(text.removePrefix("\uFEFF")).jsonObject
    require(json.getValue("name").jsonPrimitive.isString)
    val name = json.getValue("name").jsonPrimitive.content.trim()
    require(name.isNotEmpty() && name != SPECTROGRAM_OFF)
    val items = json.getValue("items").jsonArray
    require(items.size in 2..65536)
    var sum = 0.0
    val stops = items.mapIndexedNotNull { i, item ->
        val hex = item.jsonObject.getValue("color").jsonPrimitive.content.removePrefix("#")
        require((hex.length == 6 || hex.length == 8) && hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' })
        val weight = item.jsonObject.getValue("weight").jsonPrimitive.double
        require(if (i == 0) weight == 0.0 else weight >= 0)
        if (i > 0 && weight == 0.0) return@mapIndexedNotNull null
        sum += weight
        val argb = if (hex.length == 6) "FF$hex" else hex
        sum to argb.toLong(16)
    }
    require(sum.isFinite())
    if (stops.size == 1) return Ramp(name, List(256) { Color(stops.first().second.toInt()) })
    var k = 1
    return Ramp(
        name,
        List(256) { index ->
            val target = sum * (index / 255.0)
            while (k < stops.lastIndex && target > stops[k].first) k++
            val (left, a) = stops[k - 1]
            val (right, b) = stops[k]
            val t = (target - left) / (right - left)

            fun component(shift: Int): Int {
                val x = (a shr shift) and 255L
                val y = (b shr shift) and 255L
                return (x + (y - x) * t + .5).toInt()
            }
            Color(component(16), component(8), component(0), component(24))
        },
    )
}

private val folder get() = Paths.appRoot.resolve("spectrogram-palettes")

internal fun palettes(): List<Ramp> {
    val custom = runCatching {
        folder.mkdirs()
        folder.listFiles().filter {
            it.isFile && it.name.endsWith(".json", true)
        }.sortedBy { it.name }.mapNotNull { runCatching { parseRamp(it.readText()) }.getOrNull() }
    }.getOrDefault(emptyList())
    return (builtInRamps + custom).distinctBy { it.name }.sortedBy { it.name == SPECTROGRAM_OFF }
}

internal fun savedRamp(
    options: List<Ramp>,
    name: String?,
): Ramp {
    return options.find { it.name == name } ?: builtInRamps.first { it.name == SPECTROGRAM_OFF }
}

internal class SpectrogramPalettes(private val load: () -> List<Ramp>) {
    private val cached = MutableStateFlow<List<Ramp>?>(null)
    val options = cached.asStateFlow()

    fun refresh() {
        cached.value = load()
    }

    fun resolve(name: String?): Ramp {
        if (cached.value == null && name != null && builtInRamps.none { it.name == name }) {
            refresh()
        }
        return savedRamp(cached.value ?: builtInRamps, name)
    }
}

internal val spectrogramPalettes = SpectrogramPalettes(::palettes)

internal expect fun spectrumBitmap(
    width: Int,
    height: Int,
    pixels: IntArray,
): ImageBitmap

@Composable
internal fun SpectrumView(
    modifier: Modifier,
    columns: List<ByteArray>,
    ramp: Ramp,
    samples: Int,
    progress: Float?,
    cursor: Color,
) {
    if (columns.isEmpty() || samples == 0 || ramp.colors.isEmpty()) return
    val strips = columns.chunked(64).map { block ->
        remember(block, ramp) {
            val height = block.first().size
            val pixels = IntArray(block.size * height)
            block.forEachIndexed { x, column ->
                column.forEachIndexed { bin, level ->
                    pixels[(height - bin - 1) * block.size + x] = ramp.colors[level.toInt() and 255].toArgb()
                }
            }
            spectrumBitmap(block.size, height, pixels)
        }
    }
    Canvas(modifier) {
        val width = size.width.toInt()
        val span = minOf(width, samples)
        val left = width - span
        val height = size.height.toInt()
        if (height <= 0 || span <= 0) return@Canvas
        var start = left
        strips.forEachIndexed { i, bitmap ->
            val end = left + ((i * 64 + bitmap.width).toLong() * span / columns.size).toInt()
            if (end > start) drawImage(bitmap, dstOffset = IntOffset(start, 0), dstSize = IntSize(end - start, height))
            start = end
        }
        if (progress != null && progress in 0f..1f) {
            val x = left + progress * span
            drawLine(cursor, Offset(x, 0f), Offset(x, size.height), 2f)
        }
    }
}

internal class PaletteException(val reason: Strings) : IllegalArgumentException()

internal fun importPalette(source: io.File): String {
    if (!source.name.endsWith(".json", true)) throw PaletteException(Strings.PreferenceSpectrogramPaletteInvalid)
    val text = source.readText()
    val ramp = runCatching { parseRamp(text) }.getOrElse {
        throw PaletteException(Strings.PreferenceSpectrogramPaletteInvalid)
    }
    val options = palettes()
    val target = folder.resolve(source.name)
    if (options.any { it.name.equals(ramp.name, ignoreCase = true) } ||
        target.exists() || folder.listFiles().any { it.name.equals(source.name, ignoreCase = true) }
    ) {
        throw PaletteException(Strings.PreferenceSpectrogramPaletteDuplicate)
    }
    source.copyTo(target, overwrite = false)
    return ramp.name
}
