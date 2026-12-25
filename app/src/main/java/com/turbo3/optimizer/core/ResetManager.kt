package com.turbo3.optimizer.core

import com.turbo3.optimizer.data.BloatwareList
import com.turbo3.optimizer.data.GameAppsList
import com.turbo3.optimizer.data.SafetyLevel

object ResetManager {

    fun resetAll(restoreBloatware: Boolean = false): Result<String> {
        val steps = mutableListOf<Pair<String, () -> Result<String>>>(
            "Joyose" to {
                // Không báo lỗi nếu ROM không có sẵn Joyose
                TurboCommands.setJoyoseDisabled(false).recover { "Bỏ qua" }
            },
            "Độ phân giải & DPI" to {
                ShizukuHelper.runShellCommand("wm size reset >/dev/null 2>&1; wm density reset >/dev/null 2>&1; echo OK")
            },
            "Tần số quét" to {
                ShizukuHelper.runShellCommand(
                    "settings delete system min_refresh_rate >/dev/null 2>&1; " +
                        "settings delete system peak_refresh_rate >/dev/null 2>&1; " +
                        "settings delete system user_refresh_rate >/dev/null 2>&1; echo OK"
                )
            },
            "Hiệu ứng chuyển cảnh (1.0x)" to {
                TurboCommands.setFastAnimations(false)
            },
            "RAM ảo & Pin / Làm mát / 4G-5G" to {
                TurboCommands.setVirtualRamDisabled(false)
                TurboCommands.setSystemAutoRamTrim(false)
                TurboCommands.setCoolDailyMode(false)
                TurboCommands.setDeepBatterySaverMode(false)
                TurboCommands.setMobile4g5gCoolMode(false)
                TurboCommands.setDisplayGpuCoolMode(false)
                TurboCommands.setChargingCoolGuard(false)
            },
            "Game Turbo Pro" to {
                TurboCommands.resetGameTurboProfiles(GameAppsList.presets.map { it.packageName })
            }
        )

        if (restoreBloatware) {
            steps += "Khôi phục Bloatware ROM gốc" to {
                var restored = 0
                BloatwareList.items
                    .filter { it.safetyLevel != SafetyLevel.DO_NOT_TOUCH && it.packageName != "com.xiaomi.joyose" }
                    .forEach { app ->
                        // Các gói Global không tồn tại trên ROM China sẽ tự động được bỏ qua an toàn
                        if (TurboCommands.setPackageEnabled(app.packageName, true).isSuccess) {
                            restored++
                        }
                    }
                Result.success("Đã bật lại $restored gói có trong ROM")
            }
        }

        val errors = mutableListOf<String>()
        val logs = mutableListOf<String>()

        for ((name, action) in steps) {
            action().fold(
                onSuccess = { logs += "$name: OK" },
                onFailure = { err -> errors += "$name: ${err.message}" }
            )
        }

        return if (errors.isEmpty()) {
            Result.success("Đã khôi phục toàn bộ cài đặt về mặc định")
        } else {
            Result.failure(RuntimeException("Một số bước lỗi: " + errors.joinToString("; ")))
        }
    }
}
