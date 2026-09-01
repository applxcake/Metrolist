package com.metrolist.shared.db

import androidx.room.withTransaction

actual suspend fun <R> MusicDatabase.withDatabaseTransaction(block: suspend () -> R): R = withTransaction(block)
