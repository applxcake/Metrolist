package com.metrolist.android.playback

import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.util.concurrent.ThreadLocalRandom

internal data class OpusMetadata(
    val title: String,
    val artist: String,
    val album: String?,
)

internal fun exportWebmOpus(
    source: File,
    target: File,
    metadata: OpusMetadata,
): Boolean =
    runCatching {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(source.absolutePath)
            val trackIndex =
                (0 until extractor.trackCount).firstOrNull { index ->
                    extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_OPUS
                } ?: return false
            val format = extractor.getTrackFormat(trackIndex)
            val opusHead = format.getByteBuffer("csd-0")?.remainingBytes()?.takeIf { it.startsWith(OPUS_HEAD) } ?: return false
            val preSkip = (opusHead[10].toInt() and 0xff) or ((opusHead[11].toInt() and 0xff) shl 8)
            val durationUs = format.getLongOrDefault(MediaFormat.KEY_DURATION, 0L)
            val maxPacketBytes = format.getIntegerOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024).coerceIn(4 * 1024, 1024 * 1024)
            val packetBuffer = ByteBuffer.allocate(maxPacketBytes)

            extractor.selectTrack(trackIndex)
            BufferedOutputStream(target.outputStream()).use { output ->
                val writer = OggPageWriter(output)
                writer.writePacket(opusHead, granulePosition = 0L, beginningOfStream = true)
                writer.writePacket(opusTagsPacket(metadata), granulePosition = 0L)

                var firstTimeUs = -1L
                var previousTimeUs = -1L
                while (true) {
                    packetBuffer.clear()
                    val packetSize = extractor.readSampleData(packetBuffer, 0)
                    if (packetSize < 0) break
                    val sampleTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                    if (firstTimeUs < 0L) firstTimeUs = sampleTimeUs
                    val packet = ByteArray(packetSize)
                    packetBuffer.position(0)
                    packetBuffer.get(packet)
                    extractor.advance()
                    val nextTimeUs = extractor.sampleTime
                    val inferredDurationUs = (sampleTimeUs - previousTimeUs).takeIf { it > 0L } ?: DEFAULT_PACKET_DURATION_US
                    val endTimeUs =
                        when {
                            nextTimeUs >= sampleTimeUs -> nextTimeUs
                            durationUs > sampleTimeUs -> durationUs
                            else -> sampleTimeUs + inferredDurationUs
                        }
                    val granule = preSkip + ((endTimeUs - firstTimeUs).coerceAtLeast(0L) * OPUS_SAMPLE_RATE / 1_000_000L)
                    writer.writePacket(packet, granulePosition = granule, endOfStream = nextTimeUs < 0L)
                    previousTimeUs = sampleTimeUs
                }
            }
            check(target.length() > 0L)
            true
        } finally {
            extractor.release()
        }
    }.getOrDefault(false)

internal fun opusTagsPacket(metadata: OpusMetadata): ByteArray {
    val vendor = "Metrolist".encodeToByteArray()
    val comments =
        buildList {
            add("TITLE=${metadata.title}")
            add("ARTIST=${metadata.artist}")
            metadata.album?.takeIf(String::isNotBlank)?.let { add("ALBUM=$it") }
        }.map(String::encodeToByteArray)
    return buildByteArray {
        append(OPUS_TAGS)
        appendLittleEndian(vendor.size)
        append(vendor)
        appendLittleEndian(comments.size)
        comments.forEach { comment ->
            appendLittleEndian(comment.size)
            append(comment)
        }
    }
}

private class OggPageWriter(
    private val output: OutputStream,
    private val serialNumber: Int = ThreadLocalRandom.current().nextInt(),
) {
    private var sequenceNumber = 0

    fun writePacket(
        packet: ByteArray,
        granulePosition: Long,
        beginningOfStream: Boolean = false,
        endOfStream: Boolean = false,
    ) {
        require(packet.size < MAX_OGG_PACKET_BYTES)
        val segmentCount = packet.size / 255 + 1
        val page =
            buildByteArray {
                append(OGG_CAPTURE)
                append(0)
                append((if (beginningOfStream) 2 else 0) or (if (endOfStream) 4 else 0))
                appendLittleEndian(granulePosition)
                appendLittleEndian(serialNumber)
                appendLittleEndian(sequenceNumber++)
                appendLittleEndian(0)
                append(segmentCount)
                repeat(segmentCount - 1) { append(255) }
                append(packet.size % 255)
                append(packet)
            }
        val checksum = oggCrc(page)
        repeat(4) { index -> page[22 + index] = (checksum ushr (index * 8)).toByte() }
        output.write(page)
    }
}

internal fun oggCrc(bytes: ByteArray): Int {
    var crc = 0
    bytes.forEach { byte ->
        crc = crc xor ((byte.toInt() and 0xff) shl 24)
        repeat(8) {
            crc = if (crc < 0) (crc shl 1) xor OGG_CRC_POLYNOMIAL else crc shl 1
        }
    }
    return crc
}

private class ByteArrayBuilder(
    initialCapacity: Int = 256,
) {
    private var bytes = ByteArray(initialCapacity)
    private var size = 0

    fun append(value: Int) {
        ensureCapacity(1)
        bytes[size++] = value.toByte()
    }

    fun append(values: ByteArray) {
        ensureCapacity(values.size)
        values.copyInto(bytes, size)
        size += values.size
    }

    fun appendLittleEndian(value: Int) = repeat(Int.SIZE_BYTES) { index -> append(value ushr (index * 8)) }

    fun appendLittleEndian(value: Long) = repeat(Long.SIZE_BYTES) { index -> append((value ushr (index * 8)).toInt()) }

    fun toByteArray(): ByteArray = bytes.copyOf(size)

    private fun ensureCapacity(extra: Int) {
        if (size + extra <= bytes.size) return
        bytes = bytes.copyOf(maxOf(bytes.size * 2, size + extra))
    }
}

private inline fun buildByteArray(block: ByteArrayBuilder.() -> Unit): ByteArray = ByteArrayBuilder().apply(block).toByteArray()

private fun ByteBuffer.remainingBytes(): ByteArray = ByteArray(remaining()).also(::get)

private fun ByteArray.startsWith(prefix: ByteArray): Boolean = size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

private fun MediaFormat.getLongOrDefault(
    key: String,
    default: Long,
): Long = if (containsKey(key)) getLong(key) else default

private fun MediaFormat.getIntegerOrDefault(
    key: String,
    default: Int,
): Int = if (containsKey(key)) getInteger(key) else default

private val OGG_CAPTURE = "OggS".encodeToByteArray()
private val OPUS_HEAD = "OpusHead".encodeToByteArray()
private val OPUS_TAGS = "OpusTags".encodeToByteArray()
private const val OGG_CRC_POLYNOMIAL = 0x04c11db7
private const val MAX_OGG_PACKET_BYTES = 255 * 255
private const val OPUS_SAMPLE_RATE = 48_000L
private const val DEFAULT_PACKET_DURATION_US = 20_000L
