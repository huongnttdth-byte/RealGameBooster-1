package com.realgamebooster.app

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object ShellExecutor {

    data class ShellResult(
        val exitCode: Int,
        val output: String,
        val error: String
    ) {
        val success: Boolean
            get() = exitCode == 0

        fun description(): String {
            return buildString {
                append("Exit code: $exitCode")

                if (output.isNotBlank()) {
                    append("\n$output")
                }

                if (error.isNotBlank()) {
                    append("\n$error")
                }
            }
        }
    }

    fun isAvailable(): Boolean {
        return runCatching {
            Shizuku.pingBinder()
        }.getOrDefault(false)
    }

    fun hasPermission(): Boolean {
        return runCatching {
            isAvailable() &&
                Shizuku.checkSelfPermission() ==
                PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    fun execute(command: String): ShellResult {

        if (!hasPermission()) {
            return ShellResult(
                -1,
                "",
                "Shizuku chưa được kết nối hoặc cấp quyền."
            )
        }

        val executor = Executors.newFixedThreadPool(2)

        var process: Process? = null

        return try {

            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )

            method.isAccessible = true

            val runningProcess = method.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            ) as Process

            process = runningProcess

            val stdout = executor.submit<String> {
                runningProcess.inputStream
                    .bufferedReader()
                    .use { it.readText() }
            }

            val stderr = executor.submit<String> {
                runningProcess.errorStream
                    .bufferedReader()
                    .use { it.readText() }
            }

            if (!runningProcess.waitFor(
                    15,
                    TimeUnit.SECONDS
                )
            ) {
                runningProcess.destroy()

                ShellResult(
                    -1,
                    "",
                    "Lệnh vượt quá thời gian thực thi."
                )
            } else {
                ShellResult(
                    runningProcess.exitValue(),
                    stdout.get(3, TimeUnit.SECONDS).trim(),
                    stderr.get(3, TimeUnit.SECONDS).trim()
                )
            }

        } catch (e: Exception) {

            ShellResult(
                -1,
                "",
                e.cause?.message
                    ?: e.message
                    ?: "Không thể thực thi lệnh."
            )

        } finally {

            runCatching {
                process?.destroy()
            }

            executor.shutdownNow()
        }
    }
}
