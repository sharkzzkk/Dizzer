package dev.shark.dizzer.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How much of the instrumental the AI effect takes out.
 *
 * One process-wide value, like [AudioEffects]: the slider in the player writes
 * it and the separation step reads it. Zero is off, one keeps only the voice.
 */
object VocalIsolation {

    private val _strength = MutableStateFlow(0f)
    val strength: StateFlow<Float> = _strength.asStateFlow()

    fun setStrength(value: Float) {
        _strength.value = value.coerceIn(0f, 1f)
    }
}
