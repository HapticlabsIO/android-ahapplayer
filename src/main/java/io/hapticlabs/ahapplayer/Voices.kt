package io.hapticlabs.ahapplayer

import io.hapticlabs.engine.FrequencyRange
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val MILLISECONDS_PER_SECOND = 1000

/**
 * @return [seconds] in whole milliseconds, the time unit of the engine
 */
internal fun millisecondsOf(seconds: Double): Long = (seconds * MILLISECONDS_PER_SECOND).roundToLong()

/**
 * A point of a vibration. Between points, amplitude and frequency change linearly, and two points
 * at the same time make a jump.
 */
internal data class VoicePoint(
    /** Seconds since the start of the pattern */
    val time: Double,
    /** From 0 to 1, where 1 is full scale */
    val amplitude: Double,
    /** From 0 to 1, the engine's: where in the range of the device's actuator it plays */
    val frequency: Double
)

/**
 * What a haptic event plays, on its own: Core Haptics mixes the events of a pattern.
 */
internal sealed interface Voice {
    /** Seconds since the start of the pattern */
    val start: Double

    /** Seconds since the start of the pattern */
    val end: Double
}

/**
 * The vibration of a continuous event, silent before its first point and after its last.
 */
internal data class Vibration(
    /** At least two, in order of their times */
    val points: List<VoicePoint>
) : Voice {
    override val start: Double get() = points.first().time
    override val end: Double get() = points.last().time
}

/**
 * The impulse of a transient event: one period of its frequency, which the engine plays as a pulse.
 */
internal data class Pulse(
    override val start: Double,
    /** From 0 to 1, where 1 is full scale */
    val amplitude: Double,
    /** From 0 to 1, like a [VoicePoint]'s */
    val frequency: Double
) : Voice {
    override val end: Double get() = start + pulseSeconds(frequency)
}

/**
 * @return How long the engine plays a pulse of [frequency], from 0 to 1, for: a period of it in
 * [FrequencyRange.DEFAULT], on every device
 */
internal fun pulseSeconds(frequency: Double): Double = 1 / FrequencyRange.DEFAULT.hertzOf(frequency)

// Core Haptics documents attack, decay and release times only as adjusters from 0, the shortest
// time, to 1, with higher values increasing the time exponentially. These map 0 to no time at all,
// so that events play as they are by default, and 1 to a second. Calibrate them against an iPhone
private const val LONGEST_ENVELOPE_SECONDS = 1.0
private const val ENVELOPE_TIME_GROWTH = 100.0

/**
 * Where an envelope and the intensity control both ramp, their product curves, so the vibration
 * gets points about this far apart, in seconds
 */
private const val CURVED_RAMP_POINT_SPACING = 0.005

/**
 * @param adjuster An attack, decay or release time as events have them, clamped to 0 to 1
 * @return The time in seconds
 */
internal fun envelopeSeconds(adjuster: Double): Double =
    LONGEST_ENVELOPE_SECONDS * (ENVELOPE_TIME_GROWTH.pow(adjuster.coerceIn(0.0, 1.0)) - 1) / (ENVELOPE_TIME_GROWTH - 1)

/**
 * @return The frequency in hertz an iPhone plays [sharpness] at, the inverse of how Hapticlabs' AHAP
 * exports and ios-habplayer find the sharpness of a frequency
 */
internal fun hertzOfSharpness(sharpness: Double): Double {
    // Measured on an iPhone 8:
    // Sharpness    0   0.1  0.2  0.3  0.4  0.5  0.6  0.7    0.8  0.9  1
    // Frequency    80  88   99   110  122  135  151  167.4  186  207  230
    //
    // Fitted with frequency = a * sharpness^2 + b * sharpness + c, separately below and above 0.5
    val clamped = sharpness.coerceIn(0.0, 1.0)
    val (a, b, c) = if (clamped < 0.5) Triple(54.7335566, 83.4831747, 79.715719) else Triple(95.2995371, 46.0791252, 88.456326)
    return a * clamped * clamped + b * clamped + c
}

/**
 * @param frequencyRange The frequencies the device's actuator plays
 * @return How the sharpness of [pattern]'s events plays as the engine's frequency, from 0 to 1. Both
 * stand for where in the range of the device's actuator a vibration plays, so sharpness plays as it
 * is, clamped. Unless the pattern has absolute frequencies: then it plays at the frequency in hertz
 * an iPhone plays it at, as far as [frequencyRange] reaches
 */
private fun frequencyOfSharpnessIn(pattern: AhapPattern, frequencyRange: FrequencyRange): (sharpness: Double) -> Double =
    if (pattern.hasAbsoluteFrequencies) {
        { frequencyRange.frequencyOf(hertzOfSharpness(it)) }
    } else {
        { it.coerceIn(0.0, 1.0) }
    }

/**
 * Turns the haptic events of a pattern into what each plays, as Core Haptics does:
 * - A continuous event plays its intensity, shaped by its envelope and multiplied with the
 *   intensity control, at its sharpness plus the sharpness control.
 * - A transient event plays its intensity, multiplied with the intensity control, at its own
 *   sharpness, as the sharpness control only applies to continuous events.
 *
 * @param frequencyRange The frequencies the device's actuator plays, which absolute frequencies
 * play within
 * @return The voices of the events that aren't silent, in no particular order
 */
internal fun voicesOf(pattern: AhapPattern, frequencyRange: FrequencyRange): List<Voice> {
    val controls = ControlParameter.entries.associateWith { timelineOf(it, pattern.curves) }::getValue
    val frequencyOf = frequencyOfSharpnessIn(pattern, frequencyRange)
    return pattern.continuous.mapNotNull { vibrationOf(it, controls, frequencyOf) } +
            pattern.transients.mapNotNull { pulseOf(it, controls(ControlParameter.HAPTIC_INTENSITY), frequencyOf) }
}

/**
 * @return The volume each audio event of [pattern] plays at: its own, multiplied with the volume
 * control where it starts
 */
internal fun audioVolumesOf(pattern: AhapPattern): List<Double> {
    val volumeControl = timelineOf(ControlParameter.AUDIO_VOLUME, pattern.curves)
    return pattern.audio.map { it.volume * volumeControl.valueAfter(it.time) }
}

/**
 * The envelope Core Haptics shapes a continuous event's intensity with: it rises to 1 over the
 * attack time. A sustained envelope then holds until the event ends, others fall to 0 over the
 * decay time. Where the event ends before that, the envelope falls to 0 from where it is, over the
 * release time.
 *
 * @param duration How long the event lasts, in seconds
 * @param attack In seconds, like [decay] and [release]
 * @return The points of the envelope, with times since the start of the event. After the last
 * point it's 0
 */
internal fun envelopeOf(
    duration: Double,
    attack: Double,
    decay: Double,
    release: Double,
    isSustained: Boolean
): List<TimedValue> {
    val rise = listOfNotNull(TimedValue(0.0, 0.0).takeIf { attack > 0 }, TimedValue(attack, 1.0))
    val heldEnvelope = if (isSustained) rise else rise + TimedValue(attack + decay, 0.0)
    if (!isSustained && duration >= attack + decay) {
        return heldEnvelope
    }
    val levelAtEnd = PiecewiseLinear(heldEnvelope, 0.0).valueBefore(duration)
    return heldEnvelope.filter { it.time < duration } +
            TimedValue(duration, levelAtEnd) +
            listOfNotNull(TimedValue(duration + release, 0.0).takeIf { release > 0 })
}

/**
 * @param controls How each control parameter changes over the pattern
 * @param frequencyOf The frequency each sharpness plays at
 * @return What [event] plays, or null if it's silent
 */
private fun vibrationOf(
    event: ContinuousEvent,
    controls: (ControlParameter) -> PiecewiseLinear,
    frequencyOf: (sharpness: Double) -> Double
): Vibration? {
    if (event.duration <= 0) {
        return null
    }
    val end = event.time + event.duration
    val envelopeTime = { adjuster: Double, control: ControlParameter, time: Double ->
        envelopeSeconds(adjuster + controls(control).valueAfter(time))
    }
    val envelope = PiecewiseLinear(
        envelopeOf(
            event.duration,
            envelopeTime(event.attackTime, ControlParameter.HAPTIC_ATTACK_TIME, event.time),
            envelopeTime(event.decayTime, ControlParameter.HAPTIC_DECAY_TIME, event.time),
            envelopeTime(event.releaseTime, ControlParameter.HAPTIC_RELEASE_TIME, end),
            event.isSustained
        ).map { it.copy(time = event.time + it.time) },
        0.0
    )
    val intensityControl = controls(ControlParameter.HAPTIC_INTENSITY)
    val sharpnessControl = controls(ControlParameter.HAPTIC_SHARPNESS)
    val pointAt = { time: Double, valueAt: PiecewiseLinear.(Double) -> Double ->
        VoicePoint(
            time,
            event.intensity * envelope.valueAt(time) * intensityControl.valueAt(time),
            frequencyOf(event.sharpness + sharpnessControl.valueAt(time))
        )
    }

    val start = envelope.times.first()
    val voiceEnd = envelope.times.last()
    val times = withCurvedRampTimes(
        (envelope.times + intensityControl.times + sharpnessControl.times).filter { it in start..voiceEnd }.toSortedSet(),
        envelope,
        intensityControl
    )
    val points = times.flatMap { time ->
        // Different points before and after a time make the jump there
        listOfNotNull(
            pointAt(time, PiecewiseLinear::valueBefore).takeIf { time > start },
            pointAt(time, PiecewiseLinear::valueAfter).takeIf { time < voiceEnd }
        ).distinct()
    }
    return if (points.size < 2 || points.none { it.amplitude > 0 }) null else Vibration(points)
}

/**
 * @param times When the product of [first] and [second] may change slope or jump, in order
 * @return [times], with times about [CURVED_RAMP_POINT_SPACING] apart in between where both
 * change, so that lines from time to time follow their product
 */
private fun withCurvedRampTimes(times: Set<Double>, first: PiecewiseLinear, second: PiecewiseLinear): List<Double> =
    times.zipWithNext().flatMap { (start, end) ->
        val isCurved = first.changesWithin(start, end) && second.changesWithin(start, end)
        val pieceCount = if (isCurved) ((end - start) / CURVED_RAMP_POINT_SPACING).roundToInt().coerceAtLeast(1) else 1
        List(pieceCount) { start + (end - start) * it / pieceCount }
    } + listOfNotNull(times.lastOrNull())

/**
 * @param intensityControl How the intensity control changes over the pattern
 * @param frequencyOf The frequency each sharpness plays at
 * @return What [event] plays, or null if it's silent: a pulse around its time, as ios-habplayer
 * plays pulses as transients in their middle. A pulse that would start before the pattern starts
 * with it instead
 */
private fun pulseOf(event: TransientEvent, intensityControl: PiecewiseLinear, frequencyOf: (sharpness: Double) -> Double): Pulse? {
    val amplitude = event.intensity * intensityControl.valueAfter(event.time)
    val frequency = frequencyOf(event.sharpness)
    return if (amplitude > 0) Pulse(max(0.0, event.time - pulseSeconds(frequency) / 2), amplitude, frequency) else null
}

/**
 * Puts [vibrations] on as few layers as play them, each on the lowest layer that is free when it
 * starts, earlier vibrations first.
 *
 * @return For each layer, its vibrations in order and not overlapping
 */
internal fun layered(vibrations: List<Vibration>): List<List<Vibration>> {
    val layers = mutableListOf<MutableList<Vibration>>()
    // Stable, so that vibrations starting together keep their order
    for (vibration in vibrations.sortedBy { it.start }) {
        // In milliseconds, as layers hold them, so that a vibration starting where another ends, give or take rounding, follows it
        val freeLayer = layers.find { millisecondsOf(it.last().end) <= millisecondsOf(vibration.start) }
        if (freeLayer != null) freeLayer += vibration else layers += mutableListOf(vibration)
    }
    return layers
}
