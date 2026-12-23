package com.turbo3.optimizer.data

import com.turbo3.optimizer.core.ShizukuHelper

enum class PackageState {
    ENABLED,
    DISABLED,
    UNINSTALLED_OR_MISSING
}

data class DeviceTweakState(
    val isJoyoseDisabled: Boolean,
    val wmSizeRaw: String,
    val isFhdPlusActive: Boolean,
    val minRefreshRate: Float?,
    val userRefreshRate: Float?,
    val isForce120HzActive: Boolean
)

object StateChecker {

    fun checkState(targetFhdSize: String = "1080x2400"): Result<DeviceTweakState> {
        val joyoseStateResult = getPackageState("com.xiaomi.joyose")
        val wmSizeResult = ShizukuHelper.runShellCommand("wm size")
        val minRateResult = ShizukuHelper.runShellCommand("settings get system min_refresh_rate")
        val userRateResult = ShizukuHelper.runShellCommand("settings get system user_refresh_rate")

        val firstError = listOf(joyoseStateResult, wmSizeResult, minRateResult, userRateResult)
            .firstOrNull { it.isFailure }
            ?.exceptionOrNull()

        if (firstError != null) {
            return Result.failure(firstError)
        }

        val joyoseState = joyoseStateResult.getOrDefault(PackageState.ENABLED)
        val isJoyoseDisabled = joyoseState != PackageState.ENABLED

        val wmSizeOut = wmSizeResult.getOrDefault("")
        val activeSize = parseOverrideOrPhysicalSize(wmSizeOut)
        val isFhdPlusActive = activeSize == targetFhdSize

        val minRate = minRateResult.getOrDefault("").toFloatOrNull()
        val userRate = userRateResult.getOrDefault("").toFloatOrNull()
        val isForce120HzActive = (minRate != null && minRate >= 119f) &&
            (userRate == null || userRate >= 119f)

        return Result.success(
            DeviceTweakState(
                isJoyoseDisabled = isJoyoseDisabled,
                wmSizeRaw = wmSizeOut,
                isFhdPlusActive = isFhdPlusActive,
                minRefreshRate = minRate,
                userRefreshRate = userRate,
                isForce120HzActive = isForce120HzActive
            )
        )
    }

    fun getPackageState(packageName: String): Result<PackageState> {
        val disabledResult = ShizukuHelper.runShellCommand("pm list packages -d $packageName")
        if (disabledResult.isFailure) return Result.failure(disabledResult.exceptionOrNull()!!)

        if (hasExactPackage(disabledResult.getOrDefault(""), packageName)) {
            return Result.success(PackageState.DISABLED)
        }

        val installedResult = ShizukuHelper.runShellCommand("pm list packages $packageName")
        if (installedResult.isFailure) return Result.failure(installedResult.exceptionOrNull()!!)

        val state = if (hasExactPackage(installedResult.getOrDefault(""), packageName)) {
            PackageState.ENABLED
        } else {
            PackageState.UNINSTALLED_OR_MISSING
        }
        return Result.success(state)
    }

    fun isPackageDisabled(packageName: String): Result<Boolean> {
        return getPackageState(packageName).map { it == PackageState.DISABLED }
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
