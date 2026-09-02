package com.metrolist.shared.db

expect suspend fun <R> MusicDatabase.withDatabaseTransaction(block: suspend () -> R): R
