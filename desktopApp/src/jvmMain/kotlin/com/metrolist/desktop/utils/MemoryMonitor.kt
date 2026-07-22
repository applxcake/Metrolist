/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.lang.management.ManagementFactory
import java.lang.management.MemoryMXBean
import java.lang.management.MemoryPoolMXBean
import kotlin.time.Duration.Companion.milliseconds

object MemoryMonitor {
    private val memoryBean: MemoryMXBean = ManagementFactory.getMemoryMXBean()
    private val memoryPools: List<MemoryPoolMXBean> = ManagementFactory.getMemoryPoolMXBeans()

    private val _memoryInfo = MutableStateFlow<MemoryInfo>(MemoryInfo())
    val memoryInfo: StateFlow<MemoryInfo> = _memoryInfo.asStateFlow()

    private var monitoringJob: Job? = null
    private var scope: CoroutineScope? = null
    private var isMonitoring = false

    data class MemoryInfo(
        val heapUsed: Long = 0L,
        val heapMax: Long = 0L,
        val heapCommitted: Long = 0L,
        val nonHeapUsed: Long = 0L,
        val nonHeapMax: Long = 0L,
        val totalUsed: Long = 0L,
        val totalMax: Long = 0L,
        val nativeRss: Long = 0L,
        val gcCount: Long = 0L,
        val gcTime: Long = 0L,
        val poolInfo: Map<String, PoolUsage> = emptyMap(),
        val lastUpdate: Long = System.currentTimeMillis(),
    ) {
        val heapUsagePercent: Float
            get() = if (heapMax > 0) (heapUsed.toFloat() / heapMax * 100) else 0f

        val totalUsagePercent: Float
            get() = if (totalMax > 0) (totalUsed.toFloat() / totalMax * 100) else 0f

        fun formatBytes(bytes: Long): String =
            when {
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> "${bytes / 1024} KB"
                bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
                else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
            }
    }

    data class PoolUsage(
        val name: String,
        val used: Long,
        val max: Long,
        val committed: Long,
    ) {
        val usagePercent: Float
            get() = if (max > 0) (used.toFloat() / max * 100) else 0f
    }

    fun initialize(
        coroutineScope: CoroutineScope,
        intervalMs: Long = 5000L,
    ) {
        if (isMonitoring) return

        scope = coroutineScope
        isMonitoring = true

        monitoringJob =
            scope?.launch(Dispatchers.IO) {
                while (isMonitoring) {
                    updateMemoryInfo()
                    delay(intervalMs.milliseconds)
                }
            }

        AppLogger.info("MemoryMonitor", "Memory monitoring initialized")
    }

    fun shutdown() {
        isMonitoring = false
        monitoringJob?.cancel()
        monitoringJob = null
        scope = null
        AppLogger.info("MemoryMonitor", "Memory monitoring stopped")
    }

    fun updateMemoryInfo() {
        try {
            val heapUsage = memoryBean.heapMemoryUsage
            val nonHeapUsage = memoryBean.nonHeapMemoryUsage

            val gcBeans = ManagementFactory.getGarbageCollectorMXBeans()
            val totalGcCount = gcBeans.sumOf { it.collectionCount }
            val totalGcTime = gcBeans.sumOf { it.collectionTime }

            val poolInfo = mutableMapOf<String, PoolUsage>()
            for (pool in memoryPools) {
                val usage = pool.usage
                if (usage != null && usage.max > 0) {
                    poolInfo[pool.name] =
                        PoolUsage(
                            name = pool.name,
                            used = usage.used,
                            max = usage.max,
                            committed = usage.committed,
                        )
                }
            }

            val info =
                MemoryInfo(
                    heapUsed = heapUsage.used,
                    heapMax = heapUsage.max,
                    heapCommitted = heapUsage.committed,
                    nonHeapUsed = nonHeapUsage.used,
                    nonHeapMax = nonHeapUsage.max,
                    totalUsed = heapUsage.used + nonHeapUsage.used,
                    totalMax = heapUsage.max + nonHeapUsage.max,
                    nativeRss = readNativeRss(),
                    gcCount = totalGcCount,
                    gcTime = totalGcTime,
                    poolInfo = poolInfo,
                    lastUpdate = System.currentTimeMillis(),
                )

            _memoryInfo.value = info

            // Log warning if memory usage is high
            if (info.heapUsagePercent > 80f) {
                AppLogger.warning("MemoryMonitor", "High heap memory usage: ${info.heapUsagePercent}%")
            }

            // Hint GC when Old Gen is high. This little friend helps Skia native disposer free CleanableImpl instances
            val oldGen = poolInfo.entries.firstOrNull { it.key.contains("Old Gen") }
            if (oldGen != null && oldGen.value.usagePercent > 70f && info.gcCount > 0) {
                System.gc()
            }
        } catch (e: Exception) {
            AppLogger.error("MemoryMonitor", "Failed to update memory info", e)
        }
    }

    fun forceGarbageCollection() {
        try {
            val beforeGc = memoryBean.heapMemoryUsage.used
            System.gc()
            Thread.sleep(100)
            val afterGc = memoryBean.heapMemoryUsage.used
            val freed = beforeGc - afterGc

            updateMemoryInfo()

            AppLogger.info("MemoryMonitor", "GC forced. Freed: ${MemoryInfo().formatBytes(freed)}")
        } catch (e: Exception) {
            AppLogger.error("MemoryMonitor", "Failed to force GC", e)
        }
    }

    private fun readNativeRss(): Long {
        return try {
            val status =
                java.io.File("/proc/self/status").useLines { lines ->
                    lines.firstOrNull { it.startsWith("VmRSS:") }
                } ?: return 0L
            val parts = status.split("\\s+".toRegex())
            if (parts.size >= 2) parts[1].toLong() * 1024L else 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun getMemoryDump(): String {
        val info = _memoryInfo.value
        return buildString {
            appendLine("=== Memory Dump ===")
            appendLine("Timestamp: ${java.time.Instant.ofEpochMilli(info.lastUpdate)}")
            appendLine()
            appendLine("Heap Memory:")
            appendLine("  Used: ${info.formatBytes(info.heapUsed)}")
            appendLine("  Committed: ${info.formatBytes(info.heapCommitted)}")
            appendLine("  Max: ${info.formatBytes(info.heapMax)}")
            appendLine("  Usage: ${"%.2f".format(info.heapUsagePercent)}%")
            appendLine()
            appendLine("Non-Heap Memory:")
            appendLine("  Used: ${info.formatBytes(info.nonHeapUsed)}")
            appendLine("  Max: ${info.formatBytes(info.nonHeapMax)}")
            appendLine()
            appendLine("Native Memory:")
            appendLine("  RSS: ${info.formatBytes(info.nativeRss)}")
            appendLine()
            appendLine("Total Memory (Heap + Non-Heap):")
            appendLine("  Used: ${info.formatBytes(info.totalUsed)}")
            appendLine("  Max: ${info.formatBytes(info.totalMax)}")
            appendLine("  Usage: ${"%.2f".format(info.totalUsagePercent)}%")
            appendLine()
            appendLine("Garbage Collection:")
            appendLine("  Collections: ${info.gcCount}")
            appendLine("  Total Time: ${info.gcTime}ms")
            appendLine()
            appendLine("Memory Pools:")
            info.poolInfo.values.sortedByDescending { it.usagePercent }.forEach { pool ->
                appendLine("  ${pool.name}:")
                appendLine("    Used: ${info.formatBytes(pool.used)}")
                appendLine("    Max: ${info.formatBytes(pool.max)}")
                appendLine("    Usage: ${"%.2f".format(pool.usagePercent)}%")
            }
            appendLine("==================")
        }
    }

    fun detectPotentialLeaks(): List<String> {
        val warnings = mutableListOf<String>()
        val info = _memoryInfo.value

        // Check for high heap usage
        if (info.heapUsagePercent > 90f) {
            warnings.add("CRITICAL: Heap memory usage is ${"%.1f".format(info.heapUsagePercent)}%")
        } else if (info.heapUsagePercent > 75f) {
            warnings.add("WARNING: Heap memory usage is ${"%.1f".format(info.heapUsagePercent)}%")
        }

        // Check for specific pool issues
        info.poolInfo.forEach { (name, pool) ->
            when {
                name.contains("Old Gen") && pool.usagePercent > 80f -> {
                    warnings.add("Old Gen usage is ${"%.1f".format(pool.usagePercent)}% - possible memory leak")
                }

                name.contains("Metaspace") && pool.usagePercent > 80f -> {
                    warnings.add("Metaspace usage is ${"%.1f".format(pool.usagePercent)}% - possible classloader leak")
                }
            }
        }

        // Check GC behavior
        if (info.gcCount > 1000 && info.gcTime > 60000) {
            warnings.add("High GC activity: ${info.gcCount} collections, ${info.gcTime}ms total time")
        }

        return warnings
    }
}
