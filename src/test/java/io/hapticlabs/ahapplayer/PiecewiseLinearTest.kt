package io.hapticlabs.ahapplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOLERANCE = 1e-9

class PiecewiseLinearTest {
    private val ramp = PiecewiseLinear(listOf(TimedValue(1.0, 0.0), TimedValue(3.0, 1.0)), initialValue = 0.5)

    @Test
    fun holdsTheInitialValueBeforeItsPointsAndTheLastValueAfterThem() {
        assertEquals(0.5, ramp.valueAfter(0.0), TOLERANCE)
        assertEquals(0.5, ramp.valueBefore(1.0), TOLERANCE)
        assertEquals(1.0, ramp.valueAfter(3.0), TOLERANCE)
        assertEquals(1.0, ramp.valueBefore(10.0), TOLERANCE)
        assertEquals(0.5, PiecewiseLinear(emptyList(), 0.5).valueAfter(2.0), TOLERANCE)
    }

    @Test
    fun changesLinearlyBetweenPoints() {
        assertEquals(0.25, ramp.valueBefore(1.5), TOLERANCE)
        assertEquals(0.25, ramp.valueAfter(1.5), TOLERANCE)
        assertEquals(1.0, ramp.valueBefore(3.0), TOLERANCE)
    }

    @Test
    fun jumpsWhereTwoPointsAreAtTheSameTime() {
        val jump = PiecewiseLinear(listOf(TimedValue(0.0, 0.2), TimedValue(1.0, 0.4), TimedValue(1.0, 0.8)), 0.0)

        assertEquals(0.4, jump.valueBefore(1.0), TOLERANCE)
        assertEquals(0.8, jump.valueAfter(1.0), TOLERANCE)
        // The first point is a jump from the initial value
        assertEquals(0.0, jump.valueBefore(0.0), TOLERANCE)
        assertEquals(0.2, jump.valueAfter(0.0), TOLERANCE)
    }

    @Test
    fun tellsWhereItChanges() {
        assertTrue(ramp.changesWithin(1.0, 2.0))
        assertFalse(ramp.changesWithin(3.0, 5.0))
        // Jumping at the ends is no change in between
        assertFalse(ramp.changesWithin(0.0, 1.0))
        assertTrue(ramp.changesWithin(0.0, 1.5))
    }

    @Test
    fun aTimelineIsNeutralUntilACurveSetsItsParameter() {
        val timeline = timelineOf(
            ControlParameter.HAPTIC_INTENSITY,
            listOf(
                ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(1.0, 0.5))),
                ParameterCurve(ControlParameter.HAPTIC_SHARPNESS, listOf(TimedValue(0.0, 0.3)))
            )
        )

        assertEquals(1.0, timeline.valueBefore(1.0), TOLERANCE)
        assertEquals(0.5, timeline.valueAfter(1.0), TOLERANCE)
        assertEquals(0.5, timeline.valueAfter(9.0), TOLERANCE)
    }

    @Test
    fun aTimelineHoldsACurvesLastValueUntilTheNextCurveStarts() {
        val timeline = timelineOf(
            ControlParameter.HAPTIC_INTENSITY,
            listOf(
                // Out of order, as files may list them
                ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(4.0, 0.8), TimedValue(5.0, 0.0))),
                ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(0.0, 0.0), TimedValue(2.0, 0.4)))
            )
        )

        assertEquals(0.2, timeline.valueAfter(1.0), TOLERANCE)
        assertEquals(0.4, timeline.valueBefore(4.0), TOLERANCE)
        assertEquals(0.8, timeline.valueAfter(4.0), TOLERANCE)
        assertEquals(0.4, timeline.valueAfter(4.5), TOLERANCE)
    }

    @Test
    fun aCurveTakesOverFromOneItStartsDuring() {
        val timeline = timelineOf(
            ControlParameter.HAPTIC_INTENSITY,
            listOf(
                ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(0.0, 0.0), TimedValue(2.0, 1.0))),
                ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(1.0, 0.1)))
            )
        )

        // The first curve ramps as it would have until the second starts
        assertEquals(0.25, timeline.valueAfter(0.5), TOLERANCE)
        assertEquals(0.5, timeline.valueBefore(1.0), TOLERANCE)
        assertEquals(0.1, timeline.valueAfter(1.0), TOLERANCE)
        assertEquals(0.1, timeline.valueAfter(2.0), TOLERANCE)
    }
}
