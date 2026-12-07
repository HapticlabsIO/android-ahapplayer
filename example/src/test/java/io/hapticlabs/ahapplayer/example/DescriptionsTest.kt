package io.hapticlabs.ahapplayer.example

import io.hapticlabs.engine.FrequencyRange
import io.hapticlabs.engine.HapticMetadata
import io.hapticlabs.hapticlabsplayer.core.HapticCapabilities
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class DescriptionsTest {
    @Test
    fun describesHapticsWithoutMedia() {
        val metadata = HapticMetadata(emptyList(), 1800.milliseconds, referencesAudio = false, referencesVideo = false)

        assertEquals("Plays 1.8s · haptics only", describe(metadata))
    }

    @Test
    fun describesEachAudioFileOnce() {
        val metadata = HapticMetadata(
            listOf("chime.wav", "chime.wav", "voice.mp3"),
            2.5.seconds,
            referencesAudio = true,
            referencesVideo = false,
        )

        assertEquals("Plays 2.5s · audio of chime.wav and voice.mp3", describe(metadata))
    }

    @Test
    fun describesMediaThatCanNotBeRead() {
        val metadata = HapticMetadata(listOf("missing.wav"), Duration.INFINITE, referencesAudio = false, referencesVideo = false)

        assertEquals("Plays until aborted · no audio in missing.wav", describe(metadata))
    }

    @Test
    fun describesCapabilities() {
        assertEquals(
            "Haptic support level 2: on/off and amplitude control",
            describe(capabilities(hapticSupportLevel = 2, supportsOnOff = true, supportsAmplitudeControl = true)),
        )
        assertEquals("Haptic support level 0: no vibration", describe(capabilities(hapticSupportLevel = 0)))
    }

    @Test
    fun describesTheHapticsEngineOfTheOs() {
        assertEquals(
            "Haptic support level 4: on/off, amplitude control and the OS's haptics engine",
            describe(
                capabilities(
                    hapticSupportLevel = 4,
                    supportsOnOff = true,
                    supportsAmplitudeControl = true,
                    supportsVendorHaptics = true,
                )
            ),
        )
    }

    @Test
    fun describesTheFrequencyRangeTheDeviceTells() {
        assertEquals("Frequencies from 0 to 1 play at 50 Hz to 300 Hz", describe(FrequencyRange(49.6, 300.0)))
    }

    @Test
    fun describesTheDefaultFrequencyRange() {
        assertEquals(
            "Frequencies from 0 to 1 play at 80 Hz to 230 Hz, as the device doesn't tell its range",
            describe(FrequencyRange.DEFAULT),
        )
    }

    @Test
    fun formatsPlayOptions() {
        assertEquals("1.5 s", formatSeconds(1500))
        assertEquals("×0.25", formatScale(0.25))
        assertEquals("+0.25", formatOffset(0.25))
        assertEquals("-0.5", formatOffset(-0.5))
        assertEquals("0.0", formatOffset(0.0))
        assertEquals("75 %", formatPercentage(0.75))
    }

    private fun capabilities(
        hapticSupportLevel: Int,
        supportsOnOff: Boolean = false,
        supportsAmplitudeControl: Boolean = false,
        supportsVendorHaptics: Boolean = false,
    ) = HapticCapabilities(
        supportsOnOff = supportsOnOff,
        supportsAmplitudeControl = supportsAmplitudeControl,
        supportsAudioCoupled = false,
        supportsEnvelopeEffects = false,
        resonantFrequency = 0f,
        frequencyResponse = null,
        qFactor = 0f,
        envelopeEffectInfo = null,
        hapticSupportLevel = hapticSupportLevel,
        supportsVendorHaptics = supportsVendorHaptics,
    )
}
