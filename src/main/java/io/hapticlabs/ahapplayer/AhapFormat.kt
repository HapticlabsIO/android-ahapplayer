package io.hapticlabs.ahapplayer

import android.util.Log
import io.hapticlabs.engine.FrequencyRange
import io.hapticlabs.engine.HapticContent
import io.hapticlabs.engine.HapticFormat
import io.hapticlabs.engine.HapticSource
import io.hapticlabs.engine.MediaClip

/**
 * What .ahap files play, with what they hold that doesn't.
 */
internal class DecodedAhap(val content: HapticContent, val warnings: List<String>)

/**
 * Apple's AHAP format, of Core Haptics patterns. A file plays along with the .ahap files its
 * description lists in `AHAP_FILES`, as Hapticlabs Studio exports haptics that take several
 * patterns.
 *
 * @param frequencyRange The frequencies the device's actuator plays, which the absolute
 * frequencies of files play within
 */
internal class AhapFormat(private val frequencyRange: FrequencyRange) : HapticFormat {
    override val name = ".ahap"

    override fun decode(source: HapticSource): HapticContent {
        val pattern = parseAhap(source.bytes.toString(Charsets.UTF_8))
        val supportingPatterns = pattern.supportingFiles.map { parseAhap(source.readSibling(it).toString(Charsets.UTF_8)) }
        val decoded = decodedAhapOf(listOf(pattern) + supportingPatterns, frequencyRange)
        decoded.warnings.forEach { Log.w(TAG, it) }
        return decoded.content
    }

    private companion object {
        const val TAG = "AhapFormat"
    }
}

/**
 * Turns patterns that play together into layers, pulses and media, as Core Haptics mixes the
 * events of all patterns: each continuous event plays on a layer of its own while it lasts, each
 * transient event as a pulse.
 *
 * @param patterns Each with its own curves, which apply to its events only, and its own kind of
 * frequencies
 * @param frequencyRange The frequencies the device's actuator plays, which absolute frequencies
 * play within
 */
internal fun decodedAhapOf(patterns: List<AhapPattern>, frequencyRange: FrequencyRange): DecodedAhap {
    val voices = patterns.flatMap { voicesOf(it, frequencyRange) }
    return DecodedAhap(
        HapticContent(
            layered(voices.filterIsInstance<Vibration>()).map { layerOf(it) },
            voices.filterIsInstance<Pulse>().map { hapticPulseOf(it) },
            media = patterns.flatMap { mediaClipsOf(it) }
        ),
        patterns.flatMap { it.warnings }.distinct()
    )
}

/**
 * @return The audio events of [pattern] as media, whose paths are relative to the played .ahap file
 */
private fun mediaClipsOf(pattern: AhapPattern): List<MediaClip> =
    pattern.audio.zip(audioVolumesOf(pattern)) { event, volume ->
        MediaClip(event.waveformPath, millisecondsOf(event.time), event.duration?.let { millisecondsOf(it) }, volume.toFloat())
    }
