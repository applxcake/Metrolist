package com.metrolist.android.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

internal class AndroidAudioFocus(
    context: Context,
    private val isPlaying: StateFlow<Boolean>,
    private val pausePlayback: () -> Unit,
    private val resumePlayback: () -> Unit,
) {
    private val context = context.applicationContext
    private val audioManager = this.context.getSystemService(AudioManager::class.java)
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val state = AudioFocusState()
    private val focusListener = AudioManager.OnAudioFocusChangeListener(::onAudioFocusChange)
    private val focusRequest =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                ).setOnAudioFocusChangeListener(focusListener)
                .build()
        } else {
            null
        }
    private val noisyReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                if (intent.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
                state.cancelResume()
                if (isPlaying.value) pausePlayback()
                abandon()
            }
        }

    private var focusRequested = false
    private var hasFocus = false
    private var released = false

    init {
        ContextCompat.registerReceiver(
            this.context,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_EXPORTED,
        )
        scope.launch {
            isPlaying.drop(1).collect { playing ->
                if (!playing && !state.resumeOnGain) abandon()
            }
        }
    }

    fun request(): Boolean {
        state.cancelResume()
        if (hasFocus) return true
        if (focusRequested) abandon()
        val result =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioManager.requestAudioFocus(checkNotNull(focusRequest))
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                )
            }
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        focusRequested = hasFocus
        return hasFocus
    }

    fun pause() {
        state.cancelResume()
        abandon()
    }

    fun release() {
        if (released) return
        released = true
        state.cancelResume()
        abandon()
        context.unregisterReceiver(noisyReceiver)
        scope.cancel()
    }

    private fun onAudioFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                focusRequested = true
                hasFocus = true
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                focusRequested = false
                hasFocus = false
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            -> {
                hasFocus = false
            }
        }

        when (state.onFocusChange(change, isPlaying.value)) {
            AudioFocusAction.NONE -> Unit
            AudioFocusAction.PAUSE -> pausePlayback()
            AudioFocusAction.RESUME -> resumePlayback()
        }
    }

    private fun abandon() {
        if (focusRequested) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioManager.abandonAudioFocusRequest(checkNotNull(focusRequest))
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(focusListener)
            }
        }
        focusRequested = false
        hasFocus = false
    }
}

internal enum class AudioFocusAction {
    NONE,
    PAUSE,
    RESUME,
}

internal class AudioFocusState {
    var resumeOnGain = false
        private set

    fun onFocusChange(
        change: Int,
        isPlaying: Boolean,
    ): AudioFocusAction =
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                val action = if (resumeOnGain) AudioFocusAction.RESUME else AudioFocusAction.NONE
                resumeOnGain = false
                action
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnGain = false
                if (isPlaying) AudioFocusAction.PAUSE else AudioFocusAction.NONE
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            -> {
                resumeOnGain = resumeOnGain || isPlaying
                if (isPlaying) AudioFocusAction.PAUSE else AudioFocusAction.NONE
            }

            else -> {
                AudioFocusAction.NONE
            }
        }

    fun cancelResume() {
        resumeOnGain = false
    }
}
