package io.hapticlabs.ahapplayer

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.hapticlabs.engine.HapticMetadata
import io.hapticlabs.engine.PlaybackStart
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration.Companion.seconds

/**
 * Plays the .ahap files of the example app, which are this test's assets, on a device: quietly,
 * with their audio muted and their haptics scaled down.
 */
@RunWith(AndroidJUnit4::class)
class AhapPlayerTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var player: AhapPlayer

    @Before
    fun setUp() {
        instrumentation.runOnMainSync { player = AhapPlayer.getInstance(instrumentation.targetContext) }
    }

    // What the players of the app share outlives each test
    @After
    fun tearDown() {
        instrumentation.runOnMainSync { player.unloadAll() }
    }

    private fun metadataOf(path: String): HapticMetadata? {
        val metadata = AtomicReference<HapticMetadata?>()
        val read = CountDownLatch(1)
        instrumentation.runOnMainSync {
            player.getMetadata(path) {
                metadata.set(it)
                read.countDown()
            }
        }
        assertTrue(read.await(20, TimeUnit.SECONDS))
        return metadata.get()
    }

    /** A playback, with latches for when it started and completed */
    private class Playback(val abort: () -> Unit, val started: CountDownLatch, val completed: CountDownLatch) {
        /** The `SystemClock.uptimeMillis()` at which it started and completed */
        val startUptime = AtomicLong()
        val completionUptime = AtomicLong()
    }

    private fun play(path: String, hapticSupportLevel: Int): Playback {
        val started = CountDownLatch(1)
        val completed = CountDownLatch(1)
        val playback = AtomicReference<Playback>()
        instrumentation.runOnMainSync {
            val abort = player.play(
                path,
                hapticSupportLevel,
                amplitudeScale = 0.2,
                audioVolume = 0.0,
                startCallback = { start: PlaybackStart ->
                    playback.get().startUptime.set(start.uptimeMillis)
                    started.countDown()
                }
            ) {
                playback.get().completionUptime.set(SystemClock.uptimeMillis())
                completed.countDown()
            }
            playback.set(Playback(abort, started, completed))
        }
        return playback.get()
    }

    @Test
    fun readsWhatAnAhapFilePlays() {
        val metadata = checkNotNull(metadataOf("heartbeat.ahap"))

        assertEquals(emptyList<String>(), metadata.mediaPaths)
        assertFalse(metadata.referencesAudio)
        // Until the pulse of its last transient, at 1.98 s, ends
        assertTrue("Duration ${metadata.duration}", metadata.duration in 1.98.seconds..2.seconds)
    }

    @Test
    fun readsTheAudioOfAudioEvents() {
        val metadata = checkNotNull(metadataOf("audio-events.ahap"))

        assertEquals(listOf("chime.wav", "chime.wav", "chime.wav"), metadata.mediaPaths)
        assertTrue(metadata.referencesAudio)
        // Until its last chime, from 1.2 s, is cut off after 0.15 s
        assertTrue("Duration ${metadata.duration}", metadata.duration in 1.34.seconds..1.36.seconds)
    }

    @Test
    fun readsAStudioExportWithTheFileItLists() {
        val metadata = checkNotNull(metadataOf("studio-export/track.ahap"))

        assertEquals(listOf("studio-export/chime.wav"), metadata.mediaPaths)
        // Until the swell of the file it lists ends
        assertTrue("Duration ${metadata.duration}", metadata.duration in 1.99.seconds..2.01.seconds)
    }

    @Test
    fun readsNothingOfFilesThatAreNoAhap() {
        assertNull(metadataOf("chime.wav"))
        assertNull(metadataOf("missing.ahap"))
    }

    @Test
    fun playsAudioEventsMixedUntilTheLastOneEndsOnEveryLevel() {
        for (hapticSupportLevel in 0..4) {
            val playback = play("audio-events.ahap", hapticSupportLevel)

            assertTrue("Level $hapticSupportLevel started", playback.started.await(30, TimeUnit.SECONDS))
            assertTrue("Level $hapticSupportLevel completed", playback.completed.await(30, TimeUnit.SECONDS))
            val playedMillis = playback.completionUptime.get() - playback.startUptime.get()
            // The mix lasts 1.35 s, longer than the haptics and than the first chime alone
            assertTrue("Level $hapticSupportLevel played $playedMillis ms", playedMillis in 1300..1700)
        }
    }

    @Test
    fun playsHapticsUntilAbortedOnTheLevelsThatRenderThem() {
        for (path in listOf("heartbeat.ahap", "envelopes.ahap", "studio-export/track.ahap")) {
            for (hapticSupportLevel in listOf(3, 4)) {
                val playback = play(path, hapticSupportLevel)

                assertTrue("$path started on level $hapticSupportLevel", playback.started.await(30, TimeUnit.SECONDS))
                // A file that fails to load plays nothing, and completes right away
                assertFalse("$path played on level $hapticSupportLevel", playback.completed.await(300, TimeUnit.MILLISECONDS))
                instrumentation.runOnMainSync { playback.abort() }
                assertTrue("$path aborted on level $hapticSupportLevel", playback.completed.await(5, TimeUnit.SECONDS))
            }
        }
    }

    @Test
    fun preloadsAnAhapFile() {
        val loaded = CountDownLatch(1)

        instrumentation.runOnMainSync { player.preload("envelopes.ahap", 3) { loaded.countDown() } }

        assertTrue(loaded.await(30, TimeUnit.SECONDS))
        val playback = play("envelopes.ahap", 3)
        assertTrue(playback.started.await(5, TimeUnit.SECONDS))
        instrumentation.runOnMainSync { playback.abort() }
        assertTrue(playback.completed.await(5, TimeUnit.SECONDS))
    }
}
