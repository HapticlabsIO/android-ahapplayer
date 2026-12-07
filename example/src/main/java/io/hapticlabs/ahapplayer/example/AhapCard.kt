package io.hapticlabs.ahapplayer.example

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.hapticlabs.ahapplayer.AhapPlayer

/**
 * Shows [ahap] with its metadata, and plays it with [options], preloads and unloads it.
 *
 * @param log Logs what happened, such as when the playback started
 */
@Composable
fun AhapCard(ahap: ExampleAhap, options: PlayOptions, log: (String) -> Unit) {
    val ahapPlayer = AhapPlayer.getInstance(LocalContext.current)
    // Null while it's read
    var metadataDescription by remember { mutableStateOf<String?>(null) }
    // Null while not playing
    var abortPlayback by remember { mutableStateOf<(() -> Unit)?>(null) }
    val levelName = "level ${options.hapticSupportLevel ?: ahapPlayer.hapticsCapabilities.hapticSupportLevel}"

    LaunchedEffect(ahap.path) {
        ahapPlayer.getMetadata(ahap.path) { metadata ->
            metadataDescription = metadata?.let(::describe) ?: "Can't be read"
        }
    }

    fun play() {
        val playUptimeMillis = SystemClock.uptimeMillis()
        abortPlayback = ahapPlayer.play(
            path = ahap.path,
            hapticSupportLevel = options.hapticSupportLevel,
            seekMillis = options.seekMillis,
            amplitudeScale = options.amplitudeScale,
            frequencyOffset = options.frequencyOffset,
            durationScale = options.durationScale,
            accuratePulses = options.accuratePulses,
            audioVolume = options.audioVolume,
            // Once the audio is heard, which takes longer unless the .ahap file is preloaded
            startCallback = { log("${ahap.name} started after ${SystemClock.uptimeMillis() - playUptimeMillis} ms") },
        ) {
            // Completed or aborted
            abortPlayback = null
            log("${ahap.name} ended")
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ahap.name, style = MaterialTheme.typography.titleMedium)
            Text(ahap.description, style = MaterialTheme.typography.bodyMedium)
            Text(metadataDescription ?: "Reading its metadata…", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val abort = abortPlayback
                if (abort == null) {
                    Button(onClick = ::play) { Text("Play") }
                } else {
                    Button(onClick = abort) { Text("Abort") }
                }
                OutlinedButton(onClick = {
                    ahapPlayer.preload(ahap.path, options.hapticSupportLevel) {
                        log("${ahap.name} preloaded for $levelName")
                    }
                }) {
                    Text("Preload")
                }
                OutlinedButton(onClick = {
                    ahapPlayer.unload(ahap.path, options.hapticSupportLevel)
                    log("${ahap.name} unloaded for $levelName")
                }) {
                    Text("Unload")
                }
            }
        }
    }
}
