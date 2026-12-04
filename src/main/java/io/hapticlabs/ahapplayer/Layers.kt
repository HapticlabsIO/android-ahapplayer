package io.hapticlabs.ahapplayer

import io.hapticlabs.engine.HapticPulse
import io.hapticlabs.engine.Layer
import io.hapticlabs.engine.Segment

/**
 * Builds the amplitude or frequency trajectory of a layer from holds, jumps and fades, one after
 * another.
 */
private class TrajectoryBuilder(private var value: Float) {
    private val segments = mutableListOf<Segment>()

    /** In milliseconds, like all times here */
    private var time = 0L

    /** How long the value has held since the last segment */
    private var heldDuration = 0L

    fun holdUntil(time: Long) {
        heldDuration += time - this.time
        this.time = time
    }

    fun jumpTo(value: Float) {
        if (value != this.value) {
            segments += Segment(heldDuration, this.value, value, fades = false)
            heldDuration = 0
            this.value = value
        }
    }

    fun fadeUntil(time: Long, value: Float) {
        when {
            value == this.value -> holdUntil(time)
            time == this.time -> jumpTo(value)
            else -> {
                endHold()
                segments += Segment(time - this.time, this.value, value, fades = true)
                this.time = time
                this.value = value
            }
        }
    }

    fun build(): List<Segment> {
        endHold()
        return segments.toList()
    }

    private fun endHold() {
        if (heldDuration > 0) {
            segments += Segment(heldDuration, value, value, fades = false)
            heldDuration = 0
        }
    }
}

/**
 * @param vibrations Those that play on the layer, in order and not overlapping
 * @return The layer that plays [vibrations], each as a sine following its points, silent between
 * them
 */
internal fun layerOf(vibrations: List<Vibration>): Layer {
    val amplitude = TrajectoryBuilder(0f)
    val frequency = TrajectoryBuilder(vibrations.firstOrNull()?.points?.first()?.frequency?.toFloat() ?: 0f)

    for (vibration in vibrations) {
        val start = millisecondsOf(vibration.start)
        amplitude.holdUntil(start)
        frequency.holdUntil(start)
        for (point in vibration.points) {
            // The first point jumps from the silence before, as do points at the same time
            amplitude.fadeUntil(millisecondsOf(point.time), point.amplitude.toFloat().coerceIn(0f, 1f))
            frequency.fadeUntil(millisecondsOf(point.time), point.frequency.toFloat())
        }
        amplitude.jumpTo(0f)
    }
    return Layer(amplitude.build(), frequency.build())
}

/**
 * @return The engine's pulse that plays [pulse]
 */
internal fun hapticPulseOf(pulse: Pulse): HapticPulse =
    HapticPulse(millisecondsOf(pulse.start), pulse.amplitude.toFloat(), pulse.frequency.toFloat())
