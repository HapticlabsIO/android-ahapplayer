package io.hapticlabs.ahapplayer.example

/**
 * An .ahap file the app plays.
 */
data class ExampleAhap(
    val name: String,
    /** Path in the assets */
    val path: String,
    val description: String,
)

/** The .ahap files in the app's assets */
val EXAMPLE_AHAPS = listOf(
    ExampleAhap(
        "Heartbeat",
        "heartbeat.ahap",
        "Transient events, which play as click, tick and low tick primitives.",
    ),
    ExampleAhap(
        "Envelopes",
        "envelopes.ahap",
        "Continuous events with attack, decay and release times, a sharpness curve and a dynamic intensity parameter.",
    ),
    ExampleAhap(
        "Audio events",
        "audio-events.ahap",
        "Three audio events at their own times and volumes, mixed into the playback.",
    ),
    ExampleAhap(
        "Studio export",
        "studio-export/track.ahap",
        "As Hapticlabs Studio exports a track: an .ahap file that plays along with a second one, and its audio.",
    ),
)
