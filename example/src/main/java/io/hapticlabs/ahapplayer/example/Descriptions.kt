package io.hapticlabs.ahapplayer.example

import io.hapticlabs.engine.FrequencyRange
import io.hapticlabs.engine.HapticMetadata
import io.hapticlabs.hapticlabsplayer.core.HapticCapabilities
import kotlin.math.roundToInt
import kotlin.time.DurationUnit

/**
 * How each haptic support level plays, by level.
 */
val HAPTIC_SUPPORT_LEVEL_DESCRIPTIONS = listOf(
    "No haptics, as there is no vibrator. The audio plays alone.",
    "Turns the vibrator on while the mixed amplitude isn't 0.",
    "Amplitude steps following the mixed amplitude.",
    "An OGG with the haptics and the audio.",
    "Envelope effects following the mixed amplitude and frequency, or the haptics engine of the OS " +
        "where the device has one.",
)

/**
 * @return What the device supports, such as "Haptic support level 4: on/off, amplitude control,
 * OGGs and envelope effects"
 */
fun describe(capabilities: HapticCapabilities): String {
    val supported = listOfNotNull(
        "on/off".takeIf { capabilities.supportsOnOff },
        "amplitude control".takeIf { capabilities.supportsAmplitudeControl },
        "OGGs".takeIf { capabilities.supportsAudioCoupled },
        "envelope effects".takeIf { capabilities.supportsEnvelopeEffects },
        "the OS's haptics engine".takeIf { capabilities.supportsVendorHaptics },
    )
    return "Haptic support level ${capabilities.hapticSupportLevel}: ${joinAsSentence(supported) ?: "no vibration"}"
}

/**
 * @return The hertz that frequencies from 0 to 1 play at, such as "Frequencies from 0 to 1 play at
 * 80 Hz to 230 Hz, as the device doesn't tell its range"
 */
fun describe(frequencyRange: FrequencyRange): String {
    val hertz = "Frequencies from 0 to 1 play at ${frequencyRange.minHz.roundToInt()} Hz to " +
        "${frequencyRange.maxHz.roundToInt()} Hz"
    return if (frequencyRange == FrequencyRange.DEFAULT) "$hertz, as the device doesn't tell its range" else hertz
}

/**
 * @return What an .ahap file plays, such as "Plays 1.8s · audio of chime.wav"
 */
fun describe(metadata: HapticMetadata): String {
    val duration = if (metadata.duration.isInfinite()) {
        "Plays until aborted"
    } else {
        "Plays ${metadata.duration.toString(DurationUnit.SECONDS, 1)}"
    }
    val media = joinAsSentence(metadata.mediaPaths.distinct()) ?: return "$duration · haptics only"
    return "$duration · ${if (metadata.referencesAudio) "audio of" else "no audio in"} $media"
}

fun formatSeconds(millis: Long): String = "${millis / 1000.0} s"

fun formatScale(scale: Double): String = "×$scale"

fun formatOffset(offset: Double): String = if (offset > 0) "+$offset" else "$offset"

fun formatPercentage(fraction: Double): String = "${(fraction * 100).roundToInt()} %"

/**
 * @return [items] joined like "a, b and c", or null if there are none
 */
private fun joinAsSentence(items: List<String>): String? = when (items.size) {
    0 -> null
    1 -> items.single()
    else -> "${items.dropLast(1).joinToString(", ")} and ${items.last()}"
}
