package com.turbo3.optimizer.core

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.util.concurrent.Callable
import java.util.concurrent.Executors

object ShizukuHelper {
    const val REQUEST_CODE = 1001
    private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    private val ioExecutor = Executors.newCachedThreadPool()

    private val newProcessMethod by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply { isAccessible = true }
    }

    fun isValidPackageName(packageName: String): Boolean =
        PACKAGE_REGEX.matches(packageName)

    fun isAvailable(): Boolean = runCatching {
        Shizuku.pingBinder() && !Shizuku.isPreV11()
    }.getOrDefault(false)

    fun hasPermission(): Boolean =
        isAvailable() && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

    fun requestPermission() {
        if (isAvailable() && !hasPermission()) {
            Shizuku.requestPermission(REQUEST_CODE)
        }
    }

    fun runShellCommand(command: String): Result<String> {
        if (!hasPermission()) {
            return Result.failure(IllegalStateException("Chưa có quyền Shizuku"))
        }
        return try {
            val process = newProcessMethod.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            ) as Process

            val outFuture = ioExecutor.submit(Callable {
                process.inputStream.bufferedReader().use { it.readText() }
            })
            val errFuture = ioExecutor.submit(Callable {
                process.errorStream.bufferedReader().use { it.readText() }
            })

            val code = process.waitFor()
            val output = outFuture.get().trim()
            val error = errFuture.get().trim()

            if (code == 0) {
                Result.success(output)
            } else {
                val msg = error.ifBlank { output.ifBlank { "Exit code $code" } }
                Result.failure(RuntimeException(msg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
