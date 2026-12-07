package io.hapticlabs.ahapplayer.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.hapticlabs.ahapplayer.AhapPlayer
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** How many of the latest events the event log shows */
private const val SHOWN_EVENT_COUNT = 4

private val EVENT_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                ExampleScreen()
            }
        }
    }
}

@Composable
fun ExampleScreen() {
    val ahapPlayer = AhapPlayer.getInstance(LocalContext.current)
    var options by remember { mutableStateOf(PlayOptions()) }
    // The latest first
    val events = remember { mutableStateListOf<String>() }
    val log = remember {
        { event: String ->
            events.add(0, "${LocalTime.now().format(EVENT_TIME_FORMAT)}  $event")
            if (events.size > SHOWN_EVENT_COUNT) {
                events.removeAt(events.lastIndex)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = { EventLog(events) },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("AhapPlayer", style = MaterialTheme.typography.headlineMedium)
            Text(describe(ahapPlayer.hapticsCapabilities))
            Text(describe(ahapPlayer.frequencyRange))
            PlayOptionsCard(options, ahapPlayer.hapticsCapabilities.hapticSupportLevel) { options = it }
            Text("Play several .ahap files at once to mix their haptics.")
            for (ahap in EXAMPLE_AHAPS) {
                key(ahap.path) {
                    AhapCard(ahap, options, log)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    ahapPlayer.unloadAll()
                    log("Unloaded all")
                }) {
                    Text("Unload all")
                }
                OutlinedButton(onClick = {
                    ahapPlayer.clearCache()
                    log("Cleared the cache")
                }) {
                    Text("Clear cache")
                }
            }
        }
    }
}

/**
 * Shows the latest of [events], the latest first.
 */
@Composable
private fun EventLog(events: List<String>) {
    Surface(tonalElevation = 3.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text("Events", style = MaterialTheme.typography.labelLarge)
            // As many lines as it shows at most, so that it doesn't change in height
            repeat(SHOWN_EVENT_COUNT) { index ->
                Text(
                    events.getOrElse(index) { "" },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
