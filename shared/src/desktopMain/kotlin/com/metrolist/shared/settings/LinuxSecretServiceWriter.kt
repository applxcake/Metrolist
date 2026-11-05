@file:Suppress("ktlint:standard:function-naming")

package com.metrolist.shared.settings

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal fun runLinuxCredentialCommand(
    command: List<String>,
    input: String,
): CredentialCommandResult {
    if (command.getOrNull(1) != "store") return runCredentialCommand(command, input)
    // secret-tool accepts at most 8192 stdin bytes, even when it reports a successful store.
    return try {
        LinuxSecretServiceWriter.store(command.drop(3), input)
    } catch (error: LinkageError) {
        throw IllegalStateException("libsecret is unavailable", error)
    }
}

private object LinuxSecretServiceWriter {
    private interface Secret : Library {
        fun secret_password_storev_sync(
            schema: Pointer?,
            attributes: Pointer,
            collection: String?,
            label: String,
            password: String,
            cancellable: Pointer,
            error: PointerByReference,
        ): Int
    }

    private interface Glib : Library {
        fun g_hash_table_new_full(
            hash: Pointer,
            equal: Pointer,
            freeKey: Pointer,
            freeValue: Pointer,
        ): Pointer

        fun g_hash_table_insert(
            table: Pointer,
            key: Pointer,
            value: Pointer,
        ): Int

        fun g_hash_table_unref(table: Pointer)

        fun g_strdup(value: String): Pointer

        fun g_error_free(error: Pointer)
    }

    private interface Gio : Library {
        fun g_cancellable_new(): Pointer

        fun g_cancellable_cancel(cancellable: Pointer)
    }

    private interface Gobject : Library {
        fun g_object_unref(value: Pointer)
    }

    private val secret = Native.load("secret-1", Secret::class.java)
    private val glib = Native.load("glib-2.0", Glib::class.java)
    private val gio = Native.load("gio-2.0", Gio::class.java)
    private val gobject = Native.load("gobject-2.0", Gobject::class.java)
    private val glibFunctions = NativeLibrary.getInstance("glib-2.0")
    private val timeouts =
        Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "DesktopCredentialTimeout").apply { isDaemon = true }
        }

    fun store(
        attributes: List<String>,
        payload: String,
    ): CredentialCommandResult {
        val deadline = credentialDeadlineNanos()
        check(deadline > System.nanoTime()) { "Credential service timed out" }
        val table =
            glib.g_hash_table_new_full(
                glibFunctions.getFunction("g_str_hash"),
                glibFunctions.getFunction("g_str_equal"),
                glibFunctions.getFunction("g_free"),
                glibFunctions.getFunction("g_free"),
            )
        val cancellable = gio.g_cancellable_new()
        val cancellationLock = Any()
        var finished = false
        val timeout =
            timeouts.schedule(
                { synchronized(cancellationLock) { if (!finished) gio.g_cancellable_cancel(cancellable) } },
                (deadline - System.nanoTime()).coerceAtLeast(0L),
                TimeUnit.NANOSECONDS,
            )
        val error = PointerByReference()
        return try {
            attributes.chunked(2).forEach { (key, value) ->
                glib.g_hash_table_insert(table, glib.g_strdup(key), glib.g_strdup(value))
            }
            val saved = secret.secret_password_storev_sync(null, table, null, "Metrolist Desktop Secrets", payload, cancellable, error)
            CredentialCommandResult(if (saved != 0) 0 else 1, "", "")
        } finally {
            error.value?.let(glib::g_error_free)
            synchronized(cancellationLock) {
                finished = true
                timeout.cancel(false)
                gobject.g_object_unref(cancellable)
            }
            glib.g_hash_table_unref(table)
        }
    }
}
