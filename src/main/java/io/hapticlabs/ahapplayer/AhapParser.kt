package io.hapticlabs.ahapplayer

import org.json.JSONArray
import org.json.JSONObject

// The keys and values of the AHAP format, see
// https://developer.apple.com/documentation/corehaptics/representing-haptic-patterns-in-ahap-files
private const val PATTERN = "Pattern"
private const val METADATA = "Metadata"
private const val DESCRIPTION = "Description"
private const val EVENT = "Event"
private const val PARAMETER = "Parameter"
private const val PARAMETER_CURVE = "ParameterCurve"
private const val TIME = "Time"
private const val EVENT_TYPE = "EventType"
private const val EVENT_DURATION = "EventDuration"
private const val EVENT_PARAMETERS = "EventParameters"
private const val EVENT_WAVEFORM_PATH = "EventWaveformPath"
private const val EVENT_WAVEFORM_LOOP_ENABLED = "EventWaveformLoopEnabled"
private const val EVENT_WAVEFORM_USE_VOLUME_ENVELOPE = "EventWaveformUseVolumeEnvelope"
private const val PARAMETER_ID = "ParameterID"
private const val PARAMETER_VALUE = "ParameterValue"
private const val CONTROL_POINTS = "ParameterCurveControlPoints"

private const val HAPTIC_TRANSIENT = "HapticTransient"
private const val HAPTIC_CONTINUOUS = "HapticContinuous"
private const val AUDIO_CUSTOM = "AudioCustom"

// The keys of the lines of a description, such as `AHAP_FILES=[a.ahap]`, as Hapticlabs Studio
// writes them: the .ahap files to play along, and whether sharpness stands for absolute frequencies
private const val SUPPORTING_FILES_KEY = "AHAP_FILES"
private const val ABSOLUTE_FREQUENCIES_KEY = "ABSOLUTE_FREQUENCIES"

/** The value of `AHAP_FILES`: paths in brackets, separated by commas */
private val SUPPORTING_FILES_LIST = Regex("""^\[(.*)]$""")

/** Core Haptics plays continuous events for 30 s at most */
private const val MAX_CONTINUOUS_EVENT_SECONDS = 30.0

/**
 * The parameters of events that play. Core Haptics clamps values to their range, and plays the
 * default for parameters an event doesn't have.
 */
private enum class EventParameter(
    /** The `ParameterID` in .ahap files */
    val id: String,
    val defaultValue: Double,
    val range: ClosedFloatingPointRange<Double> = 0.0..1.0
) {
    HAPTIC_INTENSITY("HapticIntensity", 1.0),
    HAPTIC_SHARPNESS("HapticSharpness", 0.5),
    ATTACK_TIME("AttackTime", 0.0),
    DECAY_TIME("DecayTime", 0.0),
    RELEASE_TIME("ReleaseTime", 0.0),

    /** 1 for an envelope that holds until the event ends, 0 for one that falls right after rising */
    SUSTAINED("Sustained", 1.0),
    AUDIO_VOLUME("AudioVolume", 1.0)
}

/**
 * Reads an .ahap file. Like Core Haptics, it clamps values to their ranges and ignores what it
 * doesn't know. What it knows but doesn't play, such as synthesized audio, is listed in the
 * pattern's warnings.
 *
 * @param json The content of the .ahap file
 * @throws org.json.JSONException if [json] isn't a JSON object with a `Pattern`
 */
internal fun parseAhap(json: String): AhapPattern {
    val root = JSONObject(json)
    val entries = root.getJSONArray(PATTERN).objects()
    val warnings = LinkedHashSet<String>()
    val events = entries.mapNotNull { it.optJSONObject(EVENT) }
    val eventsOfType = events.groupBy { it.optString(EVENT_TYPE) }

    val transients = eventsOfType[HAPTIC_TRANSIENT].orEmpty().map { event ->
        val parameters = eventParametersOf(event, warnings)
        TransientEvent(
            timeOf(event),
            parameters.valueOf(EventParameter.HAPTIC_INTENSITY),
            parameters.valueOf(EventParameter.HAPTIC_SHARPNESS)
        )
    }
    val continuous = eventsOfType[HAPTIC_CONTINUOUS].orEmpty().map { event ->
        val parameters = eventParametersOf(event, warnings)
        ContinuousEvent(
            timeOf(event),
            (durationOf(event) ?: 0.0).coerceAtMost(MAX_CONTINUOUS_EVENT_SECONDS),
            parameters.valueOf(EventParameter.HAPTIC_INTENSITY),
            parameters.valueOf(EventParameter.HAPTIC_SHARPNESS),
            parameters.valueOf(EventParameter.ATTACK_TIME),
            parameters.valueOf(EventParameter.DECAY_TIME),
            parameters.valueOf(EventParameter.RELEASE_TIME),
            isSustained = parameters.valueOf(EventParameter.SUSTAINED) != 0.0
        )
    }
    val audio = eventsOfType[AUDIO_CUSTOM].orEmpty().mapNotNull { audioEventOf(it, warnings) }
    val curves = entries.mapNotNull { entry ->
        entry.optJSONObject(PARAMETER)?.let { dynamicParameterOf(it, warnings) }
            ?: entry.optJSONObject(PARAMETER_CURVE)?.let { parameterCurveOf(it, warnings) }
    }
    for (eventType in eventsOfType.keys - setOf(HAPTIC_TRANSIENT, HAPTIC_CONTINUOUS, AUDIO_CUSTOM)) {
        warnings += "Events of type \"$eventType\" don't play"
    }
    val description = root.optJSONObject(METADATA)?.optString(DESCRIPTION).orEmpty()
    return AhapPattern(
        transients,
        continuous,
        audio,
        curves,
        supportingFilesOf(description),
        hasAbsoluteFrequencies = descriptionValueOf(description, ABSOLUTE_FREQUENCIES_KEY) == "1",
        warnings.toList()
    )
}

/**
 * @return The value of the first line of [description] that sets [key], such as `KEY=value`, or
 * null if no line does
 */
private fun descriptionValueOf(description: String, key: String): String? =
    description.lines().map { it.trim() }.find { it.startsWith("$key=") }?.substring(key.length + 1)

/**
 * @return The paths [description] lists in a line such as `AHAP_FILES=[a.ahap,b.ahap]`
 */
internal fun supportingFilesOf(description: String): List<String> =
    descriptionValueOf(description, SUPPORTING_FILES_KEY)
        ?.let { SUPPORTING_FILES_LIST.matchEntire(it) }
        ?.groupValues?.get(1)
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        .orEmpty()

/**
 * @param warnings Gets a warning for each parameter that doesn't play
 * @return The values of the parameters of [event] that play, clamped to their ranges
 */
private fun eventParametersOf(event: JSONObject, warnings: MutableSet<String>): Map<EventParameter, Double> {
    val values = mutableMapOf<EventParameter, Double>()
    for (entry in event.optJSONArray(EVENT_PARAMETERS)?.objects().orEmpty()) {
        val id = entry.optString(PARAMETER_ID)
        val parameter = EventParameter.entries.find { it.id == id }
        val value = entry.optDouble(PARAMETER_VALUE)
        when {
            parameter == null -> warnings += "The event parameter \"$id\" doesn't play"
            value.isFinite() -> values[parameter] = value.coerceIn(parameter.range)
        }
    }
    return values
}

private fun Map<EventParameter, Double>.valueOf(parameter: EventParameter): Double =
    this[parameter] ?: parameter.defaultValue

/**
 * @return The audio event, or null if it names no audio file
 */
private fun audioEventOf(event: JSONObject, warnings: MutableSet<String>): AudioEvent? {
    val waveformPath = event.optString(EVENT_WAVEFORM_PATH)
    if (waveformPath.isEmpty()) {
        warnings += "An audio event without an $EVENT_WAVEFORM_PATH doesn't play"
        return null
    }
    for (key in listOf(EVENT_WAVEFORM_LOOP_ENABLED, EVENT_WAVEFORM_USE_VOLUME_ENVELOPE)) {
        if (event.optBoolean(key)) {
            warnings += "$key doesn't apply: audio plays once, without an envelope"
        }
    }
    return AudioEvent(
        timeOf(event),
        waveformPath,
        durationOf(event),
        eventParametersOf(event, warnings).valueOf(EventParameter.AUDIO_VOLUME)
    )
}

/**
 * @return A dynamic parameter as the curve that sets it, or null if it doesn't apply
 */
private fun dynamicParameterOf(parameter: JSONObject, warnings: MutableSet<String>): ParameterCurve? {
    val value = parameter.optDouble(PARAMETER_VALUE)
    val control = controlParameterOf(parameter, warnings)
    if (control == null || !value.isFinite()) {
        return null
    }
    return ParameterCurve(control, listOf(TimedValue(timeOf(parameter), value.coerceIn(control.range))))
}

/**
 * @return The curve with its points at their times in the pattern, or null if it doesn't apply
 */
private fun parameterCurveOf(curve: JSONObject, warnings: MutableSet<String>): ParameterCurve? {
    val control = controlParameterOf(curve, warnings) ?: return null
    val curveTime = timeOf(curve)
    val points = curve.optJSONArray(CONTROL_POINTS)?.objects().orEmpty()
        .filter { it.optDouble(PARAMETER_VALUE).isFinite() }
        .map { TimedValue(curveTime + timeOf(it), it.optDouble(PARAMETER_VALUE).coerceIn(control.range)) }
        // Stable, so that points at the same time keep jumping from the first to the second
        .sortedBy { it.time }
    return if (points.isEmpty()) null else ParameterCurve(control, points)
}

private fun controlParameterOf(entry: JSONObject, warnings: MutableSet<String>): ControlParameter? {
    val id = entry.optString(PARAMETER_ID)
    return ControlParameter.entries.find { it.id == id }.also {
        if (it == null) {
            warnings += "The parameter \"$id\" doesn't apply"
        }
    }
}

/**
 * @return The `Time` of [entry] in seconds, 0 if it has none
 */
private fun timeOf(entry: JSONObject): Double = entry.optDouble(TIME).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0

/**
 * @return The `EventDuration` of [event] in seconds, or null if it has none
 */
private fun durationOf(event: JSONObject): Double? =
    event.optDouble(EVENT_DURATION).takeIf { it.isFinite() }?.coerceAtLeast(0.0)

/**
 * @return The elements of the array that are JSON objects
 */
private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
