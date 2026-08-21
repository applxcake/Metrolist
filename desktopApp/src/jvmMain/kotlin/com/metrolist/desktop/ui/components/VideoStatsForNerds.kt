package com.metrolist.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.playback.VideoPlayerStats
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val StatsBackground = Color(0xEE121418)
private val StatsBorder = Color(0x33FFFFFF)
private val LabelColor = Color(0xFF8E99A8)
private val ValueColor = Color(0xFFF0F4F8)
private val HighlightCyan = Color(0xFF4DD0E1)
private val AccentGreen = Color(0xFF81C784)
private val WarningOrange = Color(0xFFFFB74D)
private val AlertRed = Color(0xFFE57373)

@Composable
fun VideoStatsForNerdsOverlay(
    modifier: Modifier = Modifier,
    onClose: () -> Unit = { UiState.showVideoStatsForNerds = false },
) {
    var stats by remember { mutableStateOf(PlayerState.getVideoStats()) }
    var copiedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            stats = PlayerState.getVideoStats()
            delay(200)
        }
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(2000)
            copiedFeedback = false
        }
    }

    val totalFrames = stats.renderedFrames + stats.droppedFrames
    val dropPercent = if (totalFrames > 0) (stats.droppedFrames.toDouble() / totalFrames) * 100.0 else 0.0
    val totalDurationMs = PlayerState.player.duration.value
    val syncOffset = stats.avSyncOffsetMs
    val syncColor =
        when {
            abs(syncOffset) < 45L -> AccentGreen
            abs(syncOffset) < 120L -> WarningOrange
            else -> AlertRed
        }

    Box(
        modifier =
            modifier
                .shadow(12.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(StatsBackground)
                .border(1.dp, StatsBorder, RoundedCornerShape(10.dp))
                .padding(12.dp)
                .widthIn(min = 380.dp, max = 500.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {},
    ) {
        Column {
            // Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Stats for nerds",
                    color = ValueColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (copiedFeedback) "Copied!" else "Copy Debug Info",
                        color = if (copiedFeedback) AccentGreen else HighlightCyan,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (copiedFeedback) AccentGreen.copy(alpha = 0.15f) else HighlightCyan.copy(alpha = 0.12f))
                                .clickable {
                                    PlayerState.copyVideoDebugInfo()
                                    copiedFeedback = true
                                }.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Close,
                            contentDescription = "Close Stats",
                            tint = LabelColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Stats Key-Value Grid
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatRow("Video ID / CPN", "${stats.videoId.ifBlank { "N/A" }} / ${stats.cpn.ifBlank { "N/A" }}")

                val videoCodecInfo =
                    if (stats.videoCodec.isNotBlank()) {
                        "${stats.videoCodec}${if (stats.videoBitrateKbps > 0) " (${stats.videoBitrateKbps} kbps)" else ""}"
                    } else {
                        "Resolving..."
                    }
                StatRow("Video Codec", videoCodecInfo)

                val audioCodecInfo =
                    if (stats.audioCodec.isNotBlank()) {
                        "${stats.audioCodec}${if (stats.audioBitrateKbps > 0) " (${stats.audioBitrateKbps} kbps)" else ""}, ${stats.audioSampleRate}Hz, ${stats.audioChannels}ch"
                    } else {
                        "opus, 48000Hz stereo"
                    }
                StatRow("Audio Codec", audioCodecInfo)

                StatRow("Container Format", stats.containerFormat.ifBlank { "matroska,webm" })

                val resText =
                    if (stats.videoResolution.isNotBlank()) {
                        "${stats.videoResolution}${if (stats.optimalResolution.isNotBlank() && stats.optimalResolution != stats.videoResolution) " (Optimal: ${stats.optimalResolution})" else ""}"
                    } else {
                        "N/A"
                    }
                StatRow("Resolution", resText)

                val fpsText = "%.2f / %.2f nominal".format(stats.fps, stats.targetFps)
                StatRow("Current FPS", fpsText)

                val frameStatsText =
                    "${stats.droppedFrames} / ${totalFrames.coerceAtLeast(stats.decodedFrames)} dropped (%.2f%%)".format(dropPercent)
                StatRow(
                    label = "Dropped Frames",
                    value = frameStatsText,
                    valueColor = if (stats.droppedFrames == 0L) AccentGreen else if (dropPercent < 1.0) WarningOrange else AlertRed,
                )

                val sign = if (syncOffset >= 0) "+" else ""
                val syncText = "$sign$syncOffset ms (PTS: ${formatDuration(stats.videoPtsMs)} | Audio: ${formatDuration(stats.audioClockMs)})"
                StatRow(
                    label = "A/V Sync (Drift)",
                    value = syncText,
                    valueColor = syncColor,
                )

                val renderDurationText = "%.2f ms (swscale SIMD)".format(stats.renderDurationMs)
                StatRow("Render Latency", renderDurationText)

                val colorSpaceText = "${stats.pixelFormat} (${stats.colorSpace}) -> RGBA"
                StatRow("Color Space", colorSpaceText)

                StatRow("Stream Source", stats.streamSource.ifBlank { "Direct HTTP Chunked" })

                if (stats.mediaSizeBytes > 0L) {
                    val readMb = stats.streamPositionBytes.toDouble() / (1024 * 1024)
                    val totalMb = stats.mediaSizeBytes.toDouble() / (1024 * 1024)
                    val pct = (stats.streamPositionBytes.toDouble() / stats.mediaSizeBytes) * 100.0
                    StatRow("Media Stream", "%.1f / %.1f MB (%.1f%%)".format(readMb, totalMb, pct))
                }

                val currentPosMs = stats.audioClockMs
                val posStr = "${formatDuration(currentPosMs)} / ${formatDuration(totalDurationMs)}"
                val volumeStr = "${(stats.volume * 100).roundToInt()}%"
                StatRow("Position / Vol", "$posStr | Vol: $volumeStr")
            }
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: Color = ValueColor,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = LabelColor,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
