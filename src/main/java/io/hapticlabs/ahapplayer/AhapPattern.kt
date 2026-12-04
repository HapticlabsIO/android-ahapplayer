package io.hapticlabs.ahapplayer

/**
 * What an .ahap file holds: one Core Haptics pattern, with times in seconds since its start.
 */
internal data class AhapPattern(
    val transients: List<TransientEvent>,
    val continuous: List<ContinuousEvent>,
    val audio: List<AudioEvent>,
    /** Dynamic parameters and parameter curves, which apply to all events of the pattern */
    val curves: List<ParameterCurve>,
    /**
     * The .ahap files that play along with this one, as Hapticlabs Studio lists them in the
     * description's `AHAP_FILES`: paths relative to this file's directory
     */
    val supportingFiles: List<String>,
    /**
     * Whether the sharpness of events stands for the frequency in hertz an iPhone plays it at, as
     * the description's `ABSOLUTE_FREQUENCIES=1` tells, rather than for where in the range of the
     * device's actuator it plays
     */
    val hasAbsoluteFrequencies: Boolean,
    /** What the file holds that doesn't play, for the log */
    val warnings: List<String>
)

/**
 * A `HapticTransient` event: a brief impulse.
 */
internal data class TransientEvent(
    val time: Double,
    /** From 0 to 1 */
    val intensity: Double,
    /** From 0 to 1 */
    val sharpness: Double
)

/**
 * A `HapticContinuous` event: a vibration shaped by an envelope.
 */
internal data class ContinuousEvent(
    val time: Double,
    /** In seconds */
    val duration: Double,
    /** From 0 to 1 */
    val intensity: Double,
    /** From 0 to 1 */
    val sharpness: Double,
    /** How long the envelope takes to rise, as an adjuster from 0 to 1, see [envelopeSeconds] */
    val attackTime: Double,
    /** How long an envelope that isn't sustained takes to fall, as an adjuster from 0 to 1 */
    val decayTime: Double,
    /** How long the envelope takes to fall once the event ended, as an adjuster from 0 to 1 */
    val releaseTime: Double,
    /** Whether the envelope holds until the event ends, rather than falling right after rising */
    val isSustained: Boolean
)

/**
 * An `AudioCustom` event: an audio file playing along.
 */
internal data class AudioEvent(
    val time: Double,
    /** The `EventWaveformPath` */
    val waveformPath: String,
    /** In seconds, after which the audio is cut off. Null to play all of it */
    val duration: Double?,
    /** From 0 to 1 */
    val volume: Double
)

/**
 * The parameters that change how all events of a pattern play, as dynamic parameters set them and
 * parameter curves ramp them.
 */
internal enum class ControlParameter(
    /** The `ParameterID` in .ahap files */
    val id: String,
    /** The value that leaves events as they are */
    val neutralValue: Double,
    val range: ClosedFloatingPointRange<Double>
) {
    /** Multiplies the intensity of haptic events */
    HAPTIC_INTENSITY("HapticIntensityControl", 1.0, 0.0..1.0),

    /** Adds to the sharpness of continuous events */
    HAPTIC_SHARPNESS("HapticSharpnessControl", 0.0, -1.0..1.0),

    /** Adds to the attack time of continuous events */
    HAPTIC_ATTACK_TIME("HapticAttackTimeControl", 0.0, -1.0..1.0),

    /** Adds to the decay time of continuous events */
    HAPTIC_DECAY_TIME("HapticDecayTimeControl", 0.0, -1.0..1.0),

    /** Adds to the release time of continuous events */
    HAPTIC_RELEASE_TIME("HapticReleaseTimeControl", 0.0, -1.0..1.0),

    /** Multiplies the volume of audio events */
    AUDIO_VOLUME("AudioVolumeControl", 1.0, 0.0..1.0)
}

/**
 * How a [ControlParameter] changes: it jumps to the first of [points] and then ramps linearly from
 * point to point, holding the last one. A dynamic parameter is a curve of one point.
 */
internal data class ParameterCurve(
    val parameter: ControlParameter,
    /** In order, with times in seconds since the start of the pattern. Not empty */
    val points: List<TimedValue>
)
