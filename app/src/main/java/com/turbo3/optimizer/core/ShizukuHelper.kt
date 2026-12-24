package com.turbo3.optimizer.core

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.InputStream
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

    private fun startRemoteShell(script: String): Process {
        return try {
            newProcessMethod.invoke(
                null,
                arrayOf("sh", "-c", script),
                null,
                null
            ) as Process
        } catch (e: InvocationTargetException) {
            throw (e.targetException ?: e)
        }
    }

    /**
     * Ghi trực tiếp luồng dữ liệu (VD: tệp APK) vào /data/local/tmp qua stdin của Shizuku
     * để tránh hoàn toàn lỗi phân quyền Scoped Storage / FUSE trên Android 14/15.
     */
    fun streamToRemoteFile(input: InputStream, remotePath: String, timeoutSeconds: Long = 60L): Result<Unit> {
        if (!hasPermission()) {
            return Result.failure(IllegalStateException("Chưa cấp quyền Shizuku"))
        }
        return try {
            val process = startRemoteShell("cat > \"$remotePath\" && chmod 644 \"$remotePath\" && echo STREAM_OK")
            val writeFuture = ioExecutor.submit(Callable {
                process.outputStream.use { out -> input.copyTo(out) }
            })
            val outFuture = ioExecutor.submit(Callable {
                process.inputStream.bufferedReader().use { it.readText() }
            })
            ioExecutor.submit {
                runCatching { process.errorStream.bufferedReader().use { it.readText() } }
            }

            writeFuture.get(timeoutSeconds, TimeUnit.SECONDS)
            val out = outFuture.get(15, TimeUnit.SECONDS)

            ioExecutor.submit {
                runCatching { process.waitFor() }
                runCatching { process.destroy() }
            }

            if (out.contains("STREAM_OK")) {
                Result.success(Unit)
            } else {
                Result.failure(RuntimeException("Không thể ghi tệp tạm vào $remotePath"))
            }
        } catch (e: Throwable) {
            Result.failure(RuntimeException(e.message ?: e.javaClass.simpleName, e))
        }
    }

    fun runShellCommand(
        command: String,
        timeoutSeconds: Long = 35L,
        checkPmErrors: Boolean = true
    ): Result<String> {
        if (!hasPermission()) {
            return Result.failure(IllegalStateException("Chưa cấp quyền Shizuku"))
        }
        return try {
            val wrappedCommand = buildString {
                append("(\n")
                append(command)
                append("\n) 2>&1\n")
                append("__t3_ec=$?\n")
                append("printf '\\n")
                append(EXIT_MARKER)
                append("%d\\n' \"\$__t3_ec\"")
            }

            val process = startRemoteShell(wrappedCommand)
            // Đóng stdin ngay để không có lệnh con nào chờ đọc bàn phím
            runCatching { process.outputStream.close() }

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

            val hasPmFailure = checkPmErrors && cleanOutput.lineSequence().any { line ->
                val t = line.trim()
                t.startsWith("Failure [", ignoreCase = true) ||
                    t.startsWith("SecurityException:", ignoreCase = true) ||
                    t.startsWith("java.lang.SecurityException", ignoreCase = true) ||
                    t.startsWith("Exception occurred", ignoreCase = true)
            }

            if (code == 0 && !hasPmFailure) {
                Result.success(cleanOutput)
            } else {
                val rawMsg = cleanOutput.ifBlank { "Exit code $code" }
                val friendlyMsg = if (
                    rawMsg.contains("SecurityException", ignoreCase = true) ||
                    rawMsg.contains("DELETE_FAILED_INTERNAL_ERROR", ignoreCase = true) ||
                    rawMsg.contains("Permission denial", ignoreCase = true)
                ) {
                    "Xiaomi chặn quyền bảo mật — Hãy bật 'Gỡ lỗi USB (Cài đặt bảo mật)' trong Tùy chọn nhà phát triển!"
                } else {
                    rawMsg.lineSequence().firstOrNull { it.isNotBlank() } ?: rawMsg
                }
                Result.failure(RuntimeException(friendlyMsg))
            }
        } catch (e: Throwable) {
            Result.failure(RuntimeException(e.message ?: e.javaClass.simpleName, e))
        }
    }
}
