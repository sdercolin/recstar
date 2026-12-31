package model

import kotlinx.serialization.Serializable

@Serializable
enum class WindowShape { Hamming, Hanning, Rectangular, Triangular, Blackman, BlackmanHarris, Bartlett }

@Serializable
data class SpectrumOptions(
    val points: Int = 1,
    val hop: Int = 441,
    val size: Int = 1024,
    val shape: WindowShape = WindowShape.Hanning,
    val mel: Int = 0,
    val limit: Int = 10000,
    val low: Int = -85,
    val high: Int = 0,
    val contrast: Boolean = false,
) {
    fun valid() = points in 1..30 && hop in 64..2048 && size in 128..4096 &&
        mel in 0..100 && limit in 5000..48000 && low in -140..19 && high in -139..20 && low < high
}
