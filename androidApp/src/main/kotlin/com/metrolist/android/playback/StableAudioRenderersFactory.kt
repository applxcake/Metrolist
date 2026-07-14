package com.metrolist.android.playback

import android.content.Context
import android.os.Handler
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

@UnstableApi
internal class StableAudioRenderersFactory(
    context: Context,
) : DefaultRenderersFactory(context) {
    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        val coreRendererIndex = out.size
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            audioSink,
            eventHandler,
            eventListener,
            out,
        )
        val rendererIndex =
            (coreRendererIndex until out.size).first { index ->
                out[index].javaClass == MediaCodecAudioRenderer::class.java
            }
        out[rendererIndex] =
            object : MediaCodecAudioRenderer(
                context,
                mediaCodecSelector,
                enableDecoderFallback,
                eventHandler,
                eventListener,
                audioSink,
            ) {
                override fun getCodecOperatingRateV23(
                    targetPlaybackSpeed: Float,
                    format: Format,
                    streamFormats: Array<Format>,
                ): Float {
                    val codecSpeed = if (targetPlaybackSpeed in 0.98f..1.02f) 1f else targetPlaybackSpeed
                    return super.getCodecOperatingRateV23(codecSpeed, format, streamFormats)
                }
            }
    }
}
