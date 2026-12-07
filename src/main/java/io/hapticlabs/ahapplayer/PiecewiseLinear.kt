package io.hapticlabs.ahapplayer

/**
 * A value at a time, in seconds.
 */
internal data class TimedValue(val time: Double, val value: Double)

/**
 * A value that changes linearly from point to point over time. Two points at the same time make a
 * jump. It holds [initialValue] before the first point, and the last point's value after it.
 *
 * @param points In order of their times
 */
internal class PiecewiseLinear(private val points: List<TimedValue>, private val initialValue: Double) {
    /** When the value may change slope or jump, in order */
    val times: List<Double> get() = points.map { it.time }

    /**
     * @return The value right before [time], which is the value before a jump there
     */
    fun valueBefore(time: Double): Double {
        val next = points.indexOfFirst { it.time >= time }
        return when (next) {
            -1 -> points.lastOrNull()?.value ?: initialValue
            0 -> initialValue
            else -> valueBetween(points[next - 1], points[next], time)
        }
    }

    /**
     * @return The value right after [time], which is the value after a jump there
     */
    fun valueAfter(time: Double): Double {
        val previous = points.indexOfLast { it.time <= time }
        return when (previous) {
            -1 -> initialValue
            points.lastIndex -> points[previous].value
            else -> valueBetween(points[previous], points[previous + 1], time)
        }
    }

    /**
     * @return Whether the value changes between [start] and [end], other than by jumping at them
     */
    fun changesWithin(start: Double, end: Double): Boolean =
        valueAfter(start) != valueBefore(end) || points.any { it.time > start && it.time < end }

    /**
     * @param start Before [end], at different times
     */
    private fun valueBetween(start: TimedValue, end: TimedValue, time: Double): Double =
        start.value + (end.value - start.value) * (time - start.time) / (end.time - start.time)
}

/**
 * @return How [parameter] changes over the pattern [curves] are of. A curve takes over from where
 * it starts: what earlier curves do later than that is dropped
 */
internal fun timelineOf(parameter: ControlParameter, curves: List<ParameterCurve>): PiecewiseLinear {
    val points = mutableListOf<TimedValue>()
    for (curve in curves.filter { it.parameter == parameter }.sortedBy { it.points.first().time }) {
        val start = curve.points.first().time
        val valueBeforeCurve = PiecewiseLinear(points.toList(), parameter.neutralValue).valueBefore(start)
        points.removeAll { it.time > start }
        // Until the curve starts, the parameter holds its value, or ramps as a curve that this one
        // cuts off would have
        if (points.isNotEmpty()) {
            points += TimedValue(start, valueBeforeCurve)
        }
        points += curve.points
    }
    return PiecewiseLinear(points, parameter.neutralValue)
}
