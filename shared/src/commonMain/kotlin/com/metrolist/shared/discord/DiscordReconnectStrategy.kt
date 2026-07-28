package com.metrolist.shared.discord

import com.metrolist.shared.utils.Logger

sealed interface ReconnectAction {
    data class Resume(
        val sessionId: String,
        val seq: Int,
    ) : ReconnectAction

    data object ReIdentify : ReconnectAction

    data object RefreshAndReIdentify : ReconnectAction

    data object SurfaceFatal : ReconnectAction
}

object DiscordReconnectStrategy {
    private const val TAG = "DiscordSvc"

    fun decide(
        closeCode: Int,
        hadSession: Boolean,
        seq: Int,
        sessionId: String?,
    ): ReconnectAction {
        val action =
            when (closeCode) {
                4000 -> {
                    if (hadSession && sessionId != null && seq > 0) {
                        ReconnectAction.Resume(sessionId, seq)
                    } else {
                        ReconnectAction.ReIdentify
                    }
                }

                4001, 4003, 4005, 4007, 4009 -> {
                    ReconnectAction.ReIdentify
                }

                4004 -> {
                    ReconnectAction.RefreshAndReIdentify
                }

                4014 -> {
                    ReconnectAction.SurfaceFatal
                }

                else -> {
                    ReconnectAction.ReIdentify
                }
            }
        Logger.d(TAG, "decide: closeCode=$closeCode, hadSession=$hadSession, seq=$seq -> ${action::class.simpleName}")
        return action
    }
}
