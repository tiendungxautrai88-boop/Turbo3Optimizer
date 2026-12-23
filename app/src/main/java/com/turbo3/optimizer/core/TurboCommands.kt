package com.turbo3.optimizer.core

import android.os.Build

object TurboCommands {
    fun isRedmiTurbo3(): Boolean = Build.DEVICE.equals("peridot", ignoreCase = true)

    fun setPackageEnabled(packageName: String, enabled: Boolean): Result<String> {
        if (!ShizukuHelper.isValidPackageName(packageName)) {
            return Result.failure(IllegalArgumentException("Tên package không hợp lệ: $packageName"))
        }
        val cmd = if (enabled) {
            "cmd package install-existing --user 0 $packageName >/dev/null 2>&1; pm enable --user 0 $packageName"
        } else {
            "pm disable-user --user 0 $packageName || pm uninstall -k --user 0 $packageName"
        }
        return ShizukuHelper.runShellCommand(cmd)
    }

    fun setJoyoseDisabled(disable: Boolean): Result<String> =
        setPackageEnabled("com.xiaomi.joyose", enabled = !disable)

    fun setFhdPlusMode(
        enable: Boolean,
        targetSize: String = "1080x2400",
        targetDensity: Int = 425,
        requirePeridot: Boolean = true
    ): Result<String> {
        if (enable && requirePeridot && !isRedmiTurbo3()) {
            return Result.failure(
                UnsupportedOperationException("Chế độ FHD+ ($targetSize / ${targetDensity}dpi) chỉ thiết kế cho Redmi Turbo 3 (peridot)")
            )
        }
        val cmd = if (enable) {
            "wm size $targetSize && wm density $targetDensity"
        } else {
            "wm size reset && wm density reset"
        }
        return ShizukuHelper.runShellCommand(cmd)
    }

    fun force120Hz(enable: Boolean): Result<String> {
        val cmd = if (enable) {
            """
            settings put system min_refresh_rate 120.0 &&
            settings put system peak_refresh_rate 120.0 &&
            settings put system user_refresh_rate 120.0
            """.trimIndent()
        } else {
            """
            settings delete system min_refresh_rate;
            settings delete system peak_refresh_rate;
            settings put system user_refresh_rate 120.0
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd)
    }

    fun whitelistNotificationApp(packageName: String): Result<String> {
        if (!ShizukuHelper.isValidPackageName(packageName)) {
            return Result.failure(IllegalArgumentException("Tên package không hợp lệ: $packageName"))
        }
        val cmd = """
            dumpsys deviceidle whitelist +$packageName &&
            cmd appops set $packageName RUN_IN_BACKGROUND allow &&
            cmd appops set $packageName RUN_ANY_IN_BACKGROUND allow
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd)
    }
}
