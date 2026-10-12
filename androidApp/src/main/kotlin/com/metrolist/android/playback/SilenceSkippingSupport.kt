package com.metrolist.android.playback

import android.content.Context
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import com.metrolist.shared.playback.InstantSilenceDetector
import com.metrolist.shared.playback.instantSilenceSeekTarget
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.pow

private const val MUSIC_MINIMUM_SILENCE_DURATION_US = 500_000L
private const val MUSIC_SILENCE_THRESHOLD_DB = -50.0

internal class SilenceSkippingSupport(
    context: Context,
    vararg extraProcessors: AudioProcessor,
) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val detector = SilenceDetectorAudioProcessor()
    val renderersFactory =
        object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParams: Boolean,
            ): AudioSink =
                DefaultAudioSink
                    .Builder(context)
                    // PCM16 keeps the equalizer and silence processors active, including with libopus.
                    .setEnableFloatOutput(false)
                    .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                    .setAudioProcessorChain(musicAudioProcessorChain(EqualizerAudioProcessor(), *extraProcessors, detector))
                    .build()
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

    fun attach(player: ExoPlayer) {
        player.skipSilenceEnabled = Settings.shared.skipSilence
        detector.enabled = Settings.shared.skipSilence && Settings.shared.skipSilenceInstant
        val playing = MutableStateFlow(player.isPlaying)
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing.value = isPlaying
                }
            }
        player.addListener(listener)
        scope.launch {
            try {
                snapshotFlow { Settings.shared.skipSilence to Settings.shared.skipSilenceInstant }
                    .combine(playing) { settings, isPlaying -> Triple(settings.first, settings.second, isPlaying) }
                    .collectLatest { (enabled, instant, isPlaying) ->
                        player.skipSilenceEnabled = enabled
                        detector.enabled = enabled && instant
                        detector.resetTracking()
                        while (enabled && instant && isPlaying && isActive) {
                            delay(50)
                            if (!player.isPlaying || !detector.isSilent()) continue
                            delay(200)
                            if (!player.isPlaying || !detector.isSilent()) continue
                            val target = instantSilenceSeekTarget(player.currentPosition, player.duration) ?: continue
                            detector.resetTracking()
                            player.seekTo(target)
                            delay(350)
                        }
                    }
            } finally {
                player.removeListener(listener)
            }
        }
    }

    fun close() = scope.cancel()
}

internal fun musicAudioProcessorChain(vararg processors: AudioProcessor): DefaultAudioSink.DefaultAudioProcessorChain =
    DefaultAudioSink.DefaultAudioProcessorChain(
        arrayOf(*processors),
        SilenceSkippingAudioProcessor(
            MUSIC_MINIMUM_SILENCE_DURATION_US,
            SilenceSkippingAudioProcessor.DEFAULT_SILENCE_RETENTION_RATIO,
            SilenceSkippingAudioProcessor.DEFAULT_MAX_SILENCE_TO_KEEP_DURATION_US,
            SilenceSkippingAudioProcessor.DEFAULT_MIN_VOLUME_TO_KEEP_PERCENTAGE,
            (Short.MAX_VALUE * 10.0.pow(MUSIC_SILENCE_THRESHOLD_DB / 20.0)).toInt().toShort(),
        ),
        SonicAudioProcessor(),
    )

internal class SilenceDetectorAudioProcessor : BaseAudioProcessor() {
    @Volatile var enabled = false
    private var detector: InstantSilenceDetector? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        detector = InstantSilenceDetector(inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    @Synchronized
    override fun queueInput(inputBuffer: ByteBuffer) {
        // An empty replaceOutputBuffer() can return the shared EMPTY_BUFFER that is also our input.
        if (!inputBuffer.hasRemaining()) return
        if (enabled) {
            inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            var offset = inputBuffer.position()
            while (offset + inputAudioFormat.bytesPerFrame <= inputBuffer.limit()) {
                var peak = 0
                repeat(inputAudioFormat.channelCount) {
                    peak = maxOf(peak, abs(inputBuffer.getShort(offset + it * 2).toInt()))
                }
                detector?.frame(peak)
                offset += inputAudioFormat.bytesPerFrame
            }
        } else {
            detector?.reset()
        }
        replaceOutputBuffer(inputBuffer.remaining()).apply {
            put(inputBuffer)
            flip()
        }
    }

    @Synchronized fun isSilent(): Boolean = enabled && detector?.isSilent == true

    @Synchronized fun resetTracking() {
        detector?.reset()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) = resetTracking()

    override fun onReset() = resetTracking()
}
