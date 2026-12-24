package com.turbo3.optimizer.data

import com.turbo3.optimizer.core.ShizukuHelper

enum class PackageState {
    ENABLED,
    DISABLED,
    SUSPENDED_OR_RESTRICTED,
    UNINSTALLED_OR_MISSING
}

data class DeviceTweakState(
    val isJoyoseDisabled: Boolean,
    val joyoseModeLabel: String,
    val wmSizeRaw: String,
    val isFhdPlusActive: Boolean,
    val minRefreshRate: Float?,
    val userRefreshRate: Float?,
    val isForce120HzActive: Boolean,
    val isFastAnimationActive: Boolean,
    val isVirtualRamDisabled: Boolean,
    val systemLocales: String,
    val isVietnameseLocaleActive: Boolean,
    val timezone: String,
    val isVietnamTimezoneActive: Boolean,
    val hyperOsVersion: String,
    val isThemeAntiResetLocked: Boolean,
    val isUsbSecurityEnabled: Boolean,
    val isCoolDailyModeActive: Boolean,
    val isDeepBatterySaverActive: Boolean,
    val whitelistedPackages: Set<String>,
    val installedUserAndSystemPackages: Set<String>,
    val disabledPackages: Set<String>,
    val frozenPackages: Set<String>
)

object StateChecker {

    fun checkState(targetFhdSize: String = "1080x2400"): Result<DeviceTweakState> {
        val installedRes = ShizukuHelper.runShellCommand("pm list packages --user 0", checkPmErrors = false)
        if (installedRes.isFailure) {
            return Result.failure(installedRes.exceptionOrNull()!!)
        }
        val disabledRes = ShizukuHelper.runShellCommand("pm list packages --user 0 -d", checkPmErrors = false)
        val installedSet = parsePackageLines(installedRes.getOrDefault(""))
        val disabledSet = parsePackageLines(disabledRes.getOrDefault(""))

        // Chỉ kiểm tra đóng băng cho các gói thực sự đang có trên máy và chưa nằm trong disabledSet -> nhanh hơn ~10 lần
        val bloatCheckPkgs = BloatwareList.items
            .filter {
                it.safetyLevel != SafetyLevel.DO_NOT_TOUCH &&
                    installedSet.contains(it.packageName) &&
                    !disabledSet.contains(it.packageName)
            }
            .joinToString(" ") { it.packageName }

        val propsResult = ShizukuHelper.runShellCommand(
            """
            echo "WM_SIZE=$(wm size 2>/dev/null | tr '\n' '|')"
            echo "MIN=$(settings get system min_refresh_rate)"
            echo "PEAK=$(settings get system peak_refresh_rate)"
            echo "USER=$(settings get system user_refresh_rate)"
            echo "ANIM=$(settings get global animator_duration_scale)"
            echo "EXTM=$(getprop persist.miui.extm.enable)"
            echo "RAM_EXP=$(settings get global ram_expand_size)"
            echo "LOC=$(settings get system system_locales)"
            echo "PLOC=$(getprop persist.sys.locale)"
            echo "TZ=$(getprop persist.sys.timezone)"
            echo "OSVER=$(getprop ro.mi.os.version.name)"
            echo "SEC_ADB=$(getprop persist.security.adbinput)"
            echo "FREEZER=$(settings get global cached_apps_freezer)"
            echo "SPEED=$(settings get secure speed_mode)"
            echo "MOB_ON=$(settings get global mobile_data_always_on)"
            echo "WIFI_SC=$(settings get global wifi_scan_always_enabled)"
            echo "THM_OPS=$(cmd appops get com.android.thememanager RUN_ANY_IN_BACKGROUND 2>/dev/null)"
            echo "J_APPOPS=$(cmd appops get com.xiaomi.joyose RUN_ANY_IN_BACKGROUND 2>/dev/null)"
            echo "J_SUSP=$(dumpsys package com.xiaomi.joyose 2>/dev/null | grep -i 'suspended=' | head -n 1)"
            for p in $bloatCheckPkgs; do
                ops=$(cmd appops get "${'$'}p" RUN_ANY_IN_BACKGROUND 2>/dev/null)
                bkt=$(am get-standby-bucket --user 0 "${'$'}p" 2>/dev/null)
                if echo "${'$'}ops" | grep -qiE 'ignore|deny' || [ "${'$'}bkt" = "45" ] || [ "${'$'}bkt" = "50" ]; then
                    echo "FROZEN_PKG=${'$'}p"
                fi
            done
            echo "SYNC_DONE=1"
            """.trimIndent(),
            checkPmErrors = false
        )
        val whitelistRes = ShizukuHelper.runShellCommand("dumpsys deviceidle whitelist", checkPmErrors = false)

        val propsOut = propsResult.getOrDefault("")
        val frozenSet = propsOut.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("FROZEN_PKG=") }
            .map { it.removePrefix("FROZEN_PKG=").trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val kv = propsOut
            .lineSequence()
            .filter { !it.trim().startsWith("FROZEN_PKG=") }
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim() else null
            }
            .toMap()

        val jAppOps = kv["J_APPOPS"].orEmpty()
        val jSusp = kv["J_SUSP"].orEmpty()
        val isJoyoseRestricted = frozenSet.contains("com.xiaomi.joyose") ||
            jAppOps.contains("ignore", ignoreCase = true) ||
            jAppOps.contains("deny", ignoreCase = true) ||
            jSusp.contains("suspended=true", ignoreCase = true)

        val joyoseUninstalled = !installedSet.contains("com.xiaomi.joyose")
        val joyoseDisabledPkg = disabledSet.contains("com.xiaomi.joyose")
        val isJoyoseDisabled = joyoseDisabledPkg || joyoseUninstalled || isJoyoseRestricted
        val joyoseModeLabel = when {
            joyoseUninstalled -> "Đã gỡ khỏi User 0"
            joyoseDisabledPkg -> "Đã vô hiệu hóa (Disabled)"
            isJoyoseRestricted -> "Đã đóng băng chạy nền (HyperOS khóa gỡ)"
            else -> "Đang hoạt động"
        }

        val wmSizeOut = kv["WM_SIZE"].orEmpty().replace('|', '\n').trim()
        val activeSize = parseOverrideOrPhysicalSize(wmSizeOut)
        val isFhdPlusActive = activeSize == targetFhdSize

        val minRate = kv["MIN"]?.toFloatOrNull()
        val userRate = kv["USER"]?.toFloatOrNull()
        val animScale = kv["ANIM"]?.toFloatOrNull()
        val extmProp = kv["EXTM"].orEmpty().trim()
        val ramExp = kv["RAM_EXP"].orEmpty().trim()
        val rawLoc = kv["LOC"].orEmpty().takeIf { it != "null" && it.isNotBlank() }
            ?: kv["PLOC"].orEmpty()
        val rawTz = kv["TZ"].orEmpty()

        val isForce120HzActive = (minRate != null && minRate >= 119f) &&
            (userRate == null || userRate >= 119f)
        val isFastAnimationActive = animScale != null && animScale <= 0.6f
        val isVirtualRamDisabled = extmProp == "0" || ramExp == "0"
        val isVietnameseLocaleActive = rawLoc.contains("vi", ignoreCase = true)
        val isVietnamTimezoneActive = rawTz.equals("Asia/Ho_Chi_Minh", ignoreCase = true) ||
            rawTz.equals("Asia/Saigon", ignoreCase = true)
        val hyperOsVer = kv["OSVER"].orEmpty().ifBlank { "HyperOS China" }
        val thmOps = kv["THM_OPS"].orEmpty()
        val isThemeLocked = thmOps.contains("ignore", ignoreCase = true) ||
            thmOps.contains("deny", ignoreCase = true) ||
            disabledSet.contains("com.android.thememanager")
        val isUsbSecOn = kv["SEC_ADB"]?.trim() == "1"
        val isCoolDaily = kv["FREEZER"]?.trim().equals("enabled", ignoreCase = true) &&
            kv["SPEED"]?.trim() != "1"
        val isDeepBattery = kv["MOB_ON"]?.trim() == "0" && kv["WIFI_SC"]?.trim() == "0"

        val whitelistedSet = parseWhitelistOutput(whitelistRes.getOrDefault(""))

        return Result.success(
            DeviceTweakState(
                isJoyoseDisabled = isJoyoseDisabled,
                joyoseModeLabel = joyoseModeLabel,
                wmSizeRaw = wmSizeOut,
                isFhdPlusActive = isFhdPlusActive,
                minRefreshRate = minRate,
                userRefreshRate = userRate,
                isForce120HzActive = isForce120HzActive,
                isFastAnimationActive = isFastAnimationActive,
                isVirtualRamDisabled = isVirtualRamDisabled,
                systemLocales = rawLoc.ifBlank { "Mặc định ROM" },
                isVietnameseLocaleActive = isVietnameseLocaleActive,
                timezone = rawTz.ifBlank { "Mặc định" },
                isVietnamTimezoneActive = isVietnamTimezoneActive,
                hyperOsVersion = hyperOsVer,
                isThemeAntiResetLocked = isThemeLocked,
                isUsbSecurityEnabled = isUsbSecOn,
                isCoolDailyModeActive = isCoolDaily,
                isDeepBatterySaverActive = isDeepBattery,
                whitelistedPackages = whitelistedSet,
                installedUserAndSystemPackages = installedSet,
                disabledPackages = disabledSet,
                frozenPackages = frozenSet
            )
        )
    }

    fun getPackageState(packageName: String): Result<PackageState> {
        val pkg = packageName.trim()
        if (!ShizukuHelper.isValidPackageName(pkg)) {
            return Result.failure(IllegalArgumentException("Tên package không hợp lệ: $pkg"))
        }

        val disabledResult = ShizukuHelper.runShellCommand("pm list packages --user 0 -d $pkg", checkPmErrors = false)
        if (disabledResult.isFailure) return Result.failure(disabledResult.exceptionOrNull()!!)

        if (hasExactPackage(disabledResult.getOrDefault(""), pkg)) {
            return Result.success(PackageState.DISABLED)
        }

        val installedResult = ShizukuHelper.runShellCommand("pm list packages --user 0 $pkg", checkPmErrors = false)
        if (installedResult.isFailure) return Result.failure(installedResult.exceptionOrNull()!!)

        if (!hasExactPackage(installedResult.getOrDefault(""), pkg)) {
            return Result.success(PackageState.UNINSTALLED_OR_MISSING)
        }

        val opsOut = ShizukuHelper.runShellCommand(
            "cmd appops get $pkg RUN_ANY_IN_BACKGROUND 2>/dev/null; " +
                "am get-standby-bucket --user 0 $pkg 2>/dev/null; " +
                "dumpsys package $pkg 2>/dev/null | grep -i 'suspended=' | head -n 1",
            checkPmErrors = false
        ).getOrDefault("")
        val isFrozen = opsOut.contains("ignore", ignoreCase = true) ||
            opsOut.contains("deny", ignoreCase = true) ||
            opsOut.contains("suspended=true", ignoreCase = true) ||
            opsOut.lineSequence().any { it.trim() == "45" || it.trim() == "50" }

        return Result.success(
            if (isFrozen) PackageState.SUSPENDED_OR_RESTRICTED else PackageState.ENABLED
        )
    }

    fun isPackageDisabled(packageName: String): Result<Boolean> {
        return getPackageState(packageName).map { it != PackageState.ENABLED }
    }

    private fun parsePackageLines(pmOutput: String): Set<String> {
        return pmOutput.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    private fun parseWhitelistOutput(output: String): Set<String> {
        // Hỗ trợ cả định dạng "system,com.pkg,10123" lẫn "com.pkg" trên từng dòng
        return output.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val parts = line.split(',')
                when {
                    parts.size >= 2 && ShizukuHelper.isValidPackageName(parts[1]) -> parts[1].trim()
                    ShizukuHelper.isValidPackageName(line) -> line
                    else -> null
                }
            }
            .toSet()
    }

    private fun hasExactPackage(pmOutput: String, packageName: String): Boolean {
        val target = "package:$packageName"
        return pmOutput.lineSequence().any { it.trim() == target }
    }

    private fun parseOverrideOrPhysicalSize(wmSizeOutput: String): String? {
        val lines = wmSizeOutput.lines().map { it.trim() }
        val overrideLine = lines.firstOrNull { it.startsWith("Override size:") }
        val targetLine = overrideLine ?: lines.firstOrNull { it.startsWith("Physical size:") }
        return targetLine?.substringAfter(":")?.trim()
    }
}
