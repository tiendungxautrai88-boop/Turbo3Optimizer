package com.turbo3.optimizer.core

import android.os.Build
import com.turbo3.optimizer.data.PackageState
import com.turbo3.optimizer.data.StateChecker

object TurboCommands {
    fun isRedmiTurbo3(): Boolean = Build.DEVICE.equals("peridot", ignoreCase = true)

    fun setPackageEnabled(packageName: String, enabled: Boolean): Result<String> {
        val pkg = packageName.trim()
        if (!ShizukuHelper.isValidPackageName(pkg)) {
            return Result.failure(IllegalArgumentException("Tên package không hợp lệ: $pkg"))
        }

        if (enabled) {
            // Khôi phục cả trường hợp bị uninstall --user 0 lẫn bị disable-user
            ShizukuHelper.runShellCommand("cmd package install-existing --user 0 $pkg || cmd package install-existing $pkg")
            ShizukuHelper.runShellCommand("pm enable --user 0 $pkg || pm default-state --user 0 $pkg")

            val after = StateChecker.getPackageState(pkg).getOrNull()
            return if (after == PackageState.ENABLED) {
                Result.success("Đã bật $pkg")
            } else {
                Result.failure(RuntimeException("Không thể bật lại $pkg (có thể gói không có trong ROM gốc)"))
            }
        } else {
            val current = StateChecker.getPackageState(pkg).getOrNull()
            if (current == PackageState.DISABLED || current == PackageState.UNINSTALLED_OR_MISSING) {
                return Result.success("$pkg đã được tắt sẵn")
            }

            // Thử các phương thức tắt/gỡ user 0 theo thứ tự tương thích HyperOS Android 14/15
            val attempts = listOf(
                "pm disable-user --user 0 $pkg",
                "cmd package uninstall -k --user 0 $pkg",
                "pm uninstall -k --user 0 $pkg",
                "pm uninstall --user 0 $pkg"
            )

            var lastErr = "Không thể tắt $pkg"
            for (cmd in attempts) {
                val res = ShizukuHelper.runShellCommand(cmd)
                val stateAfter = StateChecker.getPackageState(pkg).getOrNull()
                if (stateAfter == PackageState.DISABLED || stateAfter == PackageState.UNINSTALLED_OR_MISSING) {
                    return Result.success("Đã tắt $pkg")
                }
                res.exceptionOrNull()?.message?.let { lastErr = it }
            }

            // Fallback cuối cùng: nếu ROM khóa cứng không cho gỡ Joyose/daemon, khóa toàn bộ chạy nền & quyền của gói
            val restrictRes = ShizukuHelper.runShellCommand(
                "cmd appops set $pkg RUN_IN_BACKGROUND ignore; " +
                    "cmd appops set $pkg RUN_ANY_IN_BACKGROUND ignore; " +
                    "cmd appops set $pkg WAKE_LOCK ignore; " +
                    "am set-standby-bucket $pkg restricted; " +
                    "am force-stop $pkg"
            )
            return if (pkg == "com.xiaomi.joyose" && restrictRes.isSuccess) {
                Result.failure(
                    RuntimeException(
                        "HyperOS chặn gỡ trực tiếp $pkg; đã ép đóng băng chạy nền (force-stop + restricted). " +
                            "Chi tiết: $lastErr"
                    )
                )
            } else {
                Result.failure(RuntimeException(lastErr))
            }
        }
    }

    fun setJoyoseDisabled(disable: Boolean): Result<String> =
        setPackageEnabled("com.xiaomi.joyose", enabled = !disable)

    fun setFhdPlusMode(
        enable: Boolean,
        targetSize: String = "1080x2400",
        targetDensity: Int = 425,
        requirePeridot: Boolean = false
    ): Result<String> {
        if (enable && requirePeridot && !isRedmiTurbo3()) {
            return Result.failure(
                UnsupportedOperationException("Chế độ FHD+ ($targetSize / ${targetDensity}dpi) tối ưu riêng cho màn 20:9 Redmi Turbo 3")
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
            settings put system min_refresh_rate 120.0;
            settings put system peak_refresh_rate 120.0;
            settings put system user_refresh_rate 120;
            settings put secure miui_refresh_rate 120
            """.trimIndent()
        } else {
            """
            settings delete system min_refresh_rate;
            settings delete system peak_refresh_rate;
            settings put system user_refresh_rate 120;
            settings put secure miui_refresh_rate 120
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd)
    }

    fun setFastAnimations(enable: Boolean): Result<String> {
        val scale = if (enable) "0.5" else "1.0"
        val cmd = """
            settings put global window_animation_scale $scale &&
            settings put global transition_animation_scale $scale &&
            settings put global animator_duration_scale $scale
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd)
    }

    fun setVirtualRamDisabled(disable: Boolean): Result<String> {
        val v = if (disable) "0" else "1"
        val cmd = "setprop persist.miui.extm.enable $v; settings put global ram_expand_size_list 0"
        return ShizukuHelper.runShellCommand(cmd)
    }

    /**
     * Fix trễ thông báo toàn diện cho HyperOS China (Messenger, Zalo, FB, Telegram, Bank...):
     * 1. Đưa vào Doze Whitelist (không bị ngủ đông khi tắt màn hình)
     * 2. Mở toàn bộ AppOps chạy nền, đánh thức CPU, tự khởi chạy (MIUI AUTO_START = op 10008)
     * 3. Ép App Standby Bucket về 'active' (mức ưu tiên cao nhất)
     */
    fun whitelistNotificationApp(packageName: String): Result<String> {
        val pkg = packageName.trim()
        if (!ShizukuHelper.isValidPackageName(pkg)) {
            return Result.failure(IllegalArgumentException("Tên package không hợp lệ: $pkg"))
        }
        val cmd = """
            dumpsys deviceidle whitelist +$pkg >/dev/null 2>&1 || cmd deviceidle whitelist +$pkg >/dev/null 2>&1
            cmd appops set $pkg RUN_IN_BACKGROUND allow >/dev/null 2>&1
            cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1
            cmd appops set $pkg WAKE_LOCK allow >/dev/null 2>&1
            cmd appops set $pkg START_FOREGROUND allow >/dev/null 2>&1
            cmd appops set $pkg POST_NOTIFICATION allow >/dev/null 2>&1
            cmd appops set $pkg AUTO_START allow >/dev/null 2>&1 || cmd appops set $pkg 10008 allow >/dev/null 2>&1
            am set-standby-bucket $pkg active >/dev/null 2>&1 || cmd usagestats set-standby-bucket $pkg active >/dev/null 2>&1
            echo "OK:$pkg"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd)
    }

    fun whitelistMultipleApps(packages: List<String>): Result<Int> {
        val valid = packages.map { it.trim() }.filter { ShizukuHelper.isValidPackageName(it) }.distinct()
        if (valid.isEmpty()) return Result.success(0)

        var fixedCount = 0
        val errors = mutableListOf<String>()
        for (pkg in valid) {
            whitelistNotificationApp(pkg).fold(
                onSuccess = { fixedCount++ },
                onFailure = { errors += pkg }
            )
        }
        return if (fixedCount > 0 || errors.isEmpty()) {
            Result.success(fixedCount)
        } else {
            Result.failure(RuntimeException("Lỗi khi fix: ${errors.joinToString()}"))
        }
    }

    /**
     * Tối ưu biên dịch ART (speed-profile) & dọn cache rác giúp máy mượt, đỡ nóng sau khi cập nhật ROM/App.
     */
    fun runArtDexOptimization(): Result<String> {
        val cmd = "cmd package bg-dexopt-job"
        return ShizukuHelper.runShellCommand(cmd, timeoutSeconds = 120L)
    }

    /**
     * Tinh chỉnh mạng & pin HyperOS: tắt quét Wi-Fi/BLE ngầm liên tục và tắt gửi log chẩn đoán Xiaomi.
     */
    fun applyHyperOsBatteryNetworkTune(): Result<String> {
        val cmd = """
            settings put global wifi_scan_always_enabled 0;
            settings put global ble_scan_always_enabled 0;
            settings put secure upload_log_pref 0;
            settings put secure user_experience_enabled 0;
            echo "OK"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd)
    }
}
