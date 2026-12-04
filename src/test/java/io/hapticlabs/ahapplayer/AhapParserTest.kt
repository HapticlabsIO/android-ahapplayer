package io.hapticlabs.ahapplayer

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AhapParserTest {
    @Test
    fun readsHapticEventsWithTheirParameters() {
        val pattern = parseAhap(
            """
            {"Version": 1.0, "Pattern": [
              {"Event": {"Time": 0.5, "EventType": "HapticTransient", "EventParameters": [
                {"ParameterID": "HapticIntensity", "ParameterValue": 0.8},
                {"ParameterID": "HapticSharpness", "ParameterValue": 0.2}]}},
              {"Event": {"Time": 1, "EventType": "HapticContinuous", "EventDuration": 2, "EventParameters": [
                {"ParameterID": "HapticIntensity", "ParameterValue": 0.6},
                {"ParameterID": "HapticSharpness", "ParameterValue": 0.7},
                {"ParameterID": "AttackTime", "ParameterValue": 0.1},
                {"ParameterID": "DecayTime", "ParameterValue": 0.2},
                {"ParameterID": "ReleaseTime", "ParameterValue": 0.3},
                {"ParameterID": "Sustained", "ParameterValue": 0}]}}
            ]}
            """
        )

        assertEquals(listOf(TransientEvent(0.5, 0.8, 0.2)), pattern.transients)
        assertEquals(listOf(ContinuousEvent(1.0, 2.0, 0.6, 0.7, 0.1, 0.2, 0.3, isSustained = false)), pattern.continuous)
        assertEquals(emptyList<String>(), pattern.warnings)
    }

    @Test
    fun eventsWithoutParametersPlayCoreHapticsDefaults() {
        val pattern = parseAhap(
            """
            {"Pattern": [
              {"Event": {"EventType": "HapticTransient"}},
              {"Event": {"EventType": "HapticContinuous", "EventDuration": 1}}
            ]}
            """
        )

        assertEquals(listOf(TransientEvent(0.0, 1.0, 0.5)), pattern.transients)
        assertEquals(listOf(ContinuousEvent(0.0, 1.0, 1.0, 0.5, 0.0, 0.0, 0.0, isSustained = true)), pattern.continuous)
    }

    @Test
    fun clampsValuesToTheirRanges() {
        val pattern = parseAhap(
            """
            {"Pattern": [
              {"Event": {"Time": -1, "EventType": "HapticContinuous", "EventDuration": 45, "EventParameters": [
                {"ParameterID": "HapticIntensity", "ParameterValue": 1.5},
                {"ParameterID": "HapticSharpness", "ParameterValue": -0.5}]}},
              {"Parameter": {"ParameterID": "HapticSharpnessControl", "Time": 0, "ParameterValue": -3}}
            ]}
            """
        )

        // Continuous events last 30 s at most
        assertEquals(listOf(ContinuousEvent(0.0, 30.0, 1.0, 0.0, 0.0, 0.0, 0.0, isSustained = true)), pattern.continuous)
        assertEquals(
            listOf(ParameterCurve(ControlParameter.HAPTIC_SHARPNESS, listOf(TimedValue(0.0, -1.0)))),
            pattern.curves
        )
    }

    @Test
    fun readsAudioEvents() {
        val pattern = parseAhap(
            """
            {"Pattern": [
              {"Event": {"Time": 0.25, "EventType": "AudioCustom", "EventWaveformPath": "clip.wav", "EventDuration": 1.5,
                "EventParameters": [{"ParameterID": "AudioVolume", "ParameterValue": 0.4}]}},
              {"Event": {"Time": 2, "EventType": "AudioCustom", "EventWaveformPath": "other.mp3"}}
            ]}
            """
        )

        assertEquals(
            listOf(AudioEvent(0.25, "clip.wav", 1.5, 0.4), AudioEvent(2.0, "other.mp3", null, 1.0)),
            pattern.audio
        )
    }

    @Test
    fun readsDynamicParametersAndCurvesAtTheirTimesInThePattern() {
        val pattern = parseAhap(
            """
            {"Pattern": [
              {"Parameter": {"ParameterID": "HapticIntensityControl", "Time": 1, "ParameterValue": 0.5}},
              {"ParameterCurve": {"ParameterID": "HapticSharpnessControl", "Time": 2, "ParameterCurveControlPoints": [
                {"Time": 0, "ParameterValue": 0.1}, {"Time": 0.5, "ParameterValue": 0.3}, {"Time": 0.5, "ParameterValue": -0.2}]}}
            ]}
            """
        )

        assertEquals(
            listOf(
                ParameterCurve(ControlParameter.HAPTIC_INTENSITY, listOf(TimedValue(1.0, 0.5))),
                ParameterCurve(
                    ControlParameter.HAPTIC_SHARPNESS,
                    listOf(TimedValue(2.0, 0.1), TimedValue(2.5, 0.3), TimedValue(2.5, -0.2))
                )
            ),
            pattern.curves
        )
    }

    @Test
    fun warnsAboutWhatDoesNotPlay() {
        val pattern = parseAhap(
            """
            {"Pattern": [
              {"Event": {"EventType": "AudioContinuous", "EventDuration": 1}},
              {"Event": {"EventType": "AudioCustom", "EventWaveformPath": "clip.wav", "EventWaveformLoopEnabled": true,
                "EventParameters": [{"ParameterID": "AudioPan", "ParameterValue": 1}]}},
              {"Event": {"EventType": "AudioCustom"}},
              {"Parameter": {"ParameterID": "AudioPitchControl", "Time": 0, "ParameterValue": 0.5}}
            ]}
            """
        )

        assertEquals(listOf(AudioEvent(0.0, "clip.wav", null, 1.0)), pattern.audio)
        assertEquals(emptyList<ParameterCurve>(), pattern.curves)
        assertEquals(
            listOf(
                "EventWaveformLoopEnabled doesn't apply: audio plays once, without an envelope",
                "The event parameter \"AudioPan\" doesn't play",
                "An audio event without an EventWaveformPath doesn't play",
                "The parameter \"AudioPitchControl\" doesn't apply",
                "Events of type \"AudioContinuous\" don't play"
            ),
            pattern.warnings
        )
    }

    @Test
    fun readsTheFilesAStudioExportPlaysAlong() {
        val pattern = parseAhap(
            """
            {"Version": 1, "Metadata": {"Project": "Demo", "Created": "03 December 2026",
              "Description": "A Hapticlabs Track converted to an AHAP file.\nPROJECT_NAME=Demo\nTRACK_NAME=Track\nTOTAL_DURATION=2\nAUDIO_FILES=[clip.wav]\nAHAP_FILES=[pattern_2_Track.ahap, pattern_3_Track.ahap]"},
              "Pattern": []}
            """
        )

        assertEquals(listOf("pattern_2_Track.ahap", "pattern_3_Track.ahap"), pattern.supportingFiles)
        assertFalse(pattern.hasAbsoluteFrequencies)
    }

    @Test
    fun aDescriptionTellsWhetherSharpnessStandsForAbsoluteFrequencies() {
        val hasAbsoluteFrequencies = { description: String ->
            parseAhap("""{"Metadata": {"Description": "$description"}, "Pattern": []}""").hasAbsoluteFrequencies
        }

        assertTrue(hasAbsoluteFrequencies("A Hapticlabs Track converted to an AHAP file.\\nAHAP_FILES=[]\\nABSOLUTE_FREQUENCIES=1"))
        assertFalse(hasAbsoluteFrequencies("ABSOLUTE_FREQUENCIES=0"))
        assertFalse(hasAbsoluteFrequencies("Not ABSOLUTE_FREQUENCIES=1"))
        assertFalse(hasAbsoluteFrequencies("AHAP_FILES=[]"))
        assertFalse(parseAhap("""{"Pattern": []}""").hasAbsoluteFrequencies)
    }

    @Test
    fun aDescriptionListsNoFilesUnlessItHasTheirLine() {
        assertEquals(emptyList<String>(), supportingFilesOf("AHAP_FILES=[]"))
        assertEquals(emptyList<String>(), supportingFilesOf("Plays along with AHAP_FILES=[a.ahap]"))
        assertEquals(emptyList<String>(), supportingFilesOf(""))
    }

    @Test
    fun failsForFilesThatAreNoPatterns() {
        assertThrows(JSONException::class.java) { parseAhap("not JSON") }
        assertThrows(JSONException::class.java) { parseAhap("""{"Version": 1}""") }
        assertTrue(parseAhap("""{"Pattern": []}""").transients.isEmpty())
    }
}
