package com.turbo3.optimizer.core

import com.turbo3.optimizer.data.BloatwareList
import com.turbo3.optimizer.data.SafetyLevel

object ResetManager {

    fun resetAll(restoreBloatware: Boolean = false): Result<String> {
        val steps = mutableListOf<Pair<String, () -> Result<String>>>(
            "Joyose" to { TurboCommands.setJoyoseDisabled(false) },
            "Độ phân giải & DPI" to {
                ShizukuHelper.runShellCommand("wm size reset && wm density reset")
            },
            "Tần số quét" to {
                ShizukuHelper.runShellCommand(
                    "settings delete system min_refresh_rate; " +
                        "settings delete system peak_refresh_rate; " +
                        "settings delete system user_refresh_rate"
                )
            },
            "Hiệu ứng chuyển cảnh (1.0x)" to {
                TurboCommands.setFastAnimations(false)
            },
            "Chế độ Pin & Làm mát" to {
                TurboCommands.setCoolDailyMode(false)
                TurboCommands.setDeepBatterySaverMode(false)
            },
            "Chế độ Không làm phiền Game" to {
                ShizukuHelper.runShellCommand("cmd notification set_dnd off >/dev/null 2>&1; settings put secure speed_mode 0 >/dev/null 2>&1")
            }
        )

        if (restoreBloatware) {
            BloatwareList.items
                .filter { it.safetyLevel != SafetyLevel.DO_NOT_TOUCH && it.packageName != "com.xiaomi.joyose" }
                .forEach { app ->
                    steps += app.label to { TurboCommands.setPackageEnabled(app.packageName, true) }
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
            Result.success(logs.joinToString("\n"))
        } else {
            Result.failure(RuntimeException("Một số bước reset lỗi:\n" + errors.joinToString("\n")))
        }
    }
}
