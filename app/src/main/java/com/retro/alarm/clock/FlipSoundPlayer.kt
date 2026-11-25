package com.retro.alarm.clock

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

class FlipSoundPlayer(context: Context) {
    private val soundPool: SoundPool
    private var soundId: Int = 0
    private var isLoaded: Boolean = false

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(attributes)
            .build()

        soundPool.setOnLoadCompleteListener { _, _, status ->
            isLoaded = (status == 0)
        }

        soundId = soundPool.load(context, R.raw.flip_minute, 1)
    }

    fun play() {
        if (isLoaded) {
            soundPool.play(soundId, 0.7f, 0.7f, 1, 0, 1.0f)
        }
    }

    fun release() {
        soundPool.release()
    }
}

@Composable
fun rememberFlipSoundPlayer(): FlipSoundPlayer {
    val context = LocalContext.current
    val player = remember { FlipSoundPlayer(context) }
    DisposableEffect(player){
        onDispose{player.release()}
    }
    return player
}