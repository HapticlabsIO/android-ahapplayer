package io.hapticlabs.ahapplayer

import android.content.Context
import io.hapticlabs.engine.FrequencyRange
import io.hapticlabs.engine.HapticPlayer
import io.hapticlabs.hapticlabsplayer.core.HapticDevice

/**
 * Plays .ahap files, Apple's format of Core Haptics patterns, on Android.
 *
 * Haptic events play as Core Haptics plays them: transient events as pulses, and continuous events
 * as vibrations shaped by their envelopes, with the pattern's dynamic parameters and parameter
 * curves applied. Sharpness plays as the engine's frequency, as both stand for where in the range
 * of the device's actuator a vibration plays. In a file whose description has the line
 * `ABSOLUTE_FREQUENCIES=1`, sharpness instead plays at the frequency in hertz an iPhone plays it at,
 * mapped onto [frequencyRange]. The audio files of `AudioCustom` events play along, each from its
 * time. A file also plays the .ahap files its description lists in `AHAP_FILES`, as Hapticlabs
 * Studio's exports do.
 *
 * It plays, preloads and describes files like the players of other formats that build on
 * [HapticPlayer], and mixes its haptics with theirs.
 *
 * Get it with [getInstance] and call all functions from the main thread.
 */
class AhapPlayer private constructor(context: Context) :
    HapticPlayer(context, AhapFormat(FrequencyRange.of(HapticDevice(context).capabilities))) {
    companion object {
        private var instance: AhapPlayer? = null

        /**
         * Get the app's AhapPlayer, creating it on the first call.
         *
         * @param context A `Context` of the app. The AhapPlayer keeps its application context, for
         * resource access and system services
         */
        @JvmStatic
        fun getInstance(context: Context): AhapPlayer =
            instance ?: AhapPlayer(context.applicationContext).also { instance = it }
    }
}
