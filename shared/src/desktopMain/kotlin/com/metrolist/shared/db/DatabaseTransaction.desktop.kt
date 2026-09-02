package com.metrolist.shared.db

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

actual suspend fun <R> MusicDatabase.withDatabaseTransaction(block: suspend () -> R): R =
    useWriterConnection { connection -> connection.immediateTransaction { block() } }
