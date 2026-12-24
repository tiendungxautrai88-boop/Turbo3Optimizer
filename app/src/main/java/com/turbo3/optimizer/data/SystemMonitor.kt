package com.turbo3.optimizer.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.turbo3.optimizer.core.ShizukuHelper
import java.io.File

data class SystemSnapshot(
    val deviceCodename: String,
    val batteryTempC: Float?,
    val batteryLevel: Int?,
    val isCharging: Boolean,
    val chargeWatts: Float?,
    val availableRamMb: Long,
    val totalRamMb: Long,
    val maxThermalZoneTempC: Float?
)

object SystemMonitor {

    fun readSnapshot(context: Context): SystemSnapshot {
        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val batteryTempC = tempTenths
            ?.takeIf { it != Int.MIN_VALUE }
            ?.let { it / 10f }

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryLevel = if (level >= 0 && scale > 0) (level * 100) / scale else null

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val currentUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val chargeWatts = if (isCharging && voltageMv > 0 && currentUa != Int.MIN_VALUE && currentUa != 0) {
            val absCurrent = kotlin.math.abs(currentUa).toFloat()
            // Xiaomi đôi khi trả µA (>10_000) hoặc mA (<10_000) tùy kernel HyperOS
            val currentAmps = if (absCurrent > 15_000f) absCurrent / 1_000_000f else absCurrent / 1_000f
            val volts = voltageMv / 1000f
            (currentAmps * volts).takeIf { it in 0.1f..200f }
        } else {
            null
        }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val availableRamMb = memInfo.availMem / (1024 * 1024)
        val totalRamMb = memInfo.totalMem / (1024 * 1024)

        return SystemSnapshot(
            deviceCodename = Build.DEVICE,
            batteryTempC = batteryTempC,
            batteryLevel = batteryLevel,
            isCharging = isCharging,
            chargeWatts = chargeWatts,
            availableRamMb = availableRamMb,
            totalRamMb = totalRamMb,
            maxThermalZoneTempC = readMaxThermalZoneTempC()
        )
    }

    private fun readMaxThermalZoneTempC(): Float? {
        val directTemps = readThermalViaFile()
        if (directTemps.isNotEmpty()) return directTemps.maxOrNull()

        val shellOut = ShizukuHelper.runShellCommand(
            "cat /sys/class/thermal/thermal_zone*/temp 2>/dev/null",
            checkPmErrors = false
        ).getOrNull().orEmpty()

        return shellOut.lineSequence()
            .mapNotNull { normalizeThermalTemp(it.trim().toFloatOrNull()) }
            .maxOrNull()
    }

    private fun readThermalViaFile(): List<Float> {
        val thermalDir = File("/sys/class/thermal")
        if (!thermalDir.exists() || !thermalDir.isDirectory) return emptyList()

        return thermalDir.listFiles()
            ?.filter { it.name.startsWith("thermal_zone") }
            ?.mapNotNull { zone ->
                val raw = runCatching { File(zone, "temp").readText().trim().toFloat() }.getOrNull()
                normalizeThermalTemp(raw)
            }
            .orEmpty()
    }

    private fun normalizeThermalTemp(raw: Float?): Float? {
        val temp = raw?.takeIf { it > 0f }?.let { if (it > 1000f) it / 1000f else it }
        return temp?.takeIf { it in 10f..125f }
    }
}
