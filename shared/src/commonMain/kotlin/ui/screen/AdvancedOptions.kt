package ui.screen

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import model.SpectrumOptions
import model.WindowShape

private fun SpectrumOptions.fields() = listOf(points, hop, size, mel, limit, low, high).map { it.toString() }

@Composable
internal fun AdvancedOptions(saved: SpectrumOptions, save: (SpectrumOptions) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Item(title = "Advanced Spectrogram Options", info = "FFT, frequency scale and intensity", onClick = { open = true })
    if (!open) return
    var inputs by remember { mutableStateOf(saved.fields()) }
    var shape by remember { mutableStateOf(saved.shape) }
    var contrast by remember { mutableStateOf(saved.contrast) }
    var menu by remember { mutableStateOf(false) }
    fun resetDefaults() {
        val p = SpectrumOptions()
        inputs = p.fields()
        shape = p.shape
        contrast = p.contrast
    }
    val nums = inputs.map { it.toIntOrNull() ?: Int.MIN_VALUE }
    val draft = SpectrumOptions(nums[0], nums[1], nums[2], shape, nums[3], nums[4], nums[5], nums[6], contrast)
    val labels = listOf("Points per pixel", "FFT hop size", "Window size", "Mel step (0 = linear)", "Max frequency (Hz)", "Min intensity (dBFS)", "Max intensity (dBFS)")
    val ranges = listOf(1..30,64..2048,128..4096,0..100,5000..48000,-140..19,-139..20)
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Advanced Spectrogram Options") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    TextButton(onClick = { resetDefaults() }) { Text("Reset defaults") }
                }
                Text("Smaller hops and larger windows use more CPU. Hop size is based on 44.1 kHz. Windows double at 96 kHz.", style = MaterialTheme.typography.caption)
                labels.forEachIndexed { i, label ->
                    val invalid = nums[i] !in ranges[i] || (i >= 5 && nums[5] >= nums[6])
                    OutlinedTextField(
                        value = inputs[i], onValueChange = { v ->
                            if (v.length <= 7) inputs = inputs.toMutableList().apply { set(i, v) }
                        },
                        label = { Text(label) }, singleLine = true, isError = invalid, modifier = Modifier.fillMaxWidth(),
                    )
                    if (invalid) Text("Use " + ranges[i].first + " to " + ranges[i].last + if (i >= 5) ". Minimum must be below maximum." else ".", color = MaterialTheme.colors.error)
                    when (i) {
                        0 -> Text("Higher values average more frames into each pixel.", style = MaterialTheme.typography.caption)
                        2 -> Box {
                            OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) { Text("Window function  ·  " + shape.name + "  ▾") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                WindowShape.values().forEach { option ->
                                    DropdownMenuItem(onClick = { shape = option; menu = false }) { Text(option.name) }
                                }
                            }
                        }
                        4 -> Text("Limited to half the sample rate.", style = MaterialTheme.typography.caption)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Use high alpha contrast", Modifier.weight(1f))
                    Switch(checked = contrast, onCheckedChange = { contrast = it })
                }
                Text("Only affects palettes with transparency.", style = MaterialTheme.typography.caption)
            }
        },
        confirmButton = { TextButton(enabled = draft.valid(), onClick = { save(draft); open = false }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
    )
}
