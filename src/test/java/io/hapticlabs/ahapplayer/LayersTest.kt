package io.hapticlabs.ahapplayer

import io.hapticlabs.engine.FrequencyRange
import io.hapticlabs.engine.HapticPulse
import io.hapticlabs.engine.Layer
import io.hapticlabs.engine.Segment
import org.junit.Assert.assertEquals
import org.junit.Test

class LayersTest {
    @Test
    fun aVibrationPlaysBetweenSilence() {
        val layer = layerOf(listOf(Vibration(listOf(VoicePoint(1.0, 0.5, 0.25), VoicePoint(3.0, 0.5, 0.25)))))

        assertEquals(
            Layer(
                amplitude = listOf(Segment(1000, 0f, 0.5f, fades = false), Segment(2000, 0.5f, 0f, fades = false)),
                frequency = listOf(Segment(3000, 0.25f, 0.25f, fades = false))
            ),
            layer
        )
    }

    @Test
    fun aVibrationFadesBetweenItsPointsAndJumpsWhereTwoAreAtTheSameTime() {
        val layer = layerOf(
            listOf(
                Vibration(
                    listOf(
                        VoicePoint(0.0, 1.0, 0.25),
                        VoicePoint(0.5, 0.5, 0.75),
                        VoicePoint(0.5, 0.25, 0.75),
                        VoicePoint(1.0, 0.0, 0.5)
                    )
                )
            )
        )

        assertEquals(
            Layer(
                amplitude = listOf(
                    Segment(0, 0f, 1f, fades = false),
                    Segment(500, 1f, 0.5f, fades = true),
                    Segment(0, 0.5f, 0.25f, fades = false),
                    Segment(500, 0.25f, 0f, fades = true)
                ),
                frequency = listOf(Segment(500, 0.25f, 0.75f, fades = true), Segment(500, 0.75f, 0.5f, fades = true))
            ),
            layer
        )
    }

    @Test
    fun aLayerHoldsItsFrequencyThroughTheSilenceBetweenVibrations() {
        val layer = layerOf(
            listOf(
                Vibration(listOf(VoicePoint(0.0, 1.0, 0.75), VoicePoint(1.0, 1.0, 0.75))),
                Vibration(listOf(VoicePoint(2.0, 1.0, 0.5), VoicePoint(3.0, 1.0, 0.5)))
            )
        )

        assertEquals(
            Layer(
                amplitude = listOf(
                    Segment(0, 0f, 1f, fades = false),
                    Segment(1000, 1f, 0f, fades = false),
                    Segment(1000, 0f, 1f, fades = false),
                    Segment(1000, 1f, 0f, fades = false)
                ),
                frequency = listOf(Segment(2000, 0.75f, 0.5f, fades = false), Segment(1000, 0.5f, 0.5f, fades = false))
            ),
            layer
        )
    }

    @Test
    fun transientEventsPlayAsPulses() {
        val pattern = AhapPattern(
            transients = listOf(TransientEvent(1.0, 0.8, 0.5)),
            continuous = emptyList(),
            audio = emptyList(),
            curves = emptyList(),
            supportingFiles = emptyList(),
            hasAbsoluteFrequencies = false,
            warnings = emptyList()
        )

        val content = decodedAhapOf(listOf(pattern), FrequencyRange.DEFAULT).content

        assertEquals(listOf(HapticPulse(millisecondsOf(1.0 - pulseSeconds(0.5) / 2), 0.8f, 0.5f)), content.pulses)
        assertEquals(emptyList<Layer>(), content.layers)
    }

    @Test
    fun patternsPlayTogetherOnAsFewLayersAsTheirEventsNeed() {
        val swell = continuousPattern(time = 0.0, duration = 2.0)
        val overlapping = continuousPattern(time = 1.0, duration = 2.0)
        val following = continuousPattern(time = 2.0, duration = 1.0)

        val decoded = decodedAhapOf(listOf(swell, overlapping, following), FrequencyRange.DEFAULT)

        assertEquals(2, decoded.content.layers.size)
        assertEquals(emptyList<String>(), decoded.warnings)
    }

    @Test
    fun allEventsPlayHoweverManyPlayTogether() {
        val decoded = decodedAhapOf(List(7) { continuousPattern(time = 0.0, duration = 1.0) }, FrequencyRange.DEFAULT)

        assertEquals(7, decoded.content.layers.size)
        assertEquals(emptyList<String>(), decoded.warnings)
    }

    @Test
    fun audioEventsBecomeMediaAtTheirTimesAndVolumes() {
        val pattern = AhapPattern(
            transients = emptyList(),
            continuous = emptyList(),
            audio = listOf(AudioEvent(0.0, "a.wav", null, 1.0), AudioEvent(1.25, "sounds/b.mp3", 0.5, 0.8)),
            curves = listOf(ParameterCurve(ControlParameter.AUDIO_VOLUME, listOf(TimedValue(1.0, 0.5)))),
            supportingFiles = emptyList(),
            hasAbsoluteFrequencies = false,
            warnings = listOf("Events of type \"AudioContinuous\" don't play")
        )

        val decoded = decodedAhapOf(listOf(pattern), FrequencyRange.DEFAULT)

        assertEquals(
            listOf(MediaClipValues("a.wav", 0, null, 1f), MediaClipValues("sounds/b.mp3", 1250, 500, 0.4f)),
            decoded.content.media.map { MediaClipValues(it.link, it.startMillis, it.durationMillis, it.volume) }
        )
        assertEquals(emptyList<Layer>(), decoded.content.layers)
        assertEquals(listOf("Events of type \"AudioContinuous\" don't play"), decoded.warnings)
    }
}

/** What a media clip holds, to compare clips by */
private data class MediaClipValues(val link: String, val startMillis: Long, val durationMillis: Long?, val volume: Float)

/** A pattern of one continuous event at full intensity */
private fun continuousPattern(time: Double, duration: Double) = AhapPattern(
    transients = emptyList(),
    continuous = listOf(ContinuousEvent(time, duration, 1.0, 0.5, 0.0, 0.0, 0.0, isSustained = true)),
    audio = emptyList(),
    curves = emptyList(),
    supportingFiles = emptyList(),
    hasAbsoluteFrequencies = false,
    warnings = emptyList()
)
