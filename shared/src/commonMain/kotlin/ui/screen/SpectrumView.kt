package ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.Paths
import kotlinx.serialization.json.*

internal class Ramp(val name: String, val colors: List<Color>)

internal fun parseRamp(text: String): Ramp {
    val json = Json.parseToJsonElement(text.removePrefix("\uFEFF")).jsonObject
    require(json.getValue("name").jsonPrimitive.isString)
    val name = json.getValue("name").jsonPrimitive.content.trim()
    require(name.isNotEmpty() && name != "Off")
    val items = json.getValue("items").jsonArray
    require(items.size in 2..65536)
    var sum = 0.0
    val stops = items.mapIndexed { i, item ->
        val hex = item.jsonObject.getValue("color").jsonPrimitive.content.removePrefix("#")
        require((hex.length == 6 || hex.length == 8) && hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' })
        val weight = item.jsonObject.getValue("weight").jsonPrimitive.double
        require(if (i == 0) weight == 0.0 else weight > 0)
        sum += weight
        val argb = if (hex.length == 6) "FF$hex" else hex
        sum to argb.toLong(16)
    }
    require(sum.isFinite())
    var k = 1
    return Ramp(name, List(256) { index ->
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
    })
}

private val folder get() = Paths.appRoot.resolve("spectrogram-palettes")
private val choice get() = folder.resolve("selected.txt")

internal fun palettes(): List<Ramp> {
    val custom = runCatching {
        folder.mkdirs()
        folder.listFiles().filter {
            it.isFile && it.name.endsWith(".json", true) && !it.name.endsWith(".example.json", true)
        }.sortedBy { it.name }.mapNotNull { runCatching { parseRamp(it.readText()) }.getOrNull() }
    }.getOrDefault(emptyList())
    return (builtInRamps + custom).distinctBy { it.name }.sortedBy { it.name == "Off" }
}

internal fun savedRamp(options: List<Ramp>, name: String?): Ramp {
    val saved = name ?: runCatching { choice.readText().trim() }.getOrNull()
    return options.find { it.name == saved } ?: builtInRamps.first()
}

@Composable
internal fun SpectrumView(
    modifier: Modifier,
    columns: List<ByteArray>,
    ramp: Ramp,
    samples: Int,
    progress: Float?,
    cursor: Color,
    contrast: Boolean,
) {
    if (columns.isEmpty() || samples == 0 || ramp.colors.isEmpty()) return
    val strips = columns.chunked(64).map { block ->
        remember(block, ramp, contrast) {
            val height = block.first().size
            val bitmap = ImageBitmap(block.size, height)
            val canvas = androidx.compose.ui.graphics.Canvas(bitmap)
            val paint = Paint().apply { isAntiAlias = false }
            block.forEachIndexed { x, col ->
                col.forEachIndexed { bin, level ->
                    val c = ramp.colors[level.toInt() and 255]
                    paint.color = if (contrast && c.alpha < 1f) c.copy(red = c.red*c.alpha, green = c.green*c.alpha, blue = c.blue*c.alpha) else c
                    val y = height - bin - 1f
                    canvas.drawRect(x.toFloat(), y, x + 1f, y + 1f, paint)
                }
            }
            bitmap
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

internal fun importPalette(source: io.File): String {
    require(source.name.endsWith(".json", true) && !source.name.endsWith(".example.json", true)) {
        "Choose a palette ending in .json, excluding .example.json files."
    }
    val text = source.readText()
    val ramp = runCatching { parseRamp(text) }.getOrElse {
        error("Invalid palette JSON. Check the name, hex colors and weights. Start with weight 0.")
    }
    require(palettes().none { it.name.equals(ramp.name, ignoreCase = true) }) {
        "A palette named “" + ramp.name + "” already exists. Select it or rename the palette in the JSON."
    }
    val target = folder.resolve(source.name)
    require(!target.exists() && folder.listFiles().none { it.name.equals(source.name, ignoreCase = true) }) {
        "A file named “" + source.name + "” already exists. Rename the new file and try again."
    }
    source.copyTo(target, overwrite = false)
    return ramp.name
}
