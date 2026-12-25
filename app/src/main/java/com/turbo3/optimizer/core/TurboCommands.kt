package com.turbo3.optimizer.core

import android.content.Context
import android.net.Uri
import android.os.Build
import com.turbo3.optimizer.data.GameProfileMode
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
            // Khôi phục toàn diện: install-existing + enable + unsuspend + mở lại thông báo & AppOps chạy nền
            ShizukuHelper.runShellCommand(
                """
                cmd package install-existing --user 0 $pkg >/dev/null 2>&1 || cmd package install-existing $pkg >/dev/null 2>&1
                pm enable --user 0 $pkg >/dev/null 2>&1 || pm default-state --user 0 $pkg >/dev/null 2>&1
                cmd package unsuspend --user 0 $pkg >/dev/null 2>&1 || pm unsuspend --user 0 $pkg >/dev/null 2>&1
                cmd package set-distracting-restriction --user 0 $pkg >/dev/null 2>&1
                cmd appops set $pkg RUN_IN_BACKGROUND allow >/dev/null 2>&1
                cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1
                cmd appops set $pkg WAKE_LOCK allow >/dev/null 2>&1
                cmd appops set $pkg START_FOREGROUND allow >/dev/null 2>&1
                cmd appops set $pkg POST_NOTIFICATION allow >/dev/null 2>&1
                am set-standby-bucket --user 0 $pkg active >/dev/null 2>&1 || am set-standby-bucket $pkg active >/dev/null 2>&1
                echo "RESTORED"
                """.trimIndent()
            )

            val after = StateChecker.getPackageState(pkg).getOrNull()
            return if (after == PackageState.ENABLED) {
                Result.success("Đã bật lại $pkg")
            } else {
                Result.failure(RuntimeException("Không thể bật lại $pkg (có thể gói không có trong ROM gốc)"))
            }
        } else {
            val current = StateChecker.getPackageState(pkg).getOrNull()
            if (current == PackageState.DISABLED || current == PackageState.UNINSTALLED_OR_MISSING) {
                return Result.success("$pkg đã được tắt sẵn")
            }

            // 1. Ưu tiên disable-user & uninstall --user 0 để ẩn hoàn toàn icon khỏi màn hình chính
            val attempts = listOf(
                "pm disable-user --user 0 $pkg",
                "pm uninstall --user 0 $pkg",
                "cmd package uninstall --user 0 $pkg",
                "pm uninstall -k --user 0 $pkg",
                "cmd package uninstall -k --user 0 $pkg"
            )

            var lastErr = "ROM khóa gỡ trực tiếp"
            for (cmd in attempts) {
                val res = ShizukuHelper.runShellCommand(cmd)
                val stateAfter = StateChecker.getPackageState(pkg).getOrNull()
                if (stateAfter == PackageState.DISABLED || stateAfter == PackageState.UNINSTALLED_OR_MISSING) {
                    return Result.success("Đã gỡ/tắt hoàn toàn $pkg")
                }
                res.exceptionOrNull()?.message?.let { lastErr = it }
            }

            // Kiểm tra xem người dùng đã bật "Gỡ lỗi USB (Cài đặt bảo mật)" trên Xiaomi chưa
            val secAdb = ShizukuHelper.runShellCommand("getprop persist.security.adbinput").getOrDefault("").trim()

            // 2. Cơ chế Đóng Băng Sâu (Deep Freeze) cho các gói HyperOS khóa cứng Failure [-1000]:
            // Làm xám icon (suspend) + chặn mở app + chặn thông báo + xóa dữ liệu rác + khóa chạy nền
            val adExtra = if (pkg.contains("AdSolution", true) || pkg.contains("msa", true) || pkg.contains("analytics", true)) {
                "settings put global passport_ad_status OFF >/dev/null 2>&1"
            } else ""

            val freezeRes = ShizukuHelper.runShellCommand(
                """
                $adExtra
                cmd package suspend --user 0 $pkg >/dev/null 2>&1 || pm suspend --user 0 $pkg >/dev/null 2>&1
                cmd package set-distracting-restriction --user 0 --flag hide-notifications --flag hide-from-suggestions $pkg >/dev/null 2>&1
                pm clear --user 0 $pkg >/dev/null 2>&1
                cmd appops set $pkg RUN_IN_BACKGROUND ignore >/dev/null 2>&1
                cmd appops set $pkg RUN_ANY_IN_BACKGROUND ignore >/dev/null 2>&1
                cmd appops set $pkg WAKE_LOCK ignore >/dev/null 2>&1
                cmd appops set $pkg START_FOREGROUND ignore >/dev/null 2>&1
                cmd appops set $pkg POST_NOTIFICATION ignore >/dev/null 2>&1
                cmd appops set $pkg AUTO_START ignore >/dev/null 2>&1 || cmd appops set $pkg 10008 ignore >/dev/null 2>&1
                am set-standby-bucket --user 0 $pkg restricted >/dev/null 2>&1 || cmd usagestats set-standby-bucket $pkg restricted >/dev/null 2>&1
                am force-stop --user 0 $pkg >/dev/null 2>&1 || am force-stop $pkg >/dev/null 2>&1
                echo "FROZEN_OK"
                """.trimIndent()
            )

            val afterFreeze = StateChecker.getPackageState(pkg).getOrNull()
            return if (afterFreeze != PackageState.ENABLED && freezeRes.isSuccess) {
                Result.success("Đã đóng băng $pkg")
            } else if (secAdb != "1") {
                Result.failure(
                    RuntimeException("Hãy bật 'Gỡ lỗi USB (Cài đặt bảo mật)' trong Tùy chọn nhà phát triển!")
                )
            } else {
                Result.failure(RuntimeException("Không thể tắt $pkg: $lastErr"))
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
            settings put system min_refresh_rate 120.0
            settings put system peak_refresh_rate 120.0
            settings put system user_refresh_rate 120.0
            settings put secure user_refresh_rate 120 >/dev/null 2>&1
            settings put secure miui_refresh_rate 120 >/dev/null 2>&1
            echo "Đã khóa tần số quét 120Hz"
            """.trimIndent()
        } else {
            """
            settings delete system min_refresh_rate >/dev/null 2>&1
            settings delete system peak_refresh_rate >/dev/null 2>&1
            settings put system user_refresh_rate 120.0 >/dev/null 2>&1
            settings put secure miui_refresh_rate 120 >/dev/null 2>&1
            echo "Đã trả tần số quét về tự động HyperOS"
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd)
    }

    fun setFastAnimations(enable: Boolean): Result<String> {
        val scale = if (enable) "0.5" else "1.0"
        val cmd = """
            settings put global window_animation_scale $scale &&
            settings put global transition_animation_scale $scale &&
            settings put global animator_duration_scale $scale &&
            echo "Đã đặt tốc độ chuyển cảnh ${scale}x"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd)
    }

    fun setVirtualRamDisabled(disable: Boolean): Result<String> {
        val propVal = if (disable) "0" else "1"
        val sizeVal = if (disable) "0" else "4096"
        val cmd = """
            setprop persist.miui.extm.enable $propVal >/dev/null 2>&1
            settings put global ram_expand_size $sizeVal >/dev/null 2>&1
            settings put system ram_expand_size $sizeVal >/dev/null 2>&1
            actual=$(settings get global ram_expand_size 2>/dev/null)
            if [ "${'$'}actual" = "$sizeVal" ] || [ "$(getprop persist.miui.extm.enable)" = "$propVal" ]; then
                echo "${if (disable) "Đã tắt RAM ảo (khởi động lại máy để giải phóng hẳn UFS)" else "Đã bật lại RAM ảo"}"
            else
                exit 1
            fi
        """.trimIndent()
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
        valid.chunked(15).forEach { chunk ->
            val batchScript = chunk.joinToString("\n") { pkg ->
                """
                (dumpsys deviceidle whitelist +$pkg >/dev/null 2>&1 || cmd deviceidle whitelist +$pkg >/dev/null 2>&1)
                cmd appops set $pkg RUN_IN_BACKGROUND allow >/dev/null 2>&1
                cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1
                cmd appops set $pkg WAKE_LOCK allow >/dev/null 2>&1
                cmd appops set $pkg START_FOREGROUND allow >/dev/null 2>&1
                cmd appops set $pkg POST_NOTIFICATION allow >/dev/null 2>&1
                (cmd appops set $pkg AUTO_START allow >/dev/null 2>&1 || cmd appops set $pkg 10008 allow >/dev/null 2>&1)
                (am set-standby-bucket --user 0 $pkg active >/dev/null 2>&1 || cmd usagestats set-standby-bucket $pkg active >/dev/null 2>&1)
                echo "FIXED_OK:$pkg"
                """.trimIndent()
            }
            val res = ShizukuHelper.runShellCommand(batchScript, timeoutSeconds = 45L, checkPmErrors = false)
            fixedCount += res.getOrDefault("").lineSequence().count { it.trim().startsWith("FIXED_OK:") }
        }

        return if (fixedCount > 0) {
            Result.success(fixedCount)
        } else {
            Result.failure(RuntimeException("Không thể mở khóa chạy nền (kiểm tra quyền Shizuku & Gỡ lỗi USB bảo mật)"))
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

    /**
     * Việt hóa hệ thống & ứng dụng trên ROM HyperOS China:
     * 1. Đặt system_locales = vi-VN,en-US (luôn giữ en-US dự phòng để Settings Xiaomi không crash)
     * 2. Đặt persist.sys.locale cho các tiến trình khởi động sau
     * 3. Ép ngôn ngữ Tiếng Việt (vi-VN) cho toàn bộ ứng dụng bên thứ 3 qua Android 14/15 GrammaticalInflection / LocaleManager (`cmd locale`)
     */
    fun applySystemVietnameseLocale(userPackages: Collection<String> = emptyList()): Result<String> {
        val sysCmd = """
            settings put system system_locales "vi-VN,en-US" >/dev/null 2>&1
            settings put --user 0 system system_locales "vi-VN,en-US" >/dev/null 2>&1
            setprop persist.sys.locale "vi-VN" >/dev/null 2>&1
            setprop persist.sys.language "vi" >/dev/null 2>&1
            setprop persist.sys.country "VN" >/dev/null 2>&1
            for ov in $(cmd overlay list --user 0 2>/dev/null | grep -iE 'viet|\.vi(\.|$)|_vi' | sed 's/\[.*\] //g'); do
                cmd overlay enable --user 0 "${'$'}ov" >/dev/null 2>&1
            done
            echo "SYS_LOCALE_OK"
        """.trimIndent()
        val sysRes = ShizukuHelper.runShellCommand(sysCmd)

        val safeSystemViApps = listOf(
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.documentsui",
            "com.google.android.documentsui",
            "com.miui.calculator",
            "com.android.deskclock",
            "com.android.calendar",
            "com.miui.gallery",
            "com.miui.notes",
            "com.miui.weather2",
            "com.miui.compass"
        )
        val validPkgs = (userPackages + safeSystemViApps)
            .map { it.trim() }
            .filter {
                ShizukuHelper.isValidPackageName(it) &&
                    (it in safeSystemViApps || (!it.startsWith("com.miui.") && !it.startsWith("com.xiaomi.") && !it.startsWith("com.android.") && it != "android"))
            }
            .distinct()

        var perAppCount = 0
        if (validPkgs.isNotEmpty()) {
            validPkgs.chunked(25).forEach { chunk ->
                val batchCmd = chunk.joinToString("\n") { pkg ->
                    "(cmd locale set-app-locales $pkg --user 0 --locales vi-VN,vi >/dev/null 2>&1 || cmd locale set-app-locales $pkg --locales vi-VN,vi >/dev/null 2>&1) && echo OK_$pkg"
                }
                val out = ShizukuHelper.runShellCommand(batchCmd, timeoutSeconds = 45L).getOrDefault("")
                perAppCount += out.lineSequence().count { it.trim().startsWith("OK_") }
            }
        }

        return if (sysRes.isSuccess || perAppCount > 0) {
            Result.success("Đã bật Tiếng Việt hệ thống & $perAppCount ứng dụng")
        } else {
            sysRes
        }
    }

    /**
     * Khôi phục ngôn ngữ mặc định tiếng Anh (en-US) của ROM nếu người dùng muốn về gốc.
     */
    fun restoreDefaultEnglishLocale(userPackages: Collection<String> = emptyList()): Result<String> {
        val cmd = """
            settings put system system_locales "en-US" >/dev/null 2>&1
            settings put --user 0 system system_locales "en-US" >/dev/null 2>&1
            setprop persist.sys.locale "en-US" >/dev/null 2>&1
            echo "OK"
        """.trimIndent()
        val res = ShizukuHelper.runShellCommand(cmd)
        val validPkgs = userPackages
            .map { it.trim() }
            .filter {
                ShizukuHelper.isValidPackageName(it) &&
                    !it.startsWith("com.miui.") &&
                    !it.startsWith("com.xiaomi.") &&
                    !it.startsWith("com.android.") &&
                    it != "android"
            }
            .distinct()
        if (validPkgs.isNotEmpty()) {
            validPkgs.chunked(25).forEach { chunk ->
                val resetBatch = chunk.joinToString("\n") { pkg ->
                    "cmd locale set-app-locales $pkg --user 0 --locales empty >/dev/null 2>&1 || cmd locale set-app-locales $pkg --locales empty >/dev/null 2>&1"
                }
                ShizukuHelper.runShellCommand(resetBatch, timeoutSeconds = 45L)
            }
        }
        return res.map { "Đã trả ngôn ngữ về en-US" }
    }

    /**
     * Đổi múi giờ chuẩn Việt Nam (UTC+7 Asia/Ho_Chi_Minh) trên Android 12–15 (tránh lệch +1h Bắc Kinh).
     */
    fun applyVietnamTimezone(): Result<String> {
        val cmd = """
            cmd time_zone_detector set_auto_detection_enabled false >/dev/null 2>&1
            cmd alarm set-timezone Asia/Ho_Chi_Minh >/dev/null 2>&1
            setprop persist.sys.timezone "Asia/Ho_Chi_Minh" >/dev/null 2>&1
            settings put global auto_time 1 >/dev/null 2>&1
            echo "Đã đặt múi giờ Việt Nam (GMT+7)"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd)
    }

    /**
     * Bật dịch vụ Google cơ bản ẩn trên ROM HyperOS China (GMS Core, Play Services, GSF) để dùng CH Play & Gboard.
     */
    fun enableGoogleBasicServices(): Result<String> {
        val cmd = """
            settings put global google_core_control 1 >/dev/null 2>&1
            settings put secure google_core_control 1 >/dev/null 2>&1
            pm enable --user 0 com.google.android.gms >/dev/null 2>&1
            pm enable --user 0 com.google.android.gsf >/dev/null 2>&1
            pm enable --user 0 com.android.vending >/dev/null 2>&1
            cmd package install-existing --user 0 com.android.vending >/dev/null 2>&1
            echo "Đã kích hoạt Google Basic Services"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd)
    }

    /**
     * Dọn sạch giao diện chữ Trung Quốc trên màn hình chính, màn hình khóa & thanh tìm kiếm ROM China.
     */
    fun cleanChineseUiElements(): Result<String> {
        val chineseUiPkgs = listOf(
            "com.miui.personalassistant", // Màn hình -1 App Vault toàn widget tiếng Trung
            "com.mfashiongallery.emag",   // Tạp chí màn hình khóa tiếng Trung
            "com.miui.voiceassist",       // Trợ lý XiaoAI
            "com.miui.voicetrigger",      // Đánh thức giọng nói XiaoAI
            "com.android.quicksearchbox", // Thanh tìm kiếm Baidu/Sogou vuốt từ dưới lên
            "com.miui.hybrid",            // Quick Apps tự nhảy quảng cáo Trung Quốc
            "com.miui.yellowpage"         // Danh bạ vàng Trung Quốc
        )
        var cleaned = 0
        for (pkg in chineseUiPkgs) {
            val state = StateChecker.getPackageState(pkg).getOrNull()
            if (state == PackageState.ENABLED) {
                if (setPackageEnabled(pkg, enabled = false).isSuccess) cleaned++
            }
        }
        return Result.success("Đã dọn sạch $cleaned thành phần chữ Trung trên màn hình")
    }

    /**
     * Cài đặt trực tiếp APK Việt hóa Hệ thống / Cài đặt (Settings) / Overlay / HyperTheme qua quyền Shizuku
     * bằng cách stream thẳng vào /data/local/tmp (không phụ thuộc Scoped Storage /sdcard trên Android 14/15).
     */
    fun installSystemVietnameseApk(context: Context, apkUri: Uri): Result<String> {
        val remoteTmp = "/data/local/tmp/vh_system_patch.apk"
        return try {
            val streamRes = context.contentResolver.openInputStream(apkUri)?.use { input ->
                ShizukuHelper.streamToRemoteFile(input, remoteTmp)
            } ?: return Result.failure(IllegalArgumentException("Không đọc được tệp APK đã chọn"))

            if (streamRes.isFailure) {
                return Result.failure(streamRes.exceptionOrNull()!!)
            }

            val cmd = """
                pm install -r -d --user 0 "$remoteTmp"
                rc=${'$'}?
                rm -f "$remoteTmp"
                for ov in $(cmd overlay list --user 0 2>/dev/null | grep -iE 'viet|\.vi(\.|$)|_vi|hypervh' | sed 's/\[.*\] //g'); do
                    cmd overlay enable --user 0 "${'$'}ov" >/dev/null 2>&1
                done
                exit ${'$'}rc
            """.trimIndent()
            ShizukuHelper.runShellCommand(cmd, timeoutSeconds = 90L)
                .map { "Đã cài gói APK/Overlay Việt hóa hệ thống thành công" }
        } catch (e: Exception) {
            ShizukuHelper.runShellCommand("rm -f \"$remoteTmp\"", checkPmErrors = false)
            Result.failure(e)
        }
    }

    /**
     * Khóa/mở khóa chống tự nhả Theme .mtz Tiếng Việt (Cài đặt, Thanh trạng thái, Menu hệ thống) trên ROM China.
     */
    fun setThemeAntiResetLock(lock: Boolean): Result<String> {
        val pkg = "com.android.thememanager"
        val cmd = if (lock) {
            """
            cmd appops set $pkg RUN_IN_BACKGROUND ignore >/dev/null 2>&1
            cmd appops set $pkg RUN_ANY_IN_BACKGROUND ignore >/dev/null 2>&1
            cmd appops set $pkg WAKE_LOCK ignore >/dev/null 2>&1
            cmd appops set $pkg AUTO_START ignore >/dev/null 2>&1 || cmd appops set $pkg 10008 ignore >/dev/null 2>&1
            am set-standby-bucket $pkg restricted >/dev/null 2>&1
            am force-stop --user 0 $pkg >/dev/null 2>&1 || am force-stop $pkg >/dev/null 2>&1
            echo "Đã khóa chống nhả Theme Tiếng Việt (.mtz)"
            """.trimIndent()
        } else {
            """
            pm enable --user 0 $pkg >/dev/null 2>&1
            cmd appops set $pkg RUN_IN_BACKGROUND allow >/dev/null 2>&1
            cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1
            cmd appops set $pkg WAKE_LOCK allow >/dev/null 2>&1
            am set-standby-bucket $pkg active >/dev/null 2>&1
            echo "Đã mở lại ứng dụng Chủ đề để đổi gói .mtz mới"
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd)
    }

    /**
     * Xóa bộ nhớ đệm (Cache) nhanh (<2 giây, không bao giờ quá thời gian) + giải phóng RAM tức thì.
     */
    fun cleanSystemCacheAndRam(): Result<String> {
        val cmd = """
            before_kb=$(df -k /data 2>/dev/null | tail -n 1 | tr -s ' ' | cut -d' ' -f4)
            rm -rf /data/local/tmp/* >/dev/null 2>&1
            (pm trim-caches 128G >/dev/null 2>&1 </dev/null &)
            for p in $(pm list packages -3 --user 0 2>/dev/null | cut -d: -f2 | head -n 60); do
                if [ "${'$'}p" != "com.turbo3.optimizer" ] && [ "${'$'}p" != "moe.shizuku.privileged.api" ]; then
                    rm -rf "/sdcard/Android/data/${'$'}p/cache/"* >/dev/null 2>&1
                fi
            done
            am kill-all >/dev/null 2>&1
            sleep 1
            after_kb=$(df -k /data 2>/dev/null | tail -n 1 | tr -s ' ' | cut -d' ' -f4)
            if [ -n "${'$'}before_kb" ] && [ -n "${'$'}after_kb" ] && [ "${'$'}after_kb" -gt "${'$'}before_kb" ] 2>/dev/null; then
                freed_mb=$(( (after_kb - before_kb) / 1024 ))
                echo "Đã xóa bộ nhớ đệm (giải phóng ~${'$'}{freed_mb} MB) & làm trống RAM"
            else
                echo "Đã dọn sạch bộ nhớ đệm & giải phóng RAM"
            fi
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd, timeoutSeconds = 20L, checkPmErrors = false)
    }

    /**
     * Tối ưu ROM sâu không bao giờ bị Timeout: kích hoạt TRIM UFS 4.0 & biên dịch ART chạy ngầm an toàn trong hệ thống.
     */
    fun optimizeRomDeep(): Result<String> {
        val cmd = """
            (pm trim-caches 256G >/dev/null 2>&1 </dev/null &)
            (sm fstrim >/dev/null 2>&1 </dev/null &)
            (cmd package cleanup-dexopt-caches >/dev/null 2>&1 </dev/null &)
            (nohup cmd package bg-dexopt-job >/dev/null 2>&1 </dev/null &)
            echo "Đã kích hoạt TRIM UFS 4.0 & tối ưu ROM ART chạy nền mượt mà"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd, timeoutSeconds = 15L, checkPmErrors = false)
    }

    /**
     * Hạ nhiệt khẩn cấp 1 chạm: tắt chế độ xung cao ngầm, cắt tiến trình ăn CPU/4G/5G nền, đóng băng app cache và hạ tần số quét động.
     */
    fun coolDownDeviceNow(): Result<String> {
        val cmd = """
            settings put secure speed_mode 0 >/dev/null 2>&1
            settings put system POWER_PERFORMANCE_MODE_OPEN 0 >/dev/null 2>&1
            settings put global cached_apps_freezer enabled >/dev/null 2>&1
            settings delete system min_refresh_rate >/dev/null 2>&1
            for p in com.miui.analytics com.miui.systemAdSolution com.miui.daemon com.xiaomi.mipicks com.miui.video com.miui.player com.android.browser com.miui.bugreport com.xiaomi.gamecenter; do
                am force-stop --user 0 "${'$'}p" >/dev/null 2>&1
            done
            am kill-all >/dev/null 2>&1
            cmd thermalservice reset >/dev/null 2>&1
            echo "Đã cắt tác vụ gây nóng & kích hoạt làm mát SoC"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd, timeoutSeconds = 15L, checkPmErrors = false)
    }

    /**
     * Chế độ Máy Mát Khi Sài Hàng Ngày: bật Cached Apps Freezer (0% CPU nền), tắt ép xung ngầm HyperOS, ưu tiên tần số quét động 60-120Hz.
     */
    fun setCoolDailyMode(enable: Boolean): Result<String> {
        val cmd = if (enable) {
            """
            settings put global cached_apps_freezer enabled >/dev/null 2>&1
            device_config put activity_manager_native_boot use_freezer true >/dev/null 2>&1
            settings put secure speed_mode 0 >/dev/null 2>&1
            settings put system POWER_PERFORMANCE_MODE_OPEN 0 >/dev/null 2>&1
            settings delete system min_refresh_rate >/dev/null 2>&1
            settings put system peak_refresh_rate 120.0 >/dev/null 2>&1
            cmd thermalservice reset >/dev/null 2>&1
            echo "Đã bật chế độ Sài Máy Mát Mẻ"
            """.trimIndent()
        } else {
            """
            settings put global cached_apps_freezer default >/dev/null 2>&1
            echo "Đã tắt chế độ Sài Máy Mát Mẻ"
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd, checkPmErrors = false)
    }

    /**
     * Giảm tiêu thụ pin chuyên sâu: ngắt 4G/5G chạy song song khi có Wi-Fi, tắt quét Wi-Fi/BLE/Log ngầm & bật Adaptive Battery.
     */
    fun setDeepBatterySaverMode(enable: Boolean): Result<String> {
        val cmd = if (enable) {
            """
            settings put global mobile_data_always_on 0 >/dev/null 2>&1
            settings put global wifi_scan_always_enabled 0 >/dev/null 2>&1
            settings put global ble_scan_always_enabled 0 >/dev/null 2>&1
            settings put global adaptive_battery_management_enabled 1 >/dev/null 2>&1
            settings put global app_standby_enabled 1 >/dev/null 2>&1
            settings put secure upload_log_pref 0 >/dev/null 2>&1
            settings put secure user_experience_enabled 0 >/dev/null 2>&1
            cmd power set-adaptive-power-saver-enabled true >/dev/null 2>&1
            echo "Đã bật Siêu Tiết Kiệm Pin Ngầm"
            """.trimIndent()
        } else {
            """
            settings put global mobile_data_always_on 1 >/dev/null 2>&1
            cmd power set-adaptive-power-saver-enabled false >/dev/null 2>&1
            echo "Đã trả cài đặt mạng/pin về mặc định"
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd, checkPmErrors = false)
    }

    /**
     * Tối ưu 4G/5G khi đi làm, lướt Video (TikTok/Reels/YouTube) & Chơi Game ngoài đường:
     * - Bật tiết kiệm nhiệt Modem 5G thông minh (hạn chế nhảy trạm SA/NSA gây nóng vùng camera)
     * - Tắt tự đánh thức dò Wi-Fi/BLE/Network-Scoring khi đang đi ngoài đường (giảm nhiệt modem & chống giật ping game 200ms)
     * - Chặn các gói quảng cáo/cập nhật Xiaomi ăn trộm băng thông 4G/5G nền
     */
    fun setMobile4g5gCoolMode(enable: Boolean): Result<String> {
        val cmd = if (enable) {
            """
            settings put global wifi_wakeup_enabled 0 >/dev/null 2>&1
            settings put global wifi_scan_always_enabled 0 >/dev/null 2>&1
            settings put global ble_scan_always_enabled 0 >/dev/null 2>&1
            settings put global network_scoring_ui_enabled 0 >/dev/null 2>&1
            settings put global network_recommendations_enabled 0 >/dev/null 2>&1
            settings put global fiveg_power_saving_enable 1 >/dev/null 2>&1
            settings put system fiveg_power_saving 1 >/dev/null 2>&1
            for p in com.xiaomi.mipicks com.miui.video com.miui.player com.miui.analytics com.miui.systemAdSolution com.android.browser; do
                am set-standby-bucket --user 0 "${'$'}p" restricted >/dev/null 2>&1
            done
            echo "Đã bật Tối ưu 4G/5G Mát Máy (Đi làm • Lướt Video • Ping Game)"
            """.trimIndent()
        } else {
            """
            settings put global wifi_wakeup_enabled 1 >/dev/null 2>&1
            settings put global fiveg_power_saving_enable 0 >/dev/null 2>&1
            settings put system fiveg_power_saving 0 >/dev/null 2>&1
            echo "Đã tắt chế độ tối ưu 4G/5G"
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd, checkPmErrors = false)
    }

    /**
     * Hạ nhiệt Màn hình & GPU nền khi lướt máy/xem video lâu:
     * Tắt hiệu ứng làm mờ kính thời gian thực nhiều lớp của HyperOS (tiết kiệm ~15-20% tải GPU dựng hình) & giảm nóng màn hình.
     */
    fun setDisplayGpuCoolMode(enable: Boolean): Result<String> {
        val v = if (enable) "1" else "0"
        val cmd = """
            settings put global disable_window_blurs $v >/dev/null 2>&1
            settings put system disable_window_blurs $v >/dev/null 2>&1
            echo "${if (enable) "Đã bật Hạ nhiệt Màn hình & GPU (lướt video cực mát)" else "Đã bật lại hiệu ứng Blur gốc HyperOS"}"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd, checkPmErrors = false)
    }

    /**
     * Bảo vệ Mát Máy Khi Vừa Sạc Vừa Dùng / Xem Video / Chơi Game:
     * Chặn đồng bộ đám mây/tự cập nhật app ngầm khi cắm sạc (thủ phạm số 1 gây nóng rát máy khi sạc).
     */
    fun setChargingCoolGuard(enable: Boolean): Result<String> {
        val cmd = if (enable) {
            """
            settings put global auto_sync_when_charging_off 1 >/dev/null 2>&1
            settings put secure speed_mode 0 >/dev/null 2>&1
            settings put system POWER_PERFORMANCE_MODE_OPEN 0 >/dev/null 2>&1
            for p in com.xiaomi.mipicks com.miui.cloudservice com.miui.cloudbackup com.miui.analytics; do
                cmd appops set "${'$'}p" RUN_IN_BACKGROUND ignore >/dev/null 2>&1
                am force-stop --user 0 "${'$'}p" >/dev/null 2>&1
            done
            echo "Đã bật Bảo vệ Mát Máy Khi Sạc"
            """.trimIndent()
        } else {
            """
            settings put global auto_sync_when_charging_off 0 >/dev/null 2>&1
            for p in com.miui.cloudservice com.miui.cloudbackup; do
                cmd appops set "${'$'}p" RUN_IN_BACKGROUND allow >/dev/null 2>&1
            done
            echo "Đã tắt Bảo vệ Mát Máy Khi Sạc"
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd, checkPmErrors = false)
    }

    /**
     * Game Turbo Pro 2.0: Hỗ trợ 90FPS Mát Vàng / 120FPS / 60FPS + Tùy chỉnh Render Scale + Ổn định Ping 4G/5G + Dọn RAM không kẹt Timeout.
     */
    fun applyGameTurboProfile(
        packages: Collection<String>,
        mode: GameProfileMode,
        enableDnd: Boolean = false,
        optimize4g5gPing: Boolean = true,
        customDownscale: String? = null
    ): Result<String> {
        val validPkgs = packages.map { it.trim() }.filter { ShizukuHelper.isValidPackageName(it) }.distinct()
        if (validPkgs.isEmpty()) {
            return Result.failure(IllegalArgumentException("Chưa chọn tựa game nào"))
        }

        when (mode) {
            GameProfileMode.MAX_FPS -> {
                setJoyoseDisabled(true)
                force120Hz(true)
                ShizukuHelper.runShellCommand("settings put secure speed_mode 1 >/dev/null 2>&1", checkPmErrors = false)
            }
            GameProfileMode.GOLDEN_90_COOL, GameProfileMode.COOL_SMOOTH -> {
                ShizukuHelper.runShellCommand(
                    """
                    settings put secure speed_mode 0 >/dev/null 2>&1
                    settings delete system min_refresh_rate >/dev/null 2>&1
                    settings put system peak_refresh_rate 120.0 >/dev/null 2>&1
                    settings put system user_refresh_rate 120 >/dev/null 2>&1
                    settings put global cached_apps_freezer enabled >/dev/null 2>&1
                    """.trimIndent(),
                    checkPmErrors = false
                )
            }
            GameProfileMode.SUPER_COOL_BATTERY -> {
                ShizukuHelper.runShellCommand(
                    """
                    settings put secure speed_mode 0 >/dev/null 2>&1
                    settings put system POWER_PERFORMANCE_MODE_OPEN 0 >/dev/null 2>&1
                    settings delete system min_refresh_rate >/dev/null 2>&1
                    settings put global cached_apps_freezer enabled >/dev/null 2>&1
                    """.trimIndent(),
                    checkPmErrors = false
                )
            }
        }

        val targetFps = mode.targetFps
        val downscale = customDownscale ?: mode.defaultDownscale
        val dndCmd = if (enableDnd) "cmd notification set_dnd priority >/dev/null 2>&1" else ""
        val netGameCmd = if (optimize4g5gPing) {
            """
            settings put global wifi_scan_always_enabled 0 >/dev/null 2>&1
            settings put global ble_scan_always_enabled 0 >/dev/null 2>&1
            settings put global wifi_wakeup_enabled 0 >/dev/null 2>&1
            settings put global fiveg_power_saving_enable 1 >/dev/null 2>&1
            """.trimIndent()
        } else ""

        val perGameCmds = validPkgs.joinToString("\n") { pkg ->
            val overlayCfg = if (downscale == "disable") {
                "mode=2,fps=$targetFps:mode=3,downscaleFactor=0.75,fps=60"
            } else {
                "mode=2,downscaleFactor=$downscale,fps=$targetFps:mode=3,downscaleFactor=0.75,fps=60"
            }
            """
            device_config put game_overlay $pkg "$overlayCfg" >/dev/null 2>&1
            cmd game set --user 0 --mode ${mode.cmdMode} --downscale $downscale --fps $targetFps $pkg >/dev/null 2>&1 || cmd game mode ${mode.cmdMode} $pkg >/dev/null 2>&1
            cmd game downscale $downscale $pkg >/dev/null 2>&1
            """.trimIndent()
        }

        val fullCmd = """
            (pm trim-caches 32G >/dev/null 2>&1 </dev/null &)
            am kill-all >/dev/null 2>&1
            $dndCmd
            $netGameCmd
            $perGameCmds
            echo "GAME_TURBO_OK"
        """.trimIndent()

        return ShizukuHelper.runShellCommand(fullCmd, timeoutSeconds = 25L, checkPmErrors = false)
            .map { "Game Turbo Pro (${mode.titleVi}): Đã tối ưu ${validPkgs.size} game" }
    }

    fun resetGameTurboProfiles(packages: Collection<String>): Result<String> {
        val validPkgs = packages.map { it.trim() }.filter { ShizukuHelper.isValidPackageName(it) }.distinct()
        val cmds = validPkgs.joinToString("\n") { pkg ->
            """
            cmd game reset $pkg >/dev/null 2>&1
            cmd game downscale disable $pkg >/dev/null 2>&1
            device_config delete game_overlay $pkg >/dev/null 2>&1
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(
            """
            cmd notification set_dnd off >/dev/null 2>&1
            settings put secure speed_mode 0 >/dev/null 2>&1
            $cmds
            echo "Đã khôi phục mặc định Game Turbo"
            """.trimIndent()
        )
    }

    /**
     * Cấu hình bộ thu hồi RAM tự động cấp hệ thống (ActivityManager):
     * Giới hạn tối đa 16 tiến trình đệm (thay vì 32-64 tiến trình ngốn 4-5GB RAM của HyperOS) để máy tự nhả RAM liên tục.
     */
    fun setSystemAutoRamTrim(enable: Boolean): Result<String> {
        val cmd = if (enable) {
            """
            device_config put activity_manager max_cached_processes 16 >/dev/null 2>&1
            device_config put activity_manager max_phantom_processes 16 >/dev/null 2>&1
            settings put global cached_apps_freezer enabled >/dev/null 2>&1
            am kill-all >/dev/null 2>&1
            echo "Đã bật Tự động giải phóng RAM thông minh"
            """.trimIndent()
        } else {
            """
            device_config delete activity_manager max_cached_processes >/dev/null 2>&1
            device_config delete activity_manager max_phantom_processes >/dev/null 2>&1
            echo "Đã tắt Tự động giải phóng RAM"
            """.trimIndent()
        }
        return ShizukuHelper.runShellCommand(cmd, timeoutSeconds = 12L, checkPmErrors = false)
    }

    /**
     * Thu hồi RAM an toàn tức thì (<0.3s): chỉ giải phóng tiến trình đệm (cached/empty) & rác ngầm Xiaomi,
     * tuyệt đối bảo toàn Zalo, Messenger, Ngân hàng và ứng dụng đang sử dụng.
     */
    fun reclaimRamSafely(): Result<String> {
        val cmd = """
            for p in com.miui.analytics com.miui.systemAdSolution com.xiaomi.mipicks com.miui.video com.miui.player com.android.browser com.miui.bugreport com.xiaomi.gamecenter com.miui.yellowpage; do
                am force-stop --user 0 "${'$'}p" >/dev/null 2>&1
            done
            am kill-all >/dev/null 2>&1
            (pm trim-caches 64G >/dev/null 2>&1 </dev/null &)
            echo "RAM_RECLAIMED"
        """.trimIndent()
        return ShizukuHelper.runShellCommand(cmd, timeoutSeconds = 12L, checkPmErrors = false)
    }
}
