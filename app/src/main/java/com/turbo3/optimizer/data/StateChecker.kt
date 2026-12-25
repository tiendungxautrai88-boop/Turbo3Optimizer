package com.turbo3.optimizer.data

import android.content.Context
import com.turbo3.optimizer.core.ShizukuHelper

enum class PackageState {
    ENABLED,
    DISABLED,
    SUSPENDED_OR_RESTRICTED,
    UNINSTALLED_OR_MISSING
}

data class DeviceTweakState(
    val isJoyoseDisabled: Boolean = false,
    val joyoseModeLabel: String = "Đang hoạt động",
    val wmSizeRaw: String = "",
    val isFhdPlusActive: Boolean = false,
    val minRefreshRate: Float? = null,
    val userRefreshRate: Float? = null,
    val isForce120HzActive: Boolean = false,
    val isFastAnimationActive: Boolean = false,
    val isVirtualRamDisabled: Boolean = false,
    val systemLocales: String = "Mặc định ROM",
    val isVietnameseLocaleActive: Boolean = false,
    val timezone: String = "Mặc định",
    val isVietnamTimezoneActive: Boolean = false,
    val hyperOsVersion: String = "HyperOS China",
    val isThemeAntiResetLocked: Boolean = false,
    val isUsbSecurityEnabled: Boolean = true,
    val isCoolDailyModeActive: Boolean = false,
    val isDeepBatterySaverActive: Boolean = false,
    val isDisplayGpuCoolActive: Boolean = false,
    val isMobile4g5gCoolActive: Boolean = false,
    val isChargingCoolGuardActive: Boolean = false,
    val whitelistedPackages: Set<String> = emptySet(),
    val installedUserAndSystemPackages: Set<String> = emptySet(),
    val disabledPackages: Set<String> = emptySet(),
    val frozenPackages: Set<String> = emptySet()
)

object StateCache {
    private const val PREF_NAME = "turbo3_instant_state"

    fun load(context: Context): DeviceTweakState? {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (!p.getBoolean("has_cache", false)) return null
        return DeviceTweakState(
            isJoyoseDisabled = p.getBoolean("joyose", false),
            joyoseModeLabel = p.getString("joyose_lbl", "Đã lưu") ?: "Đã lưu",
            wmSizeRaw = p.getString("wm_size", "") ?: "",
            isFhdPlusActive = p.getBoolean("fhd", false),
            isForce120HzActive = p.getBoolean("hz120", false),
            isFastAnimationActive = p.getBoolean("anim05", false),
            isVirtualRamDisabled = p.getBoolean("vram_off", false),
            systemLocales = p.getString("locales", "Mặc định ROM") ?: "Mặc định ROM",
            isVietnameseLocaleActive = p.getBoolean("vi_on", false),
            timezone = p.getString("tz", "Asia/Ho_Chi_Minh") ?: "Asia/Ho_Chi_Minh",
            isVietnamTimezoneActive = p.getBoolean("tz_vn", false),
            hyperOsVersion = p.getString("os_ver", "HyperOS China") ?: "HyperOS China",
            isThemeAntiResetLocked = p.getBoolean("thm_lock", false),
            isUsbSecurityEnabled = p.getBoolean("usb_sec", true),
            isCoolDailyModeActive = p.getBoolean("cool_daily", false),
            isDeepBatterySaverActive = p.getBoolean("deep_bat", false),
            isDisplayGpuCoolActive = p.getBoolean("gpu_cool", false),
            isMobile4g5gCoolActive = p.getBoolean("net_cool", false),
            isChargingCoolGuardActive = p.getBoolean("chg_cool", false),
            whitelistedPackages = p.getStringSet("whitelist", emptySet()).orEmpty(),
            disabledPackages = p.getStringSet("disabled", emptySet()).orEmpty(),
            frozenPackages = p.getStringSet("frozen", emptySet()).orEmpty()
        )
    }

    fun save(context: Context, s: DeviceTweakState) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("has_cache", true)
            .putBoolean("joyose", s.isJoyoseDisabled)
            .putString("joyose_lbl", s.joyoseModeLabel)
            .putString("wm_size", s.wmSizeRaw)
            .putBoolean("fhd", s.isFhdPlusActive)
            .putBoolean("hz120", s.isForce120HzActive)
            .putBoolean("anim05", s.isFastAnimationActive)
            .putBoolean("vram_off", s.isVirtualRamDisabled)
            .putString("locales", s.systemLocales)
            .putBoolean("vi_on", s.isVietnameseLocaleActive)
            .putString("tz", s.timezone)
            .putBoolean("tz_vn", s.isVietnamTimezoneActive)
            .putString("os_ver", s.hyperOsVersion)
            .putBoolean("thm_lock", s.isThemeAntiResetLocked)
            .putBoolean("usb_sec", s.isUsbSecurityEnabled)
            .putBoolean("cool_daily", s.isCoolDailyModeActive)
            .putBoolean("deep_bat", s.isDeepBatterySaverActive)
            .putBoolean("gpu_cool", s.isDisplayGpuCoolActive)
            .putBoolean("net_cool", s.isMobile4g5gCoolActive)
            .putBoolean("chg_cool", s.isChargingCoolGuardActive)
            .putStringSet("whitelist", s.whitelistedPackages)
            .putStringSet("disabled", s.disabledPackages)
            .putStringSet("frozen", s.frozenPackages)
            .apply()
    }
}

object StateChecker {

    /**
     * Đồng bộ toàn bộ trạng thái hệ thống trong ĐÚNG 1 LỆNH SHELL DUY NHẤT (<0.25s),
     * loại bỏ hoàn toàn tình trạng nghẽn nhiều tiến trình hay lỗi quá thời gian (Timeout).
     */
    fun checkState(
        targetFhdSize: String = "1080x2400",
        deepScanBloatware: Boolean = false
    ): Result<DeviceTweakState> {
        val bloatCheckPkgs = if (deepScanBloatware) {
            BloatwareList.items
                .filter { it.safetyLevel != SafetyLevel.DO_NOT_TOUCH }
                .joinToString(" ") { it.packageName }
        } else {
            "com.xiaomi.joyose"
        }

        val oneShotScript = """
            echo "===PKGS_ALL==="
            pm list packages --user 0 2>/dev/null
            echo "===PKGS_DIS==="
            pm list packages --user 0 -d 2>/dev/null
            echo "===WHITELIST==="
            cmd deviceidle whitelist 2>/dev/null || dumpsys deviceidle whitelist 2>/dev/null
            echo "===KV==="
            echo "WM_SIZE=$(wm size 2>/dev/null | tr '\n' '|')"
            echo "MIN=$(settings get system min_refresh_rate 2>/dev/null)"
            echo "USER=$(settings get system user_refresh_rate 2>/dev/null)"
            echo "ANIM=$(settings get global animator_duration_scale 2>/dev/null)"
            echo "EXTM=$(getprop persist.miui.extm.enable 2>/dev/null)"
            echo "RAM_EXP=$(settings get global ram_expand_size 2>/dev/null)"
            echo "LOC=$(settings get system system_locales 2>/dev/null)"
            echo "PLOC=$(getprop persist.sys.locale 2>/dev/null)"
            echo "TZ=$(getprop persist.sys.timezone 2>/dev/null)"
            echo "OSVER=$(getprop ro.mi.os.version.name 2>/dev/null)"
            echo "SEC_ADB=$(getprop persist.security.adbinput 2>/dev/null)"
            echo "FREEZER=$(settings get global cached_apps_freezer 2>/dev/null)"
            echo "SPEED=$(settings get secure speed_mode 2>/dev/null)"
            echo "MOB_ON=$(settings get global mobile_data_always_on 2>/dev/null)"
            echo "WIFI_SC=$(settings get global wifi_scan_always_enabled 2>/dev/null)"
            echo "BLUR_OFF=$(settings get global disable_window_blurs 2>/dev/null)"
            echo "NET_COOL=$(settings get global wifi_wakeup_enabled 2>/dev/null)"
            echo "NR_MODE=$(settings get global fiveg_power_saving_enable 2>/dev/null)"
            echo "CHG_SYNC=$(settings get global auto_sync_when_charging_off 2>/dev/null)"
            echo "THM_OPS=$(cmd appops get com.android.thememanager RUN_ANY_IN_BACKGROUND 2>/dev/null | tr '\n' ' ')"
            for p in $bloatCheckPkgs; do
                ops=$(cmd appops get "${'$'}p" RUN_ANY_IN_BACKGROUND 2>/dev/null)
                bkt=$(am get-standby-bucket --user 0 "${'$'}p" 2>/dev/null)
                case "${'$'}ops ${'$'}bkt" in
                    *ignore*|*deny*|*45*|*50*) echo "FROZEN_PKG=${'$'}p" ;;
                esac
            done
        """.trimIndent()

        val res = ShizukuHelper.runShellCommand(oneShotScript, timeoutSeconds = 18L, checkPmErrors = false)
        if (res.isFailure) {
            return Result.failure(res.exceptionOrNull()!!)
        }

        val raw = res.getOrDefault("")
        val installedLines = mutableListOf<String>()
        val disabledLines = mutableListOf<String>()
        val whitelistLines = mutableListOf<String>()
        val kvLines = mutableListOf<String>()

        var section = 0
        for (line in raw.lineSequence()) {
            when (line.trim()) {
                "===PKGS_ALL===" -> section = 1
                "===PKGS_DIS===" -> section = 2
                "===WHITELIST===" -> section = 3
                "===KV===" -> section = 4
                else -> when (section) {
                    1 -> installedLines += line
                    2 -> disabledLines += line
                    3 -> whitelistLines += line
                    4 -> kvLines += line
                }
            }
        }

        val installedSet = parsePackageSeq(installedLines.asSequence())
        val disabledSet = parsePackageSeq(disabledLines.asSequence())
        val whitelistedSet = parseWhitelistSeq(whitelistLines.asSequence())

        val frozenSet = kvLines.asSequence()
            .map { it.trim() }
            .filter { it.startsWith("FROZEN_PKG=") }
            .map { it.removePrefix("FROZEN_PKG=").trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val kv = kvLines.asSequence()
            .filter { !it.trim().startsWith("FROZEN_PKG=") }
            .mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim() else null
            }
            .toMap()

        val isJoyoseRestricted = frozenSet.contains("com.xiaomi.joyose")
        val joyoseUninstalled = installedSet.isNotEmpty() && !installedSet.contains("com.xiaomi.joyose")
        val joyoseDisabledPkg = disabledSet.contains("com.xiaomi.joyose")
        val isJoyoseDisabled = joyoseDisabledPkg || joyoseUninstalled || isJoyoseRestricted
        val joyoseModeLabel = when {
            joyoseUninstalled -> "Đã gỡ khỏi User 0"
            joyoseDisabledPkg -> "Đã vô hiệu hóa (Disabled)"
            isJoyoseRestricted -> "Đã đóng băng chạy nền"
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
        val isUsbSecOn = kv["SEC_ADB"]?.trim() != "0" && kv["SEC_ADB"]?.trim()?.isNotEmpty() == true
        val isCoolDaily = kv["FREEZER"]?.trim().equals("enabled", ignoreCase = true) &&
            kv["SPEED"]?.trim() != "1"
        val isDeepBattery = kv["MOB_ON"]?.trim() == "0" && kv["WIFI_SC"]?.trim() == "0"
        val isGpuBlurCool = kv["BLUR_OFF"]?.trim() == "1"
        val isMobile4g5gCool = kv["NET_COOL"]?.trim() == "0" && kv["NR_MODE"]?.trim() == "1"
        val isChargeGuard = kv["CHG_SYNC"]?.trim() == "1"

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
                isUsbSecurityEnabled = if (kv["SEC_ADB"].isNullOrBlank()) true else kv["SEC_ADB"]?.trim() == "1",
                isCoolDailyModeActive = isCoolDaily,
                isDeepBatterySaverActive = isDeepBattery,
                isDisplayGpuCoolActive = isGpuBlurCool,
                isMobile4g5gCoolActive = isMobile4g5gCool,
                isChargingCoolGuardActive = isChargeGuard,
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

        val script = """
            if pm list packages --user 0 -d $pkg 2>/dev/null | grep -qx "package:$pkg"; then
                echo "STATE=DISABLED"
            elif ! pm list packages --user 0 $pkg 2>/dev/null | grep -qx "package:$pkg"; then
                echo "STATE=MISSING"
            else
                ops=$(cmd appops get $pkg RUN_ANY_IN_BACKGROUND 2>/dev/null)
                bkt=$(am get-standby-bucket --user 0 $pkg 2>/dev/null)
                case "${'$'}ops ${'$'}bkt" in
                    *ignore*|*deny*|*45*|*50*) echo "STATE=FROZEN" ;;
                    *) echo "STATE=ENABLED" ;;
                esac
            fi
        """.trimIndent()

        return ShizukuHelper.runShellCommand(script, timeoutSeconds = 10L, checkPmErrors = false).map { out ->
            when {
                out.contains("STATE=DISABLED") -> PackageState.DISABLED
                out.contains("STATE=MISSING") -> PackageState.UNINSTALLED_OR_MISSING
                out.contains("STATE=FROZEN") -> PackageState.SUSPENDED_OR_RESTRICTED
                else -> PackageState.ENABLED
            }
        }
    }

    fun isPackageDisabled(packageName: String): Result<Boolean> {
        return getPackageState(packageName).map { it != PackageState.ENABLED }
    }

    private fun parsePackageSeq(lines: Sequence<String>): Set<String> {
        return lines
            .map { it.trim() }
            .filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    private fun parseWhitelistSeq(lines: Sequence<String>): Set<String> {
        return lines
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

    private fun parseOverrideOrPhysicalSize(wmSizeOutput: String): String? {
        val lines = wmSizeOutput.lines().map { it.trim() }
        val overrideLine = lines.firstOrNull { it.startsWith("Override size:") }
        val targetLine = overrideLine ?: lines.firstOrNull { it.startsWith("Physical size:") }
        return targetLine?.substringAfter(":")?.trim()
    }
}
