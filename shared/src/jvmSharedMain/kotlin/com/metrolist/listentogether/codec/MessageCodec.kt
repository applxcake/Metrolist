/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.listentogether.codec

import com.metrolist.music.listentogether.proto.Listentogether
import com.metrolist.shared.listentogether.network.ApproveJoinPayload
import com.metrolist.shared.listentogether.network.ApproveSuggestionPayload
import com.metrolist.shared.listentogether.network.BufferCompletePayload
import com.metrolist.shared.listentogether.network.BufferReadyPayload
import com.metrolist.shared.listentogether.network.BufferWaitPayload
import com.metrolist.shared.listentogether.network.ClientCapabilities
import com.metrolist.shared.listentogether.network.CreateRoomPayload
import com.metrolist.shared.listentogether.network.ErrorPayload
import com.metrolist.shared.listentogether.network.HostChangedPayload
import com.metrolist.shared.listentogether.network.JoinApprovedPayload
import com.metrolist.shared.listentogether.network.JoinRejectedPayload
import com.metrolist.shared.listentogether.network.JoinRequestPayload
import com.metrolist.shared.listentogether.network.JoinRoomPayload
import com.metrolist.shared.listentogether.network.KickUserPayload
import com.metrolist.shared.listentogether.network.KickedPayload
import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.listentogether.network.PingPayload
import com.metrolist.shared.listentogether.network.PlaybackActionPayload
import com.metrolist.shared.listentogether.network.PongPayload
import com.metrolist.shared.listentogether.network.ReconnectPayload
import com.metrolist.shared.listentogether.network.ReconnectedPayload
import com.metrolist.shared.listentogether.network.RejectJoinPayload
import com.metrolist.shared.listentogether.network.RejectSuggestionPayload
import com.metrolist.shared.listentogether.network.RoomCreatedPayload
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.ServerCapabilities
import com.metrolist.shared.listentogether.network.SuggestTrackPayload
import com.metrolist.shared.listentogether.network.SuggestionApprovedPayload
import com.metrolist.shared.listentogether.network.SuggestionReceivedPayload
import com.metrolist.shared.listentogether.network.SuggestionRejectedPayload
import com.metrolist.shared.listentogether.network.SyncStatePayload
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.listentogether.network.TransferHostPayload
import com.metrolist.shared.listentogether.network.UserDisconnectedPayload
import com.metrolist.shared.listentogether.network.UserInfo
import com.metrolist.shared.listentogether.network.UserJoinedPayload
import com.metrolist.shared.listentogether.network.UserLeftPayload
import com.metrolist.shared.listentogether.network.UserReconnectedPayload
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Codec for encoding and decoding messages using Protocol Buffers
 */
class MessageCodec(
    var compressionEnabled: Boolean = false,
) {
    companion object {
        private const val COMPRESSION_THRESHOLD = 100 // Only compress if > 100 bytes
        private const val MAX_ENVELOPE_BYTES = 256 * 1024
        private const val MAX_PAYLOAD_BYTES = 2 * 1024 * 1024
    }

    /**
     * Encode a message using Protocol Buffers
     */
    fun encode(
        msgType: String,
        payload: Any?,
    ): ByteArray = encodeProtobuf(msgType, payload)

    /**
     * Decode a protobuf message
     */
    fun decode(data: ByteArray): Pair<String, ByteArray> = decodeProtobuf(data)

    /**
     * Encode message using Protocol Buffers
     */
    private fun encodeProtobuf(
        msgType: String,
        payload: Any?,
    ): ByteArray {
        require(msgType in knownMessageTypes) { "Unsupported Listen Together message type: $msgType" }
        require(payloadMatchesMessageType(msgType, payload)) { "Invalid payload for Listen Together message type: $msgType" }
        var payloadBytes = byteArrayOf()
        var compressed = false

        if (payload != null) {
            val protoMsg = toProtoMessage(payload)
            payloadBytes = protoMsg.toByteArray()
            require(payloadBytes.size <= MAX_PAYLOAD_BYTES) { "Listen Together payload exceeds the size limit" }

            // Compress if enabled and payload is large enough
            if (compressionEnabled && payloadBytes.size > COMPRESSION_THRESHOLD) {
                val compressedBytes = compressData(payloadBytes)
                if (compressedBytes.size < payloadBytes.size) {
                    payloadBytes = compressedBytes
                    compressed = true
                }
            }
        }

        val envelope =
            Listentogether.Envelope
                .newBuilder()
                .setType(msgType)
                .setPayload(
                    com.google.protobuf.ByteString
                        .copyFrom(payloadBytes),
                ).setCompressed(compressed)
                .build()

        return envelope.toByteArray().also {
            require(it.size <= MAX_ENVELOPE_BYTES) { "Listen Together envelope exceeds the size limit" }
        }
    }

    /**
     * Decode protobuf message
     */
    private fun decodeProtobuf(data: ByteArray): Pair<String, ByteArray> {
        require(data.size <= MAX_ENVELOPE_BYTES) { "Listen Together envelope exceeds the size limit" }
        val envelope = Listentogether.Envelope.parseFrom(data)
        require(envelope.type in knownMessageTypes) { "Unsupported Listen Together message type: ${envelope.type}" }

        var payloadBytes = envelope.payload.toByteArray()

        if (envelope.compressed) {
            payloadBytes = decompressData(payloadBytes)
        }
        require(payloadBytes.size <= MAX_PAYLOAD_BYTES) { "Listen Together payload exceeds the size limit" }

        return Pair(envelope.type, payloadBytes)
    }

    /**
     * Compress data using GZIP
     */
    private fun compressData(data: ByteArray): ByteArray {
        val outputStream = ByteArrayOutputStream()
        GZIPOutputStream(outputStream).use { gzip ->
            gzip.write(data)
        }
        return outputStream.toByteArray()
    }

    /**
     * Decompress GZIP data
     */
    private fun decompressData(data: ByteArray): ByteArray {
        try {
            return GZIPInputStream(ByteArrayInputStream(data)).use { gzip ->
                val output = ByteArrayOutputStream(minOf(data.size * 4, MAX_PAYLOAD_BYTES))
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = gzip.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= MAX_PAYLOAD_BYTES) {
                        "Compressed Listen Together payload exceeds the size limit"
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid compressed Listen Together payload", e)
        }
    }

    /**
     * Convert Kotlin objects to protobuf messages
     */
    private fun toProtoMessage(payload: Any): com.google.protobuf.MessageLite =
        when (payload) {
            is CreateRoomPayload -> {
                Listentogether.CreateRoomPayload
                    .newBuilder()
                    .setUsername(payload.username)
                    .build()
            }

            is JoinRoomPayload -> {
                Listentogether.JoinRoomPayload
                    .newBuilder()
                    .setRoomCode(payload.roomCode)
                    .setUsername(payload.username)
                    .build()
            }

            is ApproveJoinPayload -> {
                Listentogether.ApproveJoinPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .build()
            }

            is RejectJoinPayload -> {
                Listentogether.RejectJoinPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setReason(payload.reason ?: "")
                    .build()
            }

            is PlaybackActionPayload -> {
                val builder =
                    Listentogether.PlaybackActionPayload
                        .newBuilder()
                        .setAction(payload.action)
                        .setPosition(payload.position ?: 0)
                        .setInsertNext(payload.insertNext ?: false)
                        .setVolume(payload.volume ?: 1f)
                        .setServerTime(payload.serverTime ?: 0)
                        .setRevision(payload.revision)
                        .setCapturedAtServerTime(payload.capturedAtServerTime ?: 0)

                payload.trackId?.let { builder.setTrackId(it) }
                payload.trackInfo?.let { builder.setTrackInfo(trackInfoToProto(it)) }
                payload.queueTitle?.let { builder.setQueueTitle(it) }
                payload.queue?.forEach { track ->
                    builder.addQueue(trackInfoToProto(track))
                }

                builder.build()
            }

            is PingPayload -> {
                Listentogether.PingPayload
                    .newBuilder()
                    .setClientTime(payload.clientTime)
                    .setSequence(payload.sequence)
                    .build()
            }

            is BufferReadyPayload -> {
                Listentogether.BufferReadyPayload
                    .newBuilder()
                    .setTrackId(payload.trackId)
                    .build()
            }

            is KickUserPayload -> {
                Listentogether.KickUserPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setReason(payload.reason ?: "")
                    .build()
            }

            is SuggestTrackPayload -> {
                val builder = Listentogether.SuggestTrackPayload.newBuilder()
                payload.trackInfo.let { builder.setTrackInfo(trackInfoToProto(it)) }
                builder.build()
            }

            is ApproveSuggestionPayload -> {
                Listentogether.ApproveSuggestionPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .build()
            }

            is RejectSuggestionPayload -> {
                Listentogether.RejectSuggestionPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setReason(payload.reason ?: "")
                    .build()
            }

            is ReconnectPayload -> {
                Listentogether.ReconnectPayload
                    .newBuilder()
                    .setSessionToken(payload.sessionToken)
                    .build()
            }

            is ClientCapabilities -> {
                Listentogether.ClientCapabilities
                    .newBuilder()
                    .setSupportsProtobuf(payload.supportsProtobuf)
                    .setSupportsCompression(payload.supportsCompression)
                    .setClientVersion(payload.clientVersion)
                    .build()
            }

            is ServerCapabilities -> {
                Listentogether.ServerCapabilities
                    .newBuilder()
                    .setSupportsProtobuf(payload.supportsProtobuf)
                    .setSupportsCompression(payload.supportsCompression)
                    .setServerVersion(payload.serverVersion)
                    .build()
            }

            is TransferHostPayload -> {
                Listentogether.TransferHostPayload
                    .newBuilder()
                    .setNewHostId(payload.newHostId)
                    .build()
            }

            is RoomCreatedPayload -> {
                Listentogether.RoomCreatedPayload
                    .newBuilder()
                    .setRoomCode(payload.roomCode)
                    .setUserId(payload.userId)
                    .setSessionToken(payload.sessionToken)
                    .build()
            }

            is JoinRequestPayload -> {
                Listentogether.JoinRequestPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is JoinApprovedPayload -> {
                Listentogether.JoinApprovedPayload
                    .newBuilder()
                    .setRoomCode(payload.roomCode)
                    .setUserId(payload.userId)
                    .setSessionToken(payload.sessionToken)
                    .setState(roomStateToProto(payload.state))
                    .build()
            }

            is JoinRejectedPayload -> {
                Listentogether.JoinRejectedPayload
                    .newBuilder()
                    .setReason(payload.reason)
                    .build()
            }

            is UserJoinedPayload -> {
                Listentogether.UserJoinedPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is UserLeftPayload -> {
                Listentogether.UserLeftPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is BufferWaitPayload -> {
                Listentogether.BufferWaitPayload
                    .newBuilder()
                    .setTrackId(payload.trackId)
                    .addAllWaitingFor(payload.waitingFor)
                    .build()
            }

            is BufferCompletePayload -> {
                Listentogether.BufferCompletePayload
                    .newBuilder()
                    .setTrackId(payload.trackId)
                    .build()
            }

            is ErrorPayload -> {
                Listentogether.ErrorPayload
                    .newBuilder()
                    .setCode(payload.code)
                    .setMessage(payload.message)
                    .build()
            }

            is PongPayload -> {
                Listentogether.PongPayload
                    .newBuilder()
                    .setClientTime(payload.clientTime)
                    .setServerReceiveTime(payload.serverReceiveTime)
                    .setServerSendTime(payload.serverSendTime)
                    .setSequence(payload.sequence)
                    .build()
            }

            is HostChangedPayload -> {
                Listentogether.HostChangedPayload
                    .newBuilder()
                    .setNewHostId(payload.newHostId)
                    .setNewHostName(payload.newHostName)
                    .build()
            }

            is KickedPayload -> {
                Listentogether.KickedPayload
                    .newBuilder()
                    .setReason(payload.reason)
                    .build()
            }

            is SyncStatePayload -> {
                val builder =
                    Listentogether.SyncStatePayload
                        .newBuilder()
                        .setIsPlaying(payload.isPlaying)
                        .setPosition(payload.position)
                        .setLastUpdate(payload.lastUpdate)
                        .setRevision(payload.revision)
                payload.currentTrack?.let { builder.setCurrentTrack(trackInfoToProto(it)) }
                payload.queue?.forEach { builder.addQueue(trackInfoToProto(it)) }
                payload.volume?.let { builder.setVolume(it) }
                builder.build()
            }

            is ReconnectedPayload -> {
                Listentogether.ReconnectedPayload
                    .newBuilder()
                    .setRoomCode(payload.roomCode)
                    .setUserId(payload.userId)
                    .setState(roomStateToProto(payload.state))
                    .setIsHost(payload.isHost)
                    .build()
            }

            is UserReconnectedPayload -> {
                Listentogether.UserReconnectedPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is UserDisconnectedPayload -> {
                Listentogether.UserDisconnectedPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is SuggestionReceivedPayload -> {
                Listentogether.SuggestionReceivedPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setFromUserId(payload.fromUserId)
                    .setFromUsername(payload.fromUsername)
                    .setTrackInfo(trackInfoToProto(payload.trackInfo))
                    .build()
            }

            is SuggestionApprovedPayload -> {
                Listentogether.SuggestionApprovedPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setTrackInfo(trackInfoToProto(payload.trackInfo))
                    .build()
            }

            is SuggestionRejectedPayload -> {
                Listentogether.SuggestionRejectedPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setReason(payload.reason.orEmpty())
                    .build()
            }

            else -> {
                throw IllegalArgumentException("Unsupported payload type: ${payload::class.simpleName}")
            }
        }

    /**
     * Decode protobuf payload to Kotlin objects
     */
    fun decodePayload(
        msgType: String,
        payloadBytes: ByteArray,
    ): Any? {
        require(msgType in knownMessageTypes) { "Unsupported Listen Together message type: $msgType" }
        require(payloadBytes.size <= MAX_PAYLOAD_BYTES) { "Listen Together payload exceeds the size limit" }
        if (payloadBytes.isEmpty()) {
            require(msgType == MessageTypes.LEAVE_ROOM || msgType == MessageTypes.REQUEST_SYNC) {
                "Payload is required for Listen Together message type: $msgType"
            }
            return null
        }

        return decodeProtobufPayload(msgType, payloadBytes)
    }

    /**
     * Decode protobuf payload
     */
    private fun decodeProtobufPayload(
        msgType: String,
        payloadBytes: ByteArray,
    ): Any? =
        when (msgType) {
            MessageTypes.CREATE_ROOM -> {
                val pb = Listentogether.CreateRoomPayload.parseFrom(payloadBytes)
                CreateRoomPayload(pb.username)
            }

            MessageTypes.JOIN_ROOM -> {
                val pb = Listentogether.JoinRoomPayload.parseFrom(payloadBytes)
                JoinRoomPayload(pb.roomCode, pb.username)
            }

            MessageTypes.APPROVE_JOIN -> {
                val pb = Listentogether.ApproveJoinPayload.parseFrom(payloadBytes)
                ApproveJoinPayload(pb.userId)
            }

            MessageTypes.REJECT_JOIN -> {
                val pb = Listentogether.RejectJoinPayload.parseFrom(payloadBytes)
                RejectJoinPayload(pb.userId, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.PLAYBACK_ACTION -> {
                decodePlaybackAction(payloadBytes)
            }

            MessageTypes.BUFFER_READY -> {
                val pb = Listentogether.BufferReadyPayload.parseFrom(payloadBytes)
                BufferReadyPayload(pb.trackId)
            }

            MessageTypes.KICK_USER -> {
                val pb = Listentogether.KickUserPayload.parseFrom(payloadBytes)
                KickUserPayload(pb.userId, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.TRANSFER_HOST -> {
                val pb = Listentogether.TransferHostPayload.parseFrom(payloadBytes)
                TransferHostPayload(pb.newHostId)
            }

            MessageTypes.PING -> {
                val pb = Listentogether.PingPayload.parseFrom(payloadBytes)
                PingPayload(pb.clientTime, pb.sequence)
            }

            MessageTypes.RECONNECT -> {
                val pb = Listentogether.ReconnectPayload.parseFrom(payloadBytes)
                ReconnectPayload(pb.sessionToken)
            }

            MessageTypes.SUGGEST_TRACK -> {
                val pb = Listentogether.SuggestTrackPayload.parseFrom(payloadBytes)
                SuggestTrackPayload(protoToTrackInfo(pb.trackInfo))
            }

            MessageTypes.APPROVE_SUGGESTION -> {
                val pb = Listentogether.ApproveSuggestionPayload.parseFrom(payloadBytes)
                ApproveSuggestionPayload(pb.suggestionId)
            }

            MessageTypes.REJECT_SUGGESTION -> {
                val pb = Listentogether.RejectSuggestionPayload.parseFrom(payloadBytes)
                RejectSuggestionPayload(pb.suggestionId, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.ROOM_CREATED -> {
                val pb = Listentogether.RoomCreatedPayload.parseFrom(payloadBytes)
                RoomCreatedPayload(pb.roomCode, pb.userId, pb.sessionToken)
            }

            MessageTypes.JOIN_REQUEST -> {
                val pb = Listentogether.JoinRequestPayload.parseFrom(payloadBytes)
                JoinRequestPayload(pb.userId, pb.username)
            }

            MessageTypes.JOIN_APPROVED -> {
                val pb = Listentogether.JoinApprovedPayload.parseFrom(payloadBytes)
                JoinApprovedPayload(
                    pb.roomCode,
                    pb.userId,
                    pb.sessionToken,
                    protoToRoomState(pb.state),
                )
            }

            MessageTypes.JOIN_REJECTED -> {
                val pb = Listentogether.JoinRejectedPayload.parseFrom(payloadBytes)
                JoinRejectedPayload(pb.reason)
            }

            MessageTypes.USER_JOINED -> {
                val pb = Listentogether.UserJoinedPayload.parseFrom(payloadBytes)
                UserJoinedPayload(pb.userId, pb.username)
            }

            MessageTypes.USER_LEFT -> {
                val pb = Listentogether.UserLeftPayload.parseFrom(payloadBytes)
                UserLeftPayload(pb.userId, pb.username)
            }

            MessageTypes.SYNC_PLAYBACK -> {
                decodePlaybackAction(payloadBytes)
            }

            MessageTypes.PONG -> {
                val pb = Listentogether.PongPayload.parseFrom(payloadBytes)
                PongPayload(pb.clientTime, pb.serverReceiveTime, pb.serverSendTime, pb.sequence)
            }

            MessageTypes.BUFFER_WAIT -> {
                val pb = Listentogether.BufferWaitPayload.parseFrom(payloadBytes)
                BufferWaitPayload(pb.trackId, pb.waitingForList)
            }

            MessageTypes.BUFFER_COMPLETE -> {
                val pb = Listentogether.BufferCompletePayload.parseFrom(payloadBytes)
                BufferCompletePayload(pb.trackId)
            }

            MessageTypes.ERROR -> {
                val pb = Listentogether.ErrorPayload.parseFrom(payloadBytes)
                ErrorPayload(pb.code, pb.message)
            }

            MessageTypes.HOST_CHANGED -> {
                val pb = Listentogether.HostChangedPayload.parseFrom(payloadBytes)
                HostChangedPayload(pb.newHostId, pb.newHostName)
            }

            MessageTypes.KICKED -> {
                val pb = Listentogether.KickedPayload.parseFrom(payloadBytes)
                KickedPayload(pb.reason)
            }

            MessageTypes.SYNC_STATE -> {
                val pb = Listentogether.SyncStatePayload.parseFrom(payloadBytes)
                SyncStatePayload(
                    currentTrack = if (pb.hasCurrentTrack()) protoToTrackInfo(pb.currentTrack) else null,
                    isPlaying = pb.isPlaying,
                    position = pb.position,
                    lastUpdate = pb.lastUpdate,
                    queue = pb.queueList.map { protoToTrackInfo(it) },
                    volume = pb.volume,
                    revision = pb.revision,
                )
            }

            MessageTypes.RECONNECTED -> {
                val pb = Listentogether.ReconnectedPayload.parseFrom(payloadBytes)
                ReconnectedPayload(
                    pb.roomCode,
                    pb.userId,
                    protoToRoomState(pb.state),
                    pb.isHost,
                )
            }

            MessageTypes.USER_RECONNECTED -> {
                val pb = Listentogether.UserReconnectedPayload.parseFrom(payloadBytes)
                UserReconnectedPayload(pb.userId, pb.username)
            }

            MessageTypes.USER_DISCONNECTED -> {
                val pb = Listentogether.UserDisconnectedPayload.parseFrom(payloadBytes)
                UserDisconnectedPayload(pb.userId, pb.username)
            }

            MessageTypes.SUGGESTION_RECEIVED -> {
                val pb = Listentogether.SuggestionReceivedPayload.parseFrom(payloadBytes)
                SuggestionReceivedPayload(
                    pb.suggestionId,
                    pb.fromUserId,
                    pb.fromUsername,
                    protoToTrackInfo(pb.trackInfo),
                )
            }

            MessageTypes.SUGGESTION_APPROVED -> {
                val pb = Listentogether.SuggestionApprovedPayload.parseFrom(payloadBytes)
                SuggestionApprovedPayload(
                    pb.suggestionId,
                    protoToTrackInfo(pb.trackInfo),
                )
            }

            MessageTypes.SUGGESTION_REJECTED -> {
                val pb = Listentogether.SuggestionRejectedPayload.parseFrom(payloadBytes)
                SuggestionRejectedPayload(pb.suggestionId, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.CLIENT_CAPABILITIES -> {
                val pb = Listentogether.ClientCapabilities.parseFrom(payloadBytes)
                ClientCapabilities(pb.supportsProtobuf, pb.supportsCompression, pb.clientVersion)
            }

            MessageTypes.SERVER_CAPABILITIES -> {
                val pb = Listentogether.ServerCapabilities.parseFrom(payloadBytes)
                ServerCapabilities(pb.supportsProtobuf, pb.supportsCompression, pb.serverVersion)
            }

            else -> {
                throw IllegalArgumentException("Unsupported Listen Together message type: $msgType")
            }
        }

    private fun decodePlaybackAction(payloadBytes: ByteArray): PlaybackActionPayload {
        val pb = Listentogether.PlaybackActionPayload.parseFrom(payloadBytes)
        return PlaybackActionPayload(
            action = pb.action,
            trackId = pb.trackId.takeIf { it.isNotEmpty() },
            position = pb.position,
            trackInfo = if (pb.hasTrackInfo()) protoToTrackInfo(pb.trackInfo) else null,
            insertNext = pb.insertNext.takeIf { it },
            queue = pb.queueList.map(::protoToTrackInfo),
            queueTitle = pb.queueTitle.takeIf { it.isNotEmpty() },
            volume = pb.volume,
            serverTime = pb.serverTime.takeIf { it > 0 },
            revision = pb.revision,
            capturedAtServerTime = pb.capturedAtServerTime.takeIf { it > 0 },
        )
    }

    private fun payloadMatchesMessageType(
        msgType: String,
        payload: Any?,
    ): Boolean =
        when (msgType) {
            MessageTypes.LEAVE_ROOM, MessageTypes.REQUEST_SYNC -> payload == null
            MessageTypes.CREATE_ROOM -> payload is CreateRoomPayload
            MessageTypes.JOIN_ROOM -> payload is JoinRoomPayload
            MessageTypes.APPROVE_JOIN -> payload is ApproveJoinPayload
            MessageTypes.REJECT_JOIN -> payload is RejectJoinPayload
            MessageTypes.PLAYBACK_ACTION, MessageTypes.SYNC_PLAYBACK -> payload is PlaybackActionPayload
            MessageTypes.BUFFER_READY -> payload is BufferReadyPayload
            MessageTypes.KICK_USER -> payload is KickUserPayload
            MessageTypes.TRANSFER_HOST -> payload is TransferHostPayload
            MessageTypes.PING -> payload is PingPayload
            MessageTypes.RECONNECT -> payload is ReconnectPayload
            MessageTypes.SUGGEST_TRACK -> payload is SuggestTrackPayload
            MessageTypes.APPROVE_SUGGESTION -> payload is ApproveSuggestionPayload
            MessageTypes.REJECT_SUGGESTION -> payload is RejectSuggestionPayload
            MessageTypes.CLIENT_CAPABILITIES -> payload is ClientCapabilities
            MessageTypes.ROOM_CREATED -> payload is RoomCreatedPayload
            MessageTypes.JOIN_REQUEST -> payload is JoinRequestPayload
            MessageTypes.JOIN_APPROVED -> payload is JoinApprovedPayload
            MessageTypes.JOIN_REJECTED -> payload is JoinRejectedPayload
            MessageTypes.USER_JOINED -> payload is UserJoinedPayload
            MessageTypes.USER_LEFT -> payload is UserLeftPayload
            MessageTypes.BUFFER_WAIT -> payload is BufferWaitPayload
            MessageTypes.BUFFER_COMPLETE -> payload is BufferCompletePayload
            MessageTypes.ERROR -> payload is ErrorPayload
            MessageTypes.PONG -> payload is PongPayload
            MessageTypes.HOST_CHANGED -> payload is HostChangedPayload
            MessageTypes.KICKED -> payload is KickedPayload
            MessageTypes.SYNC_STATE -> payload is SyncStatePayload
            MessageTypes.RECONNECTED -> payload is ReconnectedPayload
            MessageTypes.USER_RECONNECTED -> payload is UserReconnectedPayload
            MessageTypes.USER_DISCONNECTED -> payload is UserDisconnectedPayload
            MessageTypes.SUGGESTION_RECEIVED -> payload is SuggestionReceivedPayload
            MessageTypes.SUGGESTION_APPROVED -> payload is SuggestionApprovedPayload
            MessageTypes.SUGGESTION_REJECTED -> payload is SuggestionRejectedPayload
            MessageTypes.SERVER_CAPABILITIES -> payload is ServerCapabilities
            else -> false
        }

    private val knownMessageTypes =
        setOf(
            MessageTypes.CREATE_ROOM,
            MessageTypes.JOIN_ROOM,
            MessageTypes.LEAVE_ROOM,
            MessageTypes.APPROVE_JOIN,
            MessageTypes.REJECT_JOIN,
            MessageTypes.PLAYBACK_ACTION,
            MessageTypes.BUFFER_READY,
            MessageTypes.KICK_USER,
            MessageTypes.TRANSFER_HOST,
            MessageTypes.PING,
            MessageTypes.REQUEST_SYNC,
            MessageTypes.RECONNECT,
            MessageTypes.SUGGEST_TRACK,
            MessageTypes.APPROVE_SUGGESTION,
            MessageTypes.REJECT_SUGGESTION,
            MessageTypes.ROOM_CREATED,
            MessageTypes.JOIN_REQUEST,
            MessageTypes.JOIN_APPROVED,
            MessageTypes.JOIN_REJECTED,
            MessageTypes.USER_JOINED,
            MessageTypes.USER_LEFT,
            MessageTypes.SYNC_PLAYBACK,
            MessageTypes.BUFFER_WAIT,
            MessageTypes.BUFFER_COMPLETE,
            MessageTypes.ERROR,
            MessageTypes.PONG,
            MessageTypes.HOST_CHANGED,
            MessageTypes.KICKED,
            MessageTypes.SYNC_STATE,
            MessageTypes.RECONNECTED,
            MessageTypes.USER_RECONNECTED,
            MessageTypes.USER_DISCONNECTED,
            MessageTypes.SUGGESTION_RECEIVED,
            MessageTypes.SUGGESTION_APPROVED,
            MessageTypes.SUGGESTION_REJECTED,
            MessageTypes.CLIENT_CAPABILITIES,
            MessageTypes.SERVER_CAPABILITIES,
        )

    // Helper conversion functions

    private fun trackInfoToProto(track: TrackInfo): Listentogether.TrackInfo =
        Listentogether.TrackInfo
            .newBuilder()
            .setId(track.id)
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbum(track.album ?: "")
            .setDuration(track.duration)
            .setThumbnail(track.thumbnail ?: "")
            .setSuggestedBy(track.suggestedBy ?: "")
            .build()

    private fun roomStateToProto(state: RoomState): Listentogether.RoomState {
        val builder =
            Listentogether.RoomState
                .newBuilder()
                .setRoomCode(state.roomCode)
                .setHostId(state.hostId)
                .addAllUsers(state.users.map(::userInfoToProto))
                .setIsPlaying(state.isPlaying)
                .setPosition(state.position)
                .setLastUpdate(state.lastUpdate)
                .setVolume(state.volume)
                .addAllQueue(state.queue.map(::trackInfoToProto))
                .setRevision(state.revision)
        state.currentTrack?.let { builder.setCurrentTrack(trackInfoToProto(it)) }
        return builder.build()
    }

    private fun userInfoToProto(user: UserInfo): Listentogether.UserInfo =
        Listentogether.UserInfo
            .newBuilder()
            .setUserId(user.userId)
            .setUsername(user.username)
            .setIsHost(user.isHost)
            .setIsConnected(user.isConnected)
            .build()

    private fun protoToTrackInfo(proto: Listentogether.TrackInfo): TrackInfo =
        TrackInfo(
            id = proto.id,
            title = proto.title,
            artist = proto.artist,
            album = proto.album.takeIf { it.isNotEmpty() },
            duration = proto.duration,
            thumbnail = proto.thumbnail.takeIf { it.isNotEmpty() },
            suggestedBy = proto.suggestedBy.takeIf { it.isNotEmpty() },
        )

    private fun protoToUserInfo(proto: Listentogether.UserInfo): UserInfo =
        UserInfo(
            userId = proto.userId,
            username = proto.username,
            isHost = proto.isHost,
            isConnected = proto.isConnected,
        )

    private fun protoToRoomState(proto: Listentogether.RoomState): RoomState =
        RoomState(
            roomCode = proto.roomCode,
            hostId = proto.hostId,
            users = proto.usersList.map { protoToUserInfo(it) },
            currentTrack = if (proto.hasCurrentTrack()) protoToTrackInfo(proto.currentTrack) else null,
            isPlaying = proto.isPlaying,
            position = proto.position,
            lastUpdate = proto.lastUpdate,
            volume = proto.volume,
            queue = proto.queueList.map { protoToTrackInfo(it) },
            revision = proto.revision,
        )
}
