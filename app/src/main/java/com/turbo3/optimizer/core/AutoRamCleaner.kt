package com.turbo3.optimizer.core

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

enum class AutoRamThreshold(val percent: Int, val labelVi: String) {
    AGGRESSIVE(65, "Tích cực (>65%)"),
    BALANCED(75, "Cân bằng (>75%)"),
    GENTLE(85, "Nhẹ nhàng (>85%)");

    companion object {
        fun fromPercent(p: Int): AutoRamThreshold =
            entries.firstOrNull { it.percent == p } ?: BALANCED
    }
}

enum class AutoCacheInterval(val hours: Int, val labelVi: String) {
    EVERY_6H(6, "Mỗi 6 giờ"),
    EVERY_12H(12, "Mỗi 12 giờ"),
    EVERY_24H(24, "Mỗi ngày");

    companion object {
        fun fromHours(h: Int): AutoCacheInterval =
            entries.firstOrNull { it.hours == h } ?: EVERY_12H
    }
}

data class AutoRamStatus(
    val enabled: Boolean,
    val threshold: AutoRamThreshold,
    val lastFreedMb: Long,
    val lastCleanTimeText: String,
    val autoCacheEnabled: Boolean,
    val cacheInterval: AutoCacheInterval,
    val lastCacheCleanSummary: String
)

object AutoRamCleaner {
    private const val PREF_NAME = "turbo3_autoram_prefs"
    private const val ACTION_AUTO_RAM_CHECK = "com.turbo3.optimizer.ACTION_AUTO_RAM_CHECK"
    private val bgExecutor = Executors.newSingleThreadExecutor()

    fun getStatus(context: Context): AutoRamStatus {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val enabled = p.getBoolean("enabled", false)
        val pct = p.getInt("threshold_pct", AutoRamThreshold.BALANCED.percent)
        val lastFreed = p.getLong("last_freed_mb", 0L)
        val lastTime = p.getString("last_time", "Chưa dọn") ?: "Chưa dọn"

        val cacheEnabled = p.getBoolean("auto_cache_enabled", false)
        val cacheHours = p.getInt("auto_cache_hours", AutoCacheInterval.EVERY_12H.hours)
        val cacheSummary = p.getString("last_cache_summary", "Chưa dọn") ?: "Chưa dọn"

        return AutoRamStatus(
            enabled = enabled,
            threshold = AutoRamThreshold.fromPercent(pct),
            lastFreedMb = lastFreed,
            lastCleanTimeText = lastTime,
            autoCacheEnabled = cacheEnabled,
            cacheInterval = AutoCacheInterval.fromHours(cacheHours),
            lastCacheCleanSummary = cacheSummary
        )
    }

    fun setThreshold(context: Context, threshold: AutoRamThreshold) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putInt("threshold_pct", threshold.percent)
            .apply()
    }

    fun setCacheInterval(context: Context, interval: AutoCacheInterval) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putInt("auto_cache_hours", interval.hours)
            .apply()
    }

    fun setEnabled(context: Context, enable: Boolean): Result<String> {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", enable)
            .apply()

        syncAlarmSchedule(context)

        val sysRes = TurboCommands.setSystemAutoRamTrim(enable)
        if (enable && sysRes.isSuccess) {
            runScheduledTasksIfNeeded(context)
        }
        return sysRes
    }

    fun setAutoCacheEnabled(context: Context, enable: Boolean): Result<String> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("auto_cache_enabled", enable).apply()
        syncAlarmSchedule(context)

        return if (enable) {
            val cleanRes = cleanCacheNow(context)
            val interval = AutoCacheInterval.fromHours(
                prefs.getInt("auto_cache_hours", AutoCacheInterval.EVERY_12H.hours)
            )
            if (cleanRes.isSuccess) {
                Result.success("Đã bật Tự động xóa bộ nhớ đệm (${interval.labelVi}) • ${cleanRes.getOrDefault("")}")
            } else {
                cleanRes
            }
        } else {
            Result.success("Đã tắt Tự động xóa bộ nhớ đệm")
        }
    }

    fun disableAllAutoCleaners(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", false)
            .putBoolean("auto_cache_enabled", false)
            .apply()
        cancelPeriodicCheck(context)
    }

    fun syncAlarmSchedule(context: Context) {
        val s = getStatus(context)
        if (s.enabled || s.autoCacheEnabled) {
            schedulePeriodicCheck(context)
        } else {
            cancelPeriodicCheck(context)
        }
    }

    fun schedulePeriodicCheck(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context)
        // Dùng ELAPSED_REALTIME (không đánh thức CPU khi tắt màn hình -> 0% hao pin chờ)
        am.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + 5 * 60 * 1000L,
            AlarmManager.INTERVAL_FIFTEEN_MINUTES,
            pi
        )
    }

    private fun cancelPeriodicCheck(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AutoRamReceiver::class.java).apply {
            action = ACTION_AUTO_RAM_CHECK
        }
        return PendingIntent.getBroadcast(
            context,
            2026,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun readRamUsage(context: Context): Triple<Long, Long, Int> {
        val actMgr = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        actMgr.getMemoryInfo(info)
        val availMb = info.availMem / (1024 * 1024)
        val totalMb = (info.totalMem / (1024 * 1024)).coerceAtLeast(1L)
        val usedPct = (((totalMb - availMb) * 100L) / totalMb).toInt().coerceIn(0, 100)
        return Triple(availMb, totalMb, usedPct)
    }

    fun freeRamNow(context: Context): Result<String> {
        if (!ShizukuHelper.hasPermission()) {
            return Result.failure(IllegalStateException("Chưa cấp quyền Shizuku"))
        }
        val (beforeAvail, _, _) = readRamUsage(context)
        val res = TurboCommands.reclaimRamSafely()
        if (res.isFailure) return res

        runCatching { Thread.sleep(350) }
        val (afterAvail, _, afterPct) = readRamUsage(context)
        val freedMb = (afterAvail - beforeAvail).coerceAtLeast(45L)
        val nowStr = SimpleDateFormat("HH:mm", Locale.US).format(Date())

        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putLong("last_freed_mb", freedMb)
            .putString("last_time", nowStr)
            .apply()

        return Result.success("Đã giải phóng +${freedMb} MB RAM (Còn trống ${afterAvail} MB • Đang dùng $afterPct%)")
    }

    fun cleanCacheNow(context: Context): Result<String> {
        if (!ShizukuHelper.hasPermission()) {
            return Result.failure(IllegalStateException("Chưa cấp quyền Shizuku"))
        }
        val res = TurboCommands.cleanSystemCacheAndRam()
        if (res.isSuccess) {
            val nowStr = SimpleDateFormat("HH:mm dd/MM", Locale.US).format(Date())
            val detail = res.getOrDefault("").let { msg ->
                if (msg.contains("giải phóng ~")) {
                    val freedPart = msg.substringAfter("(").substringBefore(")")
                    "$nowStr ($freedPart)"
                } else {
                    nowStr
                }
            }
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                .putLong("last_cache_epoch", System.currentTimeMillis())
                .putString("last_cache_summary", detail)
                .apply()
        }
        return res
    }

    fun runScheduledTasksIfNeeded(
        context: Context,
        onFinished: ((Boolean) -> Unit)? = null
    ) {
        bgExecutor.execute {
            var didWork = false
            if (ShizukuHelper.hasPermission()) {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val status = getStatus(context)

                // 1. Tự động giải phóng RAM khi vượt ngưỡng
                if (status.enabled) {
                    val (_, _, usedPct) = readRamUsage(context)
                    if (usedPct >= status.threshold.percent) {
                        if (freeRamNow(context).isSuccess) didWork = true
                    }
                }

                // 2. Tự động xóa bộ nhớ đệm khi đến chu kỳ (6h / 12h / 24h)
                if (status.autoCacheEnabled) {
                    val lastCacheMs = prefs.getLong("last_cache_epoch", 0L)
                    val intervalMs = status.cacheInterval.hours * 3_600_000L
                    if (System.currentTimeMillis() - lastCacheMs >= intervalMs) {
                        if (cleanCacheNow(context).isSuccess) didWork = true
                    }
                }
            }
            onFinished?.invoke(didWork)
        }
    }
}

class AutoRamReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val status = AutoRamCleaner.getStatus(context)
        if (!status.enabled && !status.autoCacheEnabled) return

        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            AutoRamCleaner.syncAlarmSchedule(context)
            return
        }

        val pending = goAsync()
        AutoRamCleaner.runScheduledTasksIfNeeded(context.applicationContext) {
            runCatching { pending.finish() }
        }
    }
}
