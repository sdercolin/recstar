package ui.screen

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

internal actual fun spectrumBitmap(
    width: Int,
    height: Int,
    pixels: IntArray,
): ImageBitmap {
    val bytes = ByteArray(pixels.size * 4)
    pixels.forEachIndexed { index, argb ->
        val alpha = argb ushr 24
        val offset = index * 4
        for (channel in 0..2) {
            val value = (argb ushr (channel * 8)) and 255
            bytes[offset + channel] = ((value * alpha + 127) / 255).toByte()
        }
        bytes[offset + 3] = alpha.toByte()
    }
    val bitmap = Bitmap()
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
    check(bitmap.installPixels(info, bytes, width * 4))
    return bitmap.asComposeImageBitmap()
}
