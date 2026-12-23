package com.turbo3.optimizer.core

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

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
        PACKAGE_REGEX.matches(packageName.trim())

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

    fun runShellCommand(command: String, timeoutSeconds: Long = 35L): Result<String> {
        if (!hasPermission()) {
            return Result.failure(IllegalStateException("Chưa cấp quyền Shizuku"))
        }
        return try {
            val process = try {
                newProcessMethod.invoke(
                    null,
                    arrayOf("sh", "-c", command),
                    null,
                    null
                ) as Process
            } catch (e: InvocationTargetException) {
                throw (e.targetException ?: e)
            }

            val outFuture = ioExecutor.submit(Callable {
                process.inputStream.bufferedReader().use { it.readText() }
            })
            val errFuture = ioExecutor.submit(Callable {
                process.errorStream.bufferedReader().use { it.readText() }
            })
            // QUAN TRỌNG: ShizukuRemoteProcess chỉ override waitFor() không tham số.
            // Tuyệt đối không gọi process.waitFor(timeout, unit) vì sẽ ném "process hasn't exited".
            val waitFuture = ioExecutor.submit(Callable {
                process.waitFor()
            })

            val code = try {
                waitFuture.get(timeoutSeconds, TimeUnit.SECONDS)
            } catch (_: TimeoutException) {
                runCatching { process.destroy() }
                waitFuture.cancel(true)
                return Result.failure(RuntimeException("Lệnh chạy quá thời gian (${timeoutSeconds}s)"))
            }

            val output = runCatching { outFuture.get(5, TimeUnit.SECONDS) }.getOrDefault("").trim()
            val error = runCatching { errFuture.get(5, TimeUnit.SECONDS) }.getOrDefault("").trim()

            val combined = if (error.isNotEmpty() && output.isNotEmpty()) "$output\n$error"
            else error.ifEmpty { output }

            val hasPmFailure = combined.lineSequence().any { line ->
                val t = line.trim()
                t.startsWith("Failure [", ignoreCase = true) ||
                    t.startsWith("SecurityException:", ignoreCase = true) ||
                    t.startsWith("java.lang.SecurityException", ignoreCase = true) ||
                    t.startsWith("Exception occurred", ignoreCase = true)
            }

            if (code == 0 && !hasPmFailure) {
                Result.success(output)
            } else {
                val msg = combined.ifBlank { "Exit code $code" }
                Result.failure(RuntimeException(msg))
            }
        } catch (e: Throwable) {
            Result.failure(RuntimeException(e.message ?: e.javaClass.simpleName, e))
        }
    }
}
