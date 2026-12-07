package io.hapticlabs.ahapplayer.example

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * What the app passes to AhapPlayer's `play`. It preloads and unloads for [hapticSupportLevel].
 */
data class PlayOptions(
    /** From 0 to 4, or null for the device's */
    val hapticSupportLevel: Int? = null,
    val seekMillis: Long = 0,
    val amplitudeScale: Double = 1.0,
    val frequencyOffset: Double = 0.0,
    val durationScale: Double = 1.0,
    val accuratePulses: Boolean = false,
    val audioVolume: Double = 1.0,
)

// Exact values, as each combination of scales other than 1 and offsets other than 0 renders an OGG
// of its own on level 3
private val SEEK_MILLIS_CHOICES = (0..8).map { it * 250L }
private val AMPLITUDE_SCALE_CHOICES = (0..8).map { it * 0.25 }
private val FREQUENCY_OFFSET_CHOICES = (-4..4).map { it * 0.25 }
private val DURATION_SCALE_CHOICES = listOf(0.25, 0.5, 0.75, 1.0, 1.5, 2.0, 3.0, 4.0)
private val AUDIO_VOLUME_CHOICES = (0..4).map { it * 0.25 }

/**
 * Chooses the haptic support level and the options to play with.
 */
@Composable
fun PlayOptionsCard(options: PlayOptions, deviceHapticSupportLevel: Int, onOptionsChange: (PlayOptions) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Haptic support level", style = MaterialTheme.typography.titleMedium)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (level in listOf(null) + (0..4)) {
                    FilterChip(
                        selected = level == options.hapticSupportLevel,
                        onClick = { onOptionsChange(options.copy(hapticSupportLevel = level)) },
                        label = { Text(level?.toString() ?: "Device's ($deviceHapticSupportLevel)") },
                    )
                }
            }
            Text(
                HAPTIC_SUPPORT_LEVEL_DESCRIPTIONS[options.hapticSupportLevel ?: deviceHapticSupportLevel],
                style = MaterialTheme.typography.bodySmall,
            )

            Text("Play options", style = MaterialTheme.typography.titleMedium)
            ChoiceSlider("Seek", SEEK_MILLIS_CHOICES, options.seekMillis, ::formatSeconds) {
                onOptionsChange(options.copy(seekMillis = it))
            }
            ChoiceSlider("Amplitude scale", AMPLITUDE_SCALE_CHOICES, options.amplitudeScale, ::formatScale) {
                onOptionsChange(options.copy(amplitudeScale = it))
            }
            ChoiceSlider("Frequency offset", FREQUENCY_OFFSET_CHOICES, options.frequencyOffset, ::formatOffset) {
                onOptionsChange(options.copy(frequencyOffset = it))
            }
            ChoiceSlider("Duration scale", DURATION_SCALE_CHOICES, options.durationScale, ::formatScale) {
                onOptionsChange(options.copy(durationScale = it))
            }
            Text(
                "Stretches the audio along, keeping its pitch, by ×0.5 to ×2. Beyond that, the haptics " +
                    "and the audio drift apart.",
                style = MaterialTheme.typography.bodySmall,
            )
            LabeledSwitch("Accurate pulses", options.accuratePulses) {
                onOptionsChange(options.copy(accuratePulses = it))
            }
            Text(
                "On levels 1, 2 and 4, plays pulses as click, tick and low tick primitives, with the " +
                    "vibration silent around each for about a tenth of a second, instead of as short " +
                    "bursts among it. The haptics engine of the OS plays them on top of the vibration " +
                    "either way.",
                style = MaterialTheme.typography.bodySmall,
            )
            ChoiceSlider("Audio volume", AUDIO_VOLUME_CHOICES, options.audioVolume, ::formatPercentage) {
                onOptionsChange(options.copy(audioVolume = it))
            }
            TextButton(onClick = { onOptionsChange(PlayOptions(hapticSupportLevel = options.hapticSupportLevel)) }) {
                Text("Reset play options")
            }
        }
    }
}

/**
 * A slider that selects one of [choices], which contain [selected].
 *
 * @param format Formats a choice for display
 */
@Composable
private fun <T> ChoiceSlider(
    label: String,
    choices: List<T>,
    selected: T,
    format: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column {
        Text("$label: ${format(selected)}", style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = choices.indexOf(selected).toFloat(),
            onValueChange = { onSelect(choices[it.roundToInt()]) },
            valueRange = 0f..choices.lastIndex.toFloat(),
            // The positions between the ends
            steps = choices.size - 2,
        )
    }
}

/**
 * A switch with [label] in front of it.
 */
@Composable
private fun LabeledSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
