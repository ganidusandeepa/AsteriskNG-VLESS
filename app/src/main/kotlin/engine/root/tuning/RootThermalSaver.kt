// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.root.tuning

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.topjohnwu.superuser.Shell
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import system.AndroidRootShell

internal data class RootThermalStatus(
    val applied: Boolean = false,
    val appliedCount: Int = 0,
    val batteryTempCelsius: Float? = null,
    val error: String? = null,
)

internal object RootThermalProfile {
    /**
     * Strictly safe, reversible kernel sysctls that lower background CPU/zram/flash heat
     * without touching Android's thermal-engine or disabling hardware thermal protection.
     */
    val Entries: List<RootSysctlEntry> = listOf(
        // Reduce VM stats timer wakeups (1s -> 10s).
        RootSysctlEntry(key = "vm.stat_interval", value = "10"),
        // Flush dirty pages less aggressively (5s -> 15s) to cut flash/CPU wakeups while streaming.
        RootSysctlEntry(key = "vm.dirty_writeback_centisecs", value = "1500"),
        // Lower zram compression churn under heavy VPN + browser memory pressure.
        RootSysctlEntry(key = "vm.swappiness", value = "20"),
        // Disable kernel scheduler statistics accounting overhead.
        RootSysctlEntry(key = "kernel.sched_schedstats", value = "0"),
    )

    private val SafeValueRegex = Regex("^[0-9]+$")
    private val AllowedKeys: Set<String> = Entries.mapTo(HashSet(), RootSysctlEntry::key)

    fun sysctlKeyToProcPath(key: String): String? {
        if (key !in AllowedKeys) return null
        return "/proc/sys/" + key.replace('.', '/')
    }

    fun isSafeValue(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.isNotEmpty() && trimmed.length <= 16 && SafeValueRegex.matches(trimmed)
    }

    fun formatBackupKv(saved: Map<String, String>): String {
        return saved.entries
            .filter { it.key in AllowedKeys && isSafeValue(it.value) }
            .joinToString("\n") { (k, v) -> "$k=${v.trim()}" }
    }

    fun parseBackupKv(raw: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        raw.lineSequence().forEach { line ->
            val idx = line.indexOf('=')
            if (idx <= 0) return@forEach
            val key = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            if (key in AllowedKeys && isSafeValue(value)) {
                result[key] = value
            }
        }
        return result
    }
}

/**
 * Strictly ROOT-only reversible low-heat tuner.
 * Never invoked by the VpnService path and never modifies Android thermal zones.
 */
internal class RootThermalSaver(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val backupFile = File(appContext.filesDir, "root_thermal_orig.kv")

    fun readBatteryTempCelsius(): Float? {
        return runCatching {
            val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return@runCatching null
            val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            if (tenths == Int.MIN_VALUE || tenths <= 0) null else tenths / 10f
        }.getOrNull()
    }

    suspend fun apply(): RootThermalStatus = withContext(Dispatchers.IO) {
        try {
            AndroidRootShell.configure()
            if (!Shell.getShell().isRoot) {
                return@withContext RootThermalStatus(
                    batteryTempCelsius = readBatteryTempCelsius(),
                    error = "Root (su) unavailable",
                )
            }
            val existingBackup = if (backupFile.isFile) {
                RootThermalProfile.parseBackupKv(runCatching { backupFile.readText() }.getOrDefault(""))
            } else {
                emptyMap()
            }
            val savedOriginal = LinkedHashMap<String, String>(existingBackup)
            var appliedCount = 0

            for (entry in RootThermalProfile.Entries) {
                val procPath = RootThermalProfile.sysctlKeyToProcPath(entry.key) ?: continue
                if (!procExists(procPath)) continue
                if (entry.key !in savedOriginal) {
                    val orig = readProc(procPath)
                    if (RootThermalProfile.isSafeValue(orig)) {
                        savedOriginal[entry.key] = orig
                    }
                }
                if (writeProc(procPath, entry.value)) {
                    appliedCount += 1
                }
            }

            if (savedOriginal.isNotEmpty() && !backupFile.isFile) {
                runCatching {
                    backupFile.parentFile?.mkdirs()
                    backupFile.writeText(RootThermalProfile.formatBackupKv(savedOriginal))
                }
            }

            RootThermalStatus(
                applied = appliedCount > 0,
                appliedCount = appliedCount,
                batteryTempCelsius = readBatteryTempCelsius(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            RootThermalStatus(
                batteryTempCelsius = readBatteryTempCelsius(),
                error = t.message?.take(80) ?: t.javaClass.simpleName,
            )
        }
    }

    suspend fun restore(): RootThermalStatus = withContext(Dispatchers.IO) {
        try {
            AndroidRootShell.configure()
            if (!Shell.getShell().isRoot) {
                return@withContext RootThermalStatus(
                    batteryTempCelsius = readBatteryTempCelsius(),
                    error = "Root (su) unavailable",
                )
            }
            if (backupFile.isFile) {
                val saved = RootThermalProfile.parseBackupKv(
                    runCatching { backupFile.readText() }.getOrDefault(""),
                )
                for ((key, value) in saved) {
                    val procPath = RootThermalProfile.sysctlKeyToProcPath(key) ?: continue
                    if (procExists(procPath)) {
                        writeProc(procPath, value)
                    }
                }
                runCatching { backupFile.delete() }
            }
            RootThermalStatus(
                applied = false,
                batteryTempCelsius = readBatteryTempCelsius(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            RootThermalStatus(
                batteryTempCelsius = readBatteryTempCelsius(),
                error = t.message?.take(80) ?: t.javaClass.simpleName,
            )
        }
    }

    suspend fun probeCurrent(): RootThermalStatus = withContext(Dispatchers.IO) {
        RootThermalStatus(
            applied = backupFile.isFile,
            batteryTempCelsius = readBatteryTempCelsius(),
        )
    }

    private fun procExists(path: String): Boolean {
        return Shell.cmd("test -w '$path'").exec().isSuccess
    }

    private fun readProc(path: String): String {
        val res = Shell.cmd("cat '$path' 2>/dev/null").exec()
        return if (res.isSuccess) res.out.joinToString(" ").trim() else ""
    }

    private fun writeProc(path: String, value: String): Boolean {
        if (!RootThermalProfile.isSafeValue(value)) return false
        return Shell.cmd("printf '%s' '${value.trim()}' > '$path'").exec().isSuccess
    }
}
