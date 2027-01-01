package graph

import audio.WavData
import audio.WavReader
import io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import ui.common.ErrorNotifier

class WaveformPainter(
    private val recordingFlow: Flow<WavData>,
    private val coroutineScope: CoroutineScope,
    private val errorNotifier: ErrorNotifier,
    private val recordingRate: () -> Int,
) {
    private var pointPerPixel = 60

    // Layers: [channel][point][max/min]
    private val _flow = MutableStateFlow(emptyArray<Array<FloatArray>>())
    val flow: Flow<Array<Array<FloatArray>>> = _flow

    val spectrum = MutableStateFlow<List<ByteArray>>(emptyList())
    private var analysis: Job? = null

    private var enabled = true

    fun setSpectrumEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        resetSpectrum()
        if (value) {
            if (job?.isActive == true) analyzeRecording() else consumePendingFile()
        }
    }

    private fun resetSpectrum() {
        analysis?.cancel()
        spectrum.value = emptyList()
    }

    private val wavReader = WavReader()

    private var pendingFile: File? = null

    fun switch(file: File) {
        pendingFile = file
        if (job?.isActive == true) return
        consumePendingFile()
    }

    private fun consumePendingFile() {
        val file = pendingFile ?: return
        resetSpectrum()
        if (file.isFile) {
            runCatching {
                wavReader.readSample(file)
            }.onFailure {
                errorNotifier.notify(it)
            }.onSuccess {
                _flow.value = getSampledData(it.frames)
                if (!enabled) return@onSuccess
                val analyzer = Spectrum(it.rate)
                analysis = coroutineScope.launch {
                    spectrum.value = kotlinx.coroutines.withContext(Dispatchers.Default) { analyzer.update(it.frames) }
                }
            }
        } else {
            _flow.value = emptyArray()
        }
    }

    private var job: Job? = null

    fun onStartRecording() {
        job?.cancel()
        resetSpectrum()
        if (enabled) analyzeRecording()
        job = coroutineScope.launch(Dispatchers.Default) {
            recordingFlow.collect { data ->
                _flow.value = getSampledData(data)
            }
        }
    }

    private fun analyzeRecording() {
        val analyzer = Spectrum(recordingRate())
        analysis = coroutineScope.launch {
            recordingFlow.collect { data ->
                spectrum.value = kotlinx.coroutines.withContext(Dispatchers.Default) { analyzer.update(data) }
            }
        }
    }

    fun clear() {
        resetSpectrum()
        job?.cancel()
        job = null
        _flow.value = emptyArray()
    }

    private fun getSampledData(data: WavData): Array<Array<FloatArray>> {
        val channelSize = data.firstOrNull()?.size ?: return emptyArray()
        val result = Array(channelSize) { mutableListOf<FloatArray>() }

        for (channelIndex in result.indices) {
            val sampledData = Array(data.size / pointPerPixel) { FloatArray(2) }
            for (frameIndex in sampledData.indices) {
                var max = 0f
                var min = 0f
                for (j in 0 until pointPerPixel) {
                    val index = frameIndex * pointPerPixel + j
                    if (index >= data.size) break
                    val value = data[index][channelIndex]
                    if (value > max) max = value
                    if (value < min) min = value
                }
                sampledData[frameIndex][0] = max
                sampledData[frameIndex][1] = min
            }
            result[channelIndex].addAll(sampledData)
        }
        return result.map { it.toTypedArray() }.toTypedArray()
    }

    fun onStopRecording(isSwitchingScheduled: Boolean) {
        coroutineScope.launch {
            resetSpectrum()
            job?.cancelAndJoin()
            job = null
            if (!isSwitchingScheduled) {
                consumePendingFile()
            }
        }
    }

    fun dispose() {
        resetSpectrum()
        job?.cancel()
        job = null
        pendingFile = null
    }
}
