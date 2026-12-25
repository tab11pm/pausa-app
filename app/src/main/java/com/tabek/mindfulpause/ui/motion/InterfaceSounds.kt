package com.tabek.mindfulpause.ui.motion

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.tabek.mindfulpause.R

internal fun mediaSoundPool(streams: Int): SoundPool? = runCatching {
    SoundPool.Builder().setMaxStreams(streams).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
}.getOrNull()

@Composable
internal fun rememberCapsuleSounds(enabled: Boolean): State<CapsuleSounds?> {
    val context = LocalContext.current
    val sounds = remember { mutableStateOf<CapsuleSounds?>(null) }
    DisposableEffect(context, enabled) {
        val pool = if (enabled) mediaSoundPool(1) else null
        sounds.value = pool?.let { runCatching { CapsuleSounds(context, it) }.getOrNull() }
        onDispose { pool?.release() }
    }
    return sounds
}

internal class CapsuleSounds(context: Context, private val pool: SoundPool) {
    private val drop = pool.load(context, R.raw.capsule_drop, 1)
    private val close = pool.load(context, R.raw.capsule_close, 1)

    fun land(slot: Int, stack: Boolean) {
        // A fuller capsule sounds higher. The final stack lands as one heavier object.
        play(drop, if (stack) .58f else .46f, if (stack) .86f else .96f + slot * .018f)
    }

    fun seal() = play(close, .66f, 1f)

    private fun play(id: Int, gain: Float, rate: Float) {
        // SoundPool skips unloaded samples. Never replay a missed contact from a callback.
        runCatching { pool.play(id, gain, gain, 1, 0, rate) }
    }
}
