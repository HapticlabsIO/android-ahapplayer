# AhapPlayer

`ahapplayer` plays [.ahap](https://developer.apple.com/documentation/corehaptics/representing-haptic-patterns-in-ahap-files) files, Apple's format of Core Haptics patterns, on Android: haptics, together with the audio files they name. It builds on [`haptics-engine`](https://github.com/HapticlabsIO/android-haptics-engine), which plays, mixes, renders and caches what the files decode to.

## Library installation

Add it to your app level `build.gradle.kts`' `dependencies`:

```kotlin
dependencies {
  implementation("io.hapticlabs:ahapplayer:0.1.0")
}
```

Your app needs to compile against API level 36 or later, with a `compileSdk` of 36 or more. Through `haptics-engine`, `ahapplayer` adds the `INTERNET` and `VIBRATE` permissions to your app, to stream audio and to vibrate.

## What `ahapplayer` plays

- **Haptic events:** `HapticTransient` and `HapticContinuous` events, with these parameters. Like Core Haptics, it clamps values to their ranges and plays the default where an event has none.

  | Parameter | Range | Default | Plays as |
  |---|---|---|---|
  | `HapticIntensity` | 0 to 1 | 1 | The amplitude |
  | `HapticSharpness` | 0 to 1 | 0.5 | The frequency, see [below](#how-core-haptics-values-play-on-android) |
  | `AttackTime` | 0 to 1 | 0 | How long a continuous event takes to rise to its intensity |
  | `DecayTime` | 0 to 1 | 0 | How long a continuous event that isn't sustained takes to fall silent after rising |
  | `ReleaseTime` | 0 to 1 | 0 | How long a continuous event takes to fall silent once its `EventDuration` is over |
  | `Sustained` | 0 or 1 | 1 | 1 holds the intensity until the event ends, 0 lets it decay right after the attack |

- **Dynamic parameters and parameter curves:** `Parameter` entries set a parameter from their time on, and `ParameterCurve` entries ramp it linearly from control point to control point, jumping where two points are at the same time. They apply to all events of their file. `HapticIntensityControl` multiplies intensities, `HapticSharpnessControl` adds to the sharpness of continuous events, and `HapticAttackTimeControl`, `HapticDecayTimeControl` and `HapticReleaseTimeControl` add to the envelope times of events that start, or for the release end, after them. `AudioVolumeControl` multiplies the volume of audio events that start after it.
- **Audio:** `AudioCustom` events, each playing the audio file at its `EventWaveformPath` from its `Time`, at its `AudioVolume`, cut off after its `EventDuration` if it has one. All of them are mixed into the playback. The path is one of:
  - a path relative to the .ahap file's directory, such as `chime.wav` or `../sounds/chime.wav`. For an .ahap file in the assets, it's a path in the assets, otherwise in the filesystem
  - an absolute path in the filesystem, a file URI or an http(s) URL

  Audio in the assets is read in place. That works for assets stored uncompressed, which audio formats such as wav, mp3 and ogg are by default.

  The audio files have to be in a format Android decodes, which .caf isn't. If one of them can't be read, levels 1, 2 and 4 play the haptics alone, and level 3 plays nothing, as its OGG can't be rendered.
- **Further .ahap files:** A file plays along with the .ahap files its `Metadata`'s `Description` lists in a line such as `AHAP_FILES=[pattern_2.ahap,pattern_3.ahap]`, relative to its directory. This is how Hapticlabs Studio exports haptics that take several Core Haptics patterns. Each file has its own parameters and curves.

What doesn't play is logged as a warning: `AudioContinuous` events, the `AudioPitch`, `AudioPan` and `AudioBrightness` parameters, the audio controls other than `AudioVolumeControl`, `EventWaveformLoopEnabled` and `EventWaveformUseVolumeEnvelope`.

### How Core Haptics values play on Android

- **Sharpness** plays as the engine's frequency, as both stand for where in the range of the device's actuator a vibration plays: 0 at the lowest frequency it plays, 1 at the highest.
- **Absolute frequencies:** In a file whose `Metadata`'s `Description` has the line `ABSOLUTE_FREQUENCIES=1`, sharpness stands for the frequency an iPhone plays it at, from 80 Hz for 0 through 135 Hz for 0.5 to 230 Hz for 1, and plays at that frequency on the device's actuator, as far as its [`frequencyRange`](#val-frequencyrange-frequencyrange) reaches. That's the inverse of how Hapticlabs Studio's AHAP exports turn frequencies into sharpness, so an exported .ahap file with that line plays the frequencies of its track. The line applies to the file it's in, not to the files its `AHAP_FILES` lists.
- **Transient events** play as a pulse around their time: one period of their frequency, as [the engine](https://github.com/HapticlabsIO/android-haptics-engine#how-haptics-play) plays pulses. On haptic support levels 1, 2 and 4 that's a short burst among the vibration, or with `play`'s `accuratePulses` one of Android's short primitives: a low tick for a frequency up to 0.22, a click up to 0.78, and a tick above, with the event's intensity as its scale.
- **Envelope times** are adjusters in Core Haptics, which doesn't document how long they last. Here, 0 is no time at all and 1 is a second, growing exponentially in between: 0.5 is 0.09 s, and 0.75 is 0.31 s.
- **Continuous events** play for 30 s at most, like in Core Haptics.

How the haptics then play depends on the haptic support level: the device's `hapticsCapabilities.hapticSupportLevel`, unless you pass another one to `preload` and `play`, as [the engine](https://github.com/HapticlabsIO/android-haptics-engine#how-haptics-play) plays them:

| Level | Haptics | Audio |
|---|---|---|
| 0 | None, as there is no vibrator | Played alone |
| 1 | Turned on while the mixed amplitude isn't 0 | Played alongside |
| 2 | Amplitude steps following the mixed amplitude | Played alongside |
| 3 | An OGG with the haptics and the audio | In the OGG |
| 4 | Envelope effects following the mixed amplitude and frequency, or the haptics engine of the OS on the devices that have one | Played alongside |

## Public Member Functions

Get the `AhapPlayer` with `AhapPlayer.getInstance(context)` and call all functions from the main thread. It is a `HapticPlayer` of `haptics-engine`, so its functions behave as [the engine's README](https://github.com/HapticlabsIO/android-haptics-engine#hapticplayer) describes them, including caching and how playbacks mix. The haptics of .ahap files mix with those of the app's other players.

```kotlin
val ahapPlayer = AhapPlayer.getInstance(context)
ahapPlayer.preload("haptics/heartbeat.ahap")
val abort = ahapPlayer.play("haptics/heartbeat.ahap", amplitudeScale = 0.5) { /* completed or aborted */ }
```

### `fun play`

```kotlin
fun play(
    path: String,
    hapticSupportLevel: Int? = null,
    seekMillis: Long = 0,
    amplitudeScale: Double = 1.0,
    frequencyOffset: Double = 0.0,
    durationScale: Double = 1.0,
    accuratePulses: Boolean = false,
    audioVolume: Double = 1.0,
    startCallback: (PlaybackStart) -> Unit = {},
    completionCallback: () -> Unit
): () -> Unit
```

Plays an .ahap file, and returns a callback that aborts the playback.

- `path`: The path to the .ahap file. Can be an absolute filesystem path or an asset path.
- `hapticSupportLevel`: The level from 0 to 4 to play with, or `null` for the device's.
- `seekMillis`: Where to start playing, in milliseconds after the start of the playback.
- `amplitudeScale`, `durationScale`: What to multiply the amplitudes and durations of the haptics with. `durationScale` stretches the audio too, by 0.5 to 2, keeping its pitch.
- `frequencyOffset`: What to add to the frequencies of the haptics, from -1 to 1. They stay from 0 to 1.
- `accuratePulses`: Whether transient events play as primitives on levels 1, 2 and 4, with the vibration silent around each for about a tenth of a second, rather than as short bursts among it.
- `audioVolume`: The volume of the audio, from 0 for silence to 1 for the volumes the file sets.
- `startCallback`: Called when the playback starts, once its audio is heard, with the `PlaybackStart` that what plays along can follow, such as the [video views](https://github.com/HapticlabsIO/android-haptics-engine#video-views) of `io.hapticlabs:haptics-engine-video`.
- `completionCallback`: Called when the playback is complete or aborted.

### `fun getMetadata(path: String, metadataCallback: (HapticMetadata?) -> Unit)`

Gets what an .ahap file plays, or `null` if it can't be read: the `mediaPaths` of its audio events, its `duration` until both its haptics and its audio end, and whether its audio files have audio (`referencesAudio`) and video (`referencesVideo`).

### `fun preload(path: String, hapticSupportLevel: Int? = null, loadedCallback: () -> Unit = {})`

Preloads an .ahap file for low-latency playback, and keeps it in memory until `unload` or `unloadAll`.

### `fun unload(path: String, hapticSupportLevel: Int? = null)` and `fun unloadAll()`

Unload one or all preloaded .ahap files. Their cached files stay on disk.

### `fun clearCache()`

Deletes the rendered OGGs and audio from disk, those of all the app's players.

### `val hapticsCapabilities: HapticCapabilities`

The haptic capabilities of the current device, including its `hapticSupportLevel`.

### `val frequencyRange: FrequencyRange`

The frequencies in hertz, from `minHz` to `maxHz`, that the device's actuator plays frequencies of 0 and 1 at, as far as it tells: otherwise 80 Hz to 230 Hz. Absolute frequencies play within it.

## Example app

[`example/`](example) is an app that plays the .ahap files in its assets with every option of `play`, preloads and unloads them, and shows their metadata. Build it with `./gradlew :example:assembleDebug`.

## Development

- To build against a local `haptics-engine` instead of the published one, for changes not released yet, pass the path of an [android-haptics-engine](https://github.com/HapticlabsIO/android-haptics-engine) checkout, as in `./gradlew -PhapticsEngineDir=../android-haptics-engine testDebugUnitTest`, or set the property in `~/.gradle/gradle.properties`. Gradle doesn't allow different plugin versions in one build, so the Android Gradle plugin and Kotlin versions in [gradle/libs.versions.toml](gradle/libs.versions.toml) have to be the engine's. While that checkout pins a `hapticlabsplayer-core` version that isn't released yet, also pass `-PhapticlabsAndroidPackageDir=` with a checkout of [HapticlabsAndroidPackage](https://github.com/HapticlabsIO/android-example) and its submodules.
- `./gradlew testDebugUnitTest` runs the unit tests. They cover reading .ahap files, parameter curves, envelopes, turning events into layers, pulses and media, and the example app's descriptions.
- `./gradlew :connectedDebugAndroidTest` runs the instrumentation tests on a device or emulator. They read the metadata of the example app's .ahap files and play them on every haptic support level, muted and with their haptics scaled down.
- [The CI workflow](.github/workflows/ci.yml) builds, lints, runs the unit tests and stages the publication for each pull request to `main`. It doesn't run the instrumentation tests, which need a device.

## Releasing

A new `version` in [gradle.properties](gradle.properties) on `main` gets released by [the release workflow](.github/workflows/release.yml): it deploys the library to Maven Central with JReleaser, then tags the commit and creates a GitHub release. A deploy that fails leaves no tag, so running the workflow manually on `main` retries it. That's also how to release a version that is already in `gradle.properties`. The deploy needs these secrets, the same as `haptics-engine`'s:

| Secret | Content |
|---|---|
| `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD` | Maven Central Portal user token for the `io.hapticlabs` namespace |
| `GPG_PUBLIC_KEY`, `GPG_SECRET_KEY`, `GPG_PASSPHRASE` | Armored key pair and passphrase to sign the artifacts with |

## About Hapticlabs

This library is made by [Hapticlabs](https://hapticlabs.io). Hapticlabs Studio exports haptics as .ahap files that this library plays.
