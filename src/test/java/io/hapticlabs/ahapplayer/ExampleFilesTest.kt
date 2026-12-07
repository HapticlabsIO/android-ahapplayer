package io.hapticlabs.ahapplayer

import io.hapticlabs.engine.FrequencyRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The .ahap files of the example app, which show what the library plays.
 */
class ExampleFilesTest {
    private val assets = File("example/src/main/assets")

    /**
     * @return What the file at [path] in the assets decodes to, with the files it plays along with
     */
    private fun decodedAsset(path: String): DecodedAhap {
        val file = File(assets, path)
        val pattern = parseAhap(file.readText())
        return decodedAhapOf(
            listOf(pattern) + pattern.supportingFiles.map { parseAhap(File(file.parentFile, it).readText()) },
            FrequencyRange.DEFAULT
        )
    }

    @Test
    fun everyExampleFilePlaysAllItHolds() {
        val paths = assets.walk().filter { it.extension == "ahap" }.map { it.relativeTo(assets).path }.toList()
        assertTrue("No example files in $assets", paths.isNotEmpty())

        for (path in paths) {
            val decoded = decodedAsset(path)
            assertEquals("Warnings of $path", emptyList<String>(), decoded.warnings)
            for (clip in decoded.content.media) {
                assertTrue("${clip.link} of $path", File(File(assets, path).parentFile, clip.link).isFile)
            }
        }
    }

    @Test
    fun aStudioExportPlaysWithTheFileItListsAndItsAudio() {
        val content = decodedAsset("studio-export/track.ahap").content

        // The steady vibration of the track's file and the swell of the file it lists, and the
        // track's two transients
        assertEquals(2, content.layers.size)
        assertEquals(2, content.pulses.size)
        assertEquals(listOf("chime.wav"), content.media.map { it.link })
        assertEquals(listOf<Long?>(600), content.media.map { it.durationMillis })
        // Its sharpness stands for absolute frequencies, as it tells
        val transientFrequency = FrequencyRange.DEFAULT.frequencyOf(hertzOfSharpness(0.7)).toFloat()
        assertEquals(listOf(transientFrequency, transientFrequency), content.pulses.map { it.frequency })
    }

    @Test
    fun transientsPlayAsPulses() {
        val content = decodedAsset("heartbeat.ahap").content

        assertEquals(6, content.pulses.size)
        assertEquals(0, content.layers.size)
    }
}
