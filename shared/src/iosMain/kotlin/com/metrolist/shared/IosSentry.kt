package com.metrolist.shared

/** Sideloading re-signs the app with random bundle IDs and drops the version suffix, so neither can name the release. */
fun iosSentryRelease(): String = "com.metrolist.ios@${BuildConfig.APP_VERSION}"

fun iosSentrySourceRevision(): String = BuildConfig.SOURCE_REVISION
