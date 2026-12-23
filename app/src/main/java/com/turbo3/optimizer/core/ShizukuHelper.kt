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
    private const val EXIT_MARKER = "__T3_EXIT__:"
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
            // Gộp stderr vào stdout và in mã thoát trực tiếp từ shell để không bao giờ phụ thuộc
            // ShizukuRemoteProcess.exitValue() / waitFor(timeout) (nguồn gây lỗi "process hasn't exited").
            val wrappedCommand = buildString {
                append("(\n")
                append(command)
                append("\n) 2>&1\n")
                append("__t3_ec=$?\n")
                append("printf '\\n")
                append(EXIT_MARKER)
                append("%d\\n' \"\$__t3_ec\"")
            }

            val process = try {
                newProcessMethod.invoke(
                    null,
                    arrayOf("sh", "-c", wrappedCommand),
                    null,
                    null
                ) as Process
            } catch (e: InvocationTargetException) {
                throw (e.targetException ?: e)
            }

            val outFuture = ioExecutor.submit(Callable {
                process.inputStream.bufferedReader().use { it.readText() }
            })
            ioExecutor.submit {
                runCatching { process.errorStream.bufferedReader().use { it.readText() } }
            }

            val rawOutput = try {
                outFuture.get(timeoutSeconds, TimeUnit.SECONDS)
            } catch (_: TimeoutException) {
                runCatching { process.destroy() }
                outFuture.cancel(true)
                return Result.failure(RuntimeException("Lệnh chạy quá thời gian (${timeoutSeconds}s)"))
            }

            // Thu dọn tiến trình từ xa trong nền, bọc runCatching tuyệt đối
            ioExecutor.submit {
                runCatching { process.waitFor() }
                runCatching { process.destroy() }
            }

            val lines = rawOutput.lines()
            val markerIdx = lines.indexOfLast { it.trim().startsWith(EXIT_MARKER) }
            val code = if (markerIdx >= 0) {
                lines[markerIdx].trim().removePrefix(EXIT_MARKER).toIntOrNull() ?: 0
            } else {
                0
            }
            val cleanOutput = if (markerIdx >= 0) {
                lines.subList(0, markerIdx).joinToString("\n").trim()
            } else {
                rawOutput.trim()
            }

            val hasPmFailure = cleanOutput.lineSequence().any { line ->
                val t = line.trim()
                t.startsWith("Failure [", ignoreCase = true) ||
                    t.startsWith("SecurityException:", ignoreCase = true) ||
                    t.startsWith("java.lang.SecurityException", ignoreCase = true) ||
                    t.startsWith("Exception occurred", ignoreCase = true)
            }

            if (code == 0 && !hasPmFailure) {
                Result.success(cleanOutput)
            } else {
                val msg = cleanOutput.ifBlank { "Exit code $code" }
                Result.failure(RuntimeException(msg))
            }
        } catch (e: Throwable) {
            Result.failure(RuntimeException(e.message ?: e.javaClass.simpleName, e))
        }
    }
}
