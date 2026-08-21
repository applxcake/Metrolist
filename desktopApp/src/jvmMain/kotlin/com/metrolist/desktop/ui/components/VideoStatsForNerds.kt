package com.metrolist.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val StatsBackground = Color.Black.copy(alpha = 0.85f)
private val LabelColor = Color.White
private val ValueColor = Color.White

@Composable
fun VideoStatsForNerdsOverlay(
    modifier: Modifier = Modifier,
    onClose: () -> Unit = { UiState.showVideoStatsForNerds = false },
) {
    var stats by remember { mutableStateOf(PlayerState.getVideoStats()) }
    var dragOffset by remember { mutableStateOf(IntOffset.Zero) }
    var currentDateTime by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val formatter = DateTimeFormatter.ofPattern("EEE MMM dd yyyy HH:mm:ss 'GMT'Z (z)", Locale.getDefault())
        while (true) {
            stats = PlayerState.getVideoStats()
            currentDateTime = ZonedDateTime.now().format(formatter)
            delay(250)
        }
    }

    val totalFrames = stats.renderedFrames + stats.droppedFrames
    val totalFramesCount = totalFrames.coerceAtLeast(stats.decodedFrames)
    val dropPercent = if (totalFrames > 0) (stats.droppedFrames.toDouble() / totalFrames) * 100.0 else 0.0
    val totalDurationMs = PlayerState.player.duration.value
    val syncOffset = stats.avSyncOffsetMs
    val sign = if (syncOffset >= 0) "+" else ""

    Box(
        modifier =
            modifier
                .offset { dragOffset }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        dragOffset =
                            IntOffset(
                                (dragOffset.x + dragAmount.x).roundToInt(),
                                (dragOffset.y + dragAmount.y).roundToInt(),
                            )
                    }
                }.clip(RoundedCornerShape(6.dp))
                .background(StatsBackground)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .width(IntrinsicSize.Max)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {},
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(0.5.dp)) {
            // Row 1: Video ID / CPN + [x]
            StatRow(
                label = "Video ID / CPN",
                value = "${stats.videoId.ifBlank { "N/A" }} / ${stats.cpn.ifBlank { "N/A" }}",
                trailingContent = {
                    Text(
                        text = "[x]",
                        color = Color.White,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier =
                            Modifier
                                .clickable { onClose() }
                                .padding(start = 8.dp),
                    )
                },
            )

            // Row 2: MV Source
            if (stats.counterpartSource.isNotBlank()) {
                StatRow("MV Source", stats.counterpartSource)
            }

            // Row 3: Video Codec
            val videoCodecInfo =
                if (stats.videoCodec.isNotBlank()) {
                    "${stats.videoCodec}${if (stats.videoBitrateKbps > 0) " (${stats.videoBitrateKbps} kbps)" else ""}"
                } else {
                    "N/A"
                }
            StatRow("Video Codec", videoCodecInfo)

            // Row 3: Container Format
            StatRow("Container Format", stats.containerFormat.ifBlank { "N/A" })

            // Row 4: Resolution
            val resText =
                if (stats.videoResolution.isNotBlank()) {
                    "${stats.videoResolution}${if (stats.optimalResolution.isNotBlank() && stats.optimalResolution != stats.videoResolution) " (Optimal: ${stats.optimalResolution})" else ""}"
                } else {
                    "N/A"
                }
            StatRow("Resolution", resText)

            // Row 5: Current FPS
            val fpsText = "%.2f / %.2f nominal".format(stats.fps, stats.targetFps)
            StatRow("Current FPS", fpsText)

            // Row 6: Dropped Frames
            val frameStatsText =
                "${stats.droppedFrames} / $totalFramesCount dropped (%.2f%%)".format(dropPercent)
            StatRow("Dropped Frames", frameStatsText)

            // Row 7: A/V Sync (Drift)
            val syncText = "$sign$syncOffset ms (PTS: ${formatDuration(stats.videoPtsMs)} | Audio: ${formatDuration(stats.audioClockMs)})"
            StatRow("A/V Sync (Drift)", syncText)

            // Row 8: Render Latency
            StatRow("Render Latency", "%.2f ms".format(stats.renderDurationMs))

            // Row 9: Color Space
            val colorSpaceText =
                if (stats.pixelFormat.isNotBlank() || stats.colorSpace.isNotBlank()) {
                    buildString {
                        if (stats.pixelFormat.isNotBlank()) append(stats.pixelFormat)
                        if (stats.colorSpace.isNotBlank()) append(" (${stats.colorSpace})")
                        if (stats.colorConversion.isNotBlank()) append(" -> ${stats.colorConversion}")
                    }
                } else {
                    "N/A"
                }
            StatRow("Color Space", colorSpaceText)

            // Row 10: Stream Source
            StatRow("Stream Source", stats.streamSource.ifBlank { "N/A" })

            // Row 11: Media Stream
            if (stats.mediaSizeBytes > 0L) {
                val readMb = stats.streamPositionBytes.toDouble() / (1024 * 1024)
                val totalMb = stats.mediaSizeBytes.toDouble() / (1024 * 1024)
                val pct = (stats.streamPositionBytes.toDouble() / stats.mediaSizeBytes) * 100.0
                StatRow("Media Stream", "%.1f / %.1f MB (%.1f%%)".format(readMb, totalMb, pct))
            }

            // Row 12: Position / Volume
            val currentPosMs = stats.audioClockMs
            val posStr = "${formatDuration(currentPosMs)} / ${formatDuration(totalDurationMs)}"
            val volumeStr = "${(stats.volume * 100).roundToInt()}%"
            StatRow("Position / Vol", "$posStr | Vol: $volumeStr")

            // Row 13: Date
            StatRow("Date", currentDateTime)
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = LabelColor,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(135.dp),
        )
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value,
                color = ValueColor,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}
