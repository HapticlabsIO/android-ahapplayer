package io.hapticlabs.ahapplayer.example

import io.hapticlabs.engine.HapticMetadata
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
    fun formatsPlayOptions() {
        assertEquals("1.5 s", formatSeconds(1500))
        assertEquals("×0.25", formatScale(0.25))
        assertEquals("+0.25", formatOffset(0.25))
        assertEquals("-0.5", formatOffset(-0.5))
        assertEquals("0.0", formatOffset(0.0))
        assertEquals("75 %", formatPercentage(0.75))
    }
}
