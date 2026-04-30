package com.metrolist.desktop.tools

import dev.datlag.kcef.KCEF
import java.io.File

fun main() {
    val installDir = File("kcef-bundle")
    try {
        KCEF.initBlocking(builder = {
            installDir(installDir)
        })
    } catch (ex: Exception) {
        ex.printStackTrace()
        throw ex
    } finally {
        runCatching { KCEF.disposeBlocking() }
    }
}
