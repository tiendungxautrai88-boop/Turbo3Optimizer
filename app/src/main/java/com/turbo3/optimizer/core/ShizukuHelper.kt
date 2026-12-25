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
                val reader = process.inputStream.bufferedReader()
                var ok = false
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.contains("STREAM_OK")) {
                        ok = true
                        break
                    }
                }
                ok
            })
            ioExecutor.submit {
                runCatching { process.errorStream.bufferedReader().use { it.readText() } }
            }

            writeFuture.get(timeoutSeconds, TimeUnit.SECONDS)
            val ok = outFuture.get(15, TimeUnit.SECONDS)

            ioExecutor.submit {
                runCatching { process.inputStream.close() }
                runCatching { process.waitFor() }
                runCatching { process.destroy() }
            }

            if (ok) Result.success(Unit)
            else Result.failure(RuntimeException("Không thể ghi tệp tạm vào $remotePath"))
        } catch (e: Throwable) {
            Result.failure(RuntimeException(e.message ?: e.javaClass.simpleName, e))
        }
    }

    fun runShellCommand(
        command: String,
        timeoutSeconds: Long = 25L,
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
            runCatching { process.outputStream.close() }

            // QUAN TRỌNG: Đọc theo dòng và dừng NGAY LẬP TỨC khi gặp EXIT_MARKER.
            // Tránh 100% lỗi treo "quá thời gian" khi tiến trình hệ thống con giữ fd stdout mở!
            val outFuture = ioExecutor.submit(Callable {
                val sb = StringBuilder()
                var exitCode = 0
                val reader = process.inputStream.bufferedReader()
                while (true) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.startsWith(EXIT_MARKER)) {
                        exitCode = trimmed.removePrefix(EXIT_MARKER).toIntOrNull() ?: 0
                        break
                    }
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(line)
                }
                exitCode to sb.toString().trim()
            })

            ioExecutor.submit {
                runCatching { process.errorStream.bufferedReader().use { it.readText() } }
            }

            val (code, cleanOutput) = try {
                outFuture.get(timeoutSeconds, TimeUnit.SECONDS)
            } catch (_: TimeoutException) {
                runCatching { process.inputStream.close() }
                runCatching { process.destroy() }
                outFuture.cancel(true)
                return Result.failure(RuntimeException("Tác vụ hệ thống phản hồi chậm — hãy thử lại sau vài giây"))
            }

            ioExecutor.submit {
                runCatching { process.inputStream.close() }
                runCatching { process.waitFor() }
                runCatching { process.destroy() }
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
