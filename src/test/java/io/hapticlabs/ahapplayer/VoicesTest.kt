package io.hapticlabs.ahapplayer

import io.hapticlabs.engine.FrequencyRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

private const val TOLERANCE = 1e-9

class VoicesTest {
    @Test
    fun envelopeTimesGrowFromNoneToASecond() {
        assertEquals(0.0, envelopeSeconds(0.0), TOLERANCE)
        assertEquals(1.0, envelopeSeconds(1.0), TOLERANCE)
        assertEquals(9.0 / 99, envelopeSeconds(0.5), TOLERANCE)
        // Clamped
        assertEquals(0.0, envelopeSeconds(-0.5), TOLERANCE)
        assertEquals(1.0, envelopeSeconds(1.5), TOLERANCE)
    }

    @Test
    fun sharpnessMapsToTheFrequencyRangeOfAnIPhone() {
        assertEquals(79.715719, hertzOfSharpness(0.0), 1e-6)
        assertEquals(229.8349883, hertzOfSharpness(1.0), 1e-6)
        assertEquals(hertzOfSharpness(0.0), hertzOfSharpness(-1.0), TOLERANCE)
        assertEquals(hertzOfSharpness(1.0), hertzOfSharpness(2.0), TOLERANCE)
    }

    @Test
    fun frequenciesExportedAsSharpnessMapBack() {
        for (frequencyHz in listOf(85.0, 100.0, 120.0, 150.0, 180.0, 225.0)) {
            assertEquals(frequencyHz, hertzOfSharpness(exportedSharpnessOf(frequencyHz)), 1e-6)
        }
    }

    @Test
    fun aSustainedEnvelopeHoldsUntilTheEventEnds() {
        assertEquals(
            listOf(TimedValue(0.0, 1.0), TimedValue(2.0, 1.0)),
            envelopeOf(duration = 2.0, attack = 0.0, decay = 0.0, release = 0.0, isSustained = true)
        )
        assertEquals(
            listOf(TimedValue(0.0, 0.0), TimedValue(0.5, 1.0), TimedValue(2.0, 1.0), TimedValue(2.25, 0.0)),
            // The decay only applies to envelopes that aren't sustained
            envelopeOf(duration = 2.0, attack = 0.5, decay = 0.7, release = 0.25, isSustained = true)
        )
    }

    @Test
    fun anEnvelopeFallsFromWhereItIsWhenTheEventEnds() {
        assertEquals(
            listOf(TimedValue(0.0, 0.0), TimedValue(0.25, 0.5), TimedValue(0.375, 0.0)),
            envelopeOf(duration = 0.25, attack = 0.5, decay = 0.0, release = 0.125, isSustained = true)
        )
        assertEquals(
            listOf(TimedValue(0.0, 1.0), TimedValue(0.5, 0.5), TimedValue(0.75, 0.0)),
            envelopeOf(duration = 0.5, attack = 0.0, decay = 1.0, release = 0.25, isSustained = false)
        )
    }

    @Test
    fun anEnvelopeThatIsNotSustainedFallsRightAfterRising() {
        assertEquals(
            listOf(TimedValue(0.0, 0.0), TimedValue(0.125, 1.0), TimedValue(0.5, 0.0)),
            envelopeOf(duration = 2.0, attack = 0.125, decay = 0.375, release = 0.25, isSustained = false)
        )
    }

    @Test
    fun aContinuousEventPlaysItsIntensityAndSharpness() {
        val voices = voicesOf(
            patternOf(continuous = listOf(continuousEvent(time = 1.0, duration = 2.0, intensity = 0.6))),
            FrequencyRange.DEFAULT
        )

        // Sharpness plays as the frequency it is
        assertEquals(listOf(Vibration(listOf(VoicePoint(1.0, 0.6, 0.5), VoicePoint(3.0, 0.6, 0.5)))), voices)
    }

    @Test
    fun curvesScaleTheIntensityAndOffsetTheSharpnessOfContinuousEvents() {
        val voices = voicesOf(
            patternOf(
                continuous = listOf(continuousEvent(time = 0.0, duration = 1.0, intensity = 0.8, sharpness = 0.0)),
                curves = listOf(
                    ParameterCurve(
                        ControlParameter.HAPTIC_INTENSITY,
                        listOf(TimedValue(0.0, 1.0), TimedValue(0.5, 0.5), TimedValue(1.0, 0.0))
                    ),
                    ParameterCurve(ControlParameter.HAPTIC_SHARPNESS, listOf(TimedValue(0.0, 0.0), TimedValue(1.0, 1.0)))
                )
            ),
            FrequencyRange.DEFAULT
        )

        assertVibration(
            listOf(
                VoicePoint(0.0, 0.8, 0.0),
                VoicePoint(0.5, 0.4, 0.5),
                VoicePoint(1.0, 0.0, 1.0)
            ),
            voices.single()
        )
    }

    @Test
    fun aCurveJumpingMakesTheVibrationJump() {
        val voices = voicesOf(
            patternOf(
                continuous = listOf(continuousEvent(time = 0.0, duration = 1.0, intensity = 0.8)),
                curves = listOf(
                    ParameterCurve(
                        ControlParameter.HAPTIC_INTENSITY,
                        listOf(TimedValue(0.0, 1.0), TimedValue(0.5, 1.0), TimedValue(0.5, 0.25), TimedValue(1.0, 0.25))
                    )
                )
            ),
            FrequencyRange.DEFAULT
        )

        val frequency = 0.5
        assertVibration(
            listOf(
                VoicePoint(0.0, 0.8, frequency),
                VoicePoint(0.5, 0.8, frequency),
                VoicePoint(0.5, 0.2, frequency),
                VoicePoint(1.0, 0.2, frequency)
            ),
            voices.single()
        )
    }

    @Test
    fun aDynamicParameterAppliesFromItsTimeOn() {
        val voices = voicesOf(
            patternOf(
                continuous = listOf(continuousEvent(time = 0.0, duration = 2.0, intensity = 1.0)),
                curves = listOf(ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(1.0, 0.5))))
            ),
            FrequencyRange.DEFAULT
        )

        val frequency = 0.5
        assertVibration(
            listOf(
                VoicePoint(0.0, 1.0, frequency),
                VoicePoint(1.0, 1.0, frequency),
                VoicePoint(1.0, 0.5, frequency),
                VoicePoint(2.0, 0.5, frequency)
            ),
            voices.single()
        )
    }

    @Test
    fun theEnvelopeShapesAContinuousEvent() {
        val voices = voicesOf(
            patternOf(
                continuous = listOf(
                    continuousEvent(time = 1.0, duration = 2.0, intensity = 0.5, attackTime = 1.0, releaseTime = 0.5)
                )
            ),
            FrequencyRange.DEFAULT
        )

        val frequency = 0.5
        assertVibration(
            listOf(
                VoicePoint(1.0, 0.0, frequency),
                VoicePoint(2.0, 0.5, frequency),
                VoicePoint(3.0, 0.5, frequency),
                VoicePoint(3.0 + 9.0 / 99, 0.0, frequency)
            ),
            voices.single()
        )
    }

    @Test
    fun theEnvelopeTimeControlsAddToTheTimesOfEvents() {
        val voices = voicesOf(
            patternOf(
                continuous = listOf(continuousEvent(time = 0.0, duration = 2.0, intensity = 1.0, attackTime = 0.25)),
                curves = listOf(
                    ParameterCurve(ControlParameter.HAPTIC_ATTACK_TIME, listOf(TimedValue(0.0, 0.25))),
                    // Set after the event ended, so it doesn't apply
                    ParameterCurve(ControlParameter.HAPTIC_RELEASE_TIME, listOf(TimedValue(2.5, 1.0)))
                )
            ),
            FrequencyRange.DEFAULT
        )

        val frequency = 0.5
        assertVibration(
            listOf(
                VoicePoint(0.0, 0.0, frequency),
                VoicePoint(9.0 / 99, 1.0, frequency),
                VoicePoint(2.0, 1.0, frequency)
            ),
            voices.single()
        )
    }

    @Test
    fun aVibrationFollowsTheProductOfAnEnvelopeAndACurveThatBothRamp() {
        val voices = voicesOf(
            patternOf(
                // Ends while its envelope still rises over a second
                continuous = listOf(continuousEvent(time = 0.0, duration = 0.02, intensity = 1.0, attackTime = 1.0)),
                curves = listOf(
                    ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(0.0, 1.0), TimedValue(0.02, 0.0)))
                )
            ),
            FrequencyRange.DEFAULT
        )

        val frequency = 0.5
        assertVibration(
            listOf(
                VoicePoint(0.0, 0.0, frequency),
                VoicePoint(0.005, 0.005 * 0.75, frequency),
                VoicePoint(0.01, 0.01 * 0.5, frequency),
                VoicePoint(0.015, 0.015 * 0.25, frequency),
                VoicePoint(0.02, 0.0, frequency)
            ),
            voices.single()
        )
    }

    @Test
    fun aTransientEventPlaysAPulseAroundItsTime() {
        val voices = voicesOf(
            patternOf(
                transients = listOf(TransientEvent(1.0, 0.8, 0.2), TransientEvent(0.0, 1.0, 0.5)),
                curves = listOf(
                    ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(0.5, 0.5))),
                    // Only applies to continuous events
                    ParameterCurve(ControlParameter.HAPTIC_SHARPNESS, listOf(TimedValue(0.0, 0.3)))
                )
            ),
            FrequencyRange.DEFAULT
        )

        assertEquals(
            listOf(
                Pulse(1.0 - pulseSeconds(0.2) / 2, 0.4, 0.2),
                // Starts with the pattern, as it can't start before
                Pulse(0.0, 1.0, 0.5)
            ),
            voices
        )
        // A period of the frequency the engine plays it at
        assertEquals(1 / 110.0, voices.first().end - voices.first().start, TOLERANCE)
    }

    @Test
    fun theSharpnessControlCanTakeTheFrequencyNoFurtherThanItsRange() {
        val voices = voicesOf(
            patternOf(
                continuous = listOf(continuousEvent(time = 0.0, duration = 1.0, intensity = 1.0, sharpness = 0.8)),
                curves = listOf(ParameterCurve(ControlParameter.HAPTIC_SHARPNESS, listOf(TimedValue(0.0, 0.5))))
            ),
            FrequencyRange.DEFAULT
        )

        assertVibration(listOf(VoicePoint(0.0, 1.0, 1.0), VoicePoint(1.0, 1.0, 1.0)), voices.single())
    }

    @Test
    fun absoluteFrequenciesPlayTheirHertzInTheRangeOfTheDevice() {
        val voices = voicesOf(
            patternOf(
                transients = listOf(TransientEvent(1.0, 1.0, exportedSharpnessOf(120.0))),
                continuous = listOf(
                    continuousEvent(time = 0.0, duration = 1.0, intensity = 1.0, sharpness = exportedSharpnessOf(150.0))
                ),
                curves = listOf(
                    // Offsets the sharpness, from which the frequency in hertz follows
                    ParameterCurve(
                        ControlParameter.HAPTIC_SHARPNESS,
                        listOf(TimedValue(0.5, 0.0), TimedValue(0.5, exportedSharpnessOf(225.0) - exportedSharpnessOf(150.0)))
                    )
                ),
                hasAbsoluteFrequencies = true
            ),
            FrequencyRange(100.0, 200.0)
        )

        assertVibration(
            listOf(
                VoicePoint(0.0, 1.0, 0.5),
                VoicePoint(0.5, 1.0, 0.5),
                // 225 Hz is beyond the range, so it plays at its highest frequency
                VoicePoint(0.5, 1.0, 1.0),
                VoicePoint(1.0, 1.0, 1.0)
            ),
            voices.filterIsInstance<Vibration>().single()
        )
        val pulse = voices.filterIsInstance<Pulse>().single()
        assertEquals(0.2, pulse.frequency, 1e-6)
        assertEquals(1.0 - pulseSeconds(pulse.frequency) / 2, pulse.start, TOLERANCE)
    }

    @Test
    fun silentEventsPlayNothing() {
        val voices = voicesOf(
            patternOf(
                transients = listOf(TransientEvent(0.0, 0.0, 0.5)),
                continuous = listOf(
                    continuousEvent(time = 0.0, duration = 1.0, intensity = 0.0),
                    continuousEvent(time = 0.0, duration = 0.0, intensity = 1.0),
                    // Rises and falls in no time
                    continuousEvent(time = 0.0, duration = 1.0, intensity = 1.0, isSustained = false)
                )
            ),
            FrequencyRange.DEFAULT
        )

        assertEquals(emptyList<Voice>(), voices)
    }

    @Test
    fun audioEventsPlayAtTheVolumeControlWhereTheyStart() {
        val volumes = audioVolumesOf(
            patternOf(
                audio = listOf(AudioEvent(0.0, "a.wav", null, 0.8), AudioEvent(2.0, "b.wav", null, 0.8)),
                curves = listOf(ParameterCurve(ControlParameter.AUDIO_VOLUME, listOf(TimedValue(1.0, 0.5))))
            )
        )

        assertEquals(listOf(0.8, 0.4), volumes)
    }

    @Test
    fun vibrationsShareALayerWhereTheyFollowEachOther() {
        val first = vibration(0.0, 1.0)
        val overlapping = vibration(0.5, 1.5)
        val following = vibration(1.0, 2.0)
        val later = vibration(1.5, 2.0)

        assertEquals(
            listOf(listOf(first, following), listOf(overlapping, later)),
            layered(listOf(following, later, first, overlapping))
        )
    }

    @Test
    fun aVibrationFollowsOneThatEndsWhereItStartsGiveOrTakeRounding() {
        val first = vibration(0.0, 0.1 + 0.2)
        val following = vibration(0.3, 1.0)
        assertTrue(first.end > following.start)

        assertEquals(listOf(listOf(first, following)), layered(listOf(first, following)))
    }

    private fun assertVibration(expected: List<VoicePoint>, voice: Voice) {
        val points = when (voice) {
            is Vibration -> voice.points
            is Pulse -> throw AssertionError("Not a vibration: $voice")
        }
        assertEquals("Points of $points", expected.size, points.size)
        for ((expectedPoint, point) in expected.zip(points)) {
            assertEquals("Time of $point", expectedPoint.time, point.time, TOLERANCE)
            assertEquals("Amplitude of $point", expectedPoint.amplitude, point.amplitude, TOLERANCE)
            assertEquals("Frequency of $point", expectedPoint.frequency, point.frequency, TOLERANCE)
        }
    }
}

private fun patternOf(
    transients: List<TransientEvent> = emptyList(),
    continuous: List<ContinuousEvent> = emptyList(),
    audio: List<AudioEvent> = emptyList(),
    curves: List<ParameterCurve> = emptyList(),
    hasAbsoluteFrequencies: Boolean = false
) = AhapPattern(transients, continuous, audio, curves, emptyList(), hasAbsoluteFrequencies, emptyList())

private fun continuousEvent(
    time: Double,
    duration: Double,
    intensity: Double,
    sharpness: Double = 0.5,
    attackTime: Double = 0.0,
    decayTime: Double = 0.0,
    releaseTime: Double = 0.0,
    isSustained: Boolean = true
) = ContinuousEvent(time, duration, intensity, sharpness, attackTime, decayTime, releaseTime, isSustained)

/** A vibration from [start] until [end], at full scale */
private fun vibration(start: Double, end: Double) =
    Vibration(listOf(VoicePoint(start, 1.0, 0.5), VoicePoint(end, 1.0, 0.5)))

/**
 * @return The sharpness Hapticlabs' AHAP exports and ios-habplayer play [frequencyHz] at, from
 * ios-habplayer's `sharpness(ofFrequency:)`
 */
private fun exportedSharpnessOf(frequencyHz: Double): Double {
    val (a, b, c) = if (frequencyHz < 135) Triple(54.7335566, 83.4831747, 79.715719) else Triple(95.2995371, 46.0791252, 88.456326)
    return (-b + sqrt(b * b - 4 * a * (c - frequencyHz))) / (2 * a)
}
