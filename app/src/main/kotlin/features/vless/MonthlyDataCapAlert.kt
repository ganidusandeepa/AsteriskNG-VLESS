// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.R

internal enum class DataCapLevel(val percent: Int) {
    Normal(0),
    Warning80(80),
    Exceeded100(100),
}

internal data class DataCapStatus(
    val limitBytes: Long,
    val usedBytes: Long,
    val fraction: Float,
    val level: DataCapLevel,
)

/**
 * Computes monthly carrier data-cap progress and emits at most one alert notification
 * per month and threshold (80% warning, 100% limit reached).
 */
internal object MonthlyDataCapAlert {
    private const val PrefsName = "asterisk_data_cap_alerts"
    private const val KeyLastKey = "last_alert_key"
    private const val ChannelId = "data_cap_alerts"
    private const val NotificationId = 9042

    val PresetLimitsGb = listOf(0, 10, 25, 50, 100, 200)

    fun evaluate(usedBytes: Long, limitGb: Int): DataCapStatus? {
        if (limitGb <= 0) return null
        val limitBytes = limitGb.toLong() * 1024L * 1024L * 1024L
        val safeUsed = usedBytes.coerceAtLeast(0L)
        val fraction = (safeUsed.toDouble() / limitBytes.toDouble()).toFloat().coerceIn(0f, 1f)
        val pct = (safeUsed.toDouble() * 100.0) / limitBytes.toDouble()
        val level = when {
            pct >= 100.0 -> DataCapLevel.Exceeded100
            pct >= 80.0 -> DataCapLevel.Warning80
            else -> DataCapLevel.Normal
        }
        return DataCapStatus(
            limitBytes = limitBytes,
            usedBytes = safeUsed,
            fraction = fraction,
            level = level,
        )
    }

    fun checkAndNotify(
        context: Context,
        snapshot: MonthlyDataUsageSnapshot,
        limitGb: Int,
    ) {
        val status = evaluate(snapshot.mobileTotalBytes, limitGb) ?: return
        if (status.level == DataCapLevel.Normal) return
        val alertKey = "${snapshot.yearMonth}:${status.level.percent}"
        val prefs = context.applicationContext.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)
        if (prefs.getString(KeyLastKey, null) == alertKey) return

        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        runCatching {
            val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        ChannelId,
                        "Monthly Data Alerts",
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            }
            val title = if (status.level == DataCapLevel.Exceeded100) {
                "Monthly Data Cap Reached"
            } else {
                "Approaching Monthly Data Cap (80%)"
            }
            val body = "${MonthlyDataUsageStore.formatBytes(status.usedBytes)} used of $limitGb GB mobile limit"
            val notif = NotificationCompat.Builder(appContext, ChannelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(appContext).notify(NotificationId, notif)
            prefs.edit().putString(KeyLastKey, alertKey).apply()
        }
    }
}
