package com.realgamebooster.app

import android.content.Context
import kotlin.math.roundToInt

class GameBooster(
    private val context: Context
) {

    private val preferences =
        context.getSharedPreferences(
            "booster_backup",
            Context.MODE_PRIVATE
        )

    private fun shell(
        command: String
    ): ShellExecutor.ShellResult {
        return ShellExecutor.execute(command)
    }

    private fun executeAndLog(
        command: String,
        log: MutableList<String>
    ): Boolean {

        val result = shell(command)

        log.add(
            if (result.success) {
                "[OK] $command"
            } else {
                "[FAIL] $command\n${result.description()}"
            }
        )

        return result.success
    }

    private fun readSize(
        output: String,
        type: String
    ): Pair<Int, Int>? {

        val match = Regex(
            "$type size:\\s*(\\d+)x(\\d+)",
            RegexOption.IGNORE_CASE
        ).find(output) ?: return null

        return Pair(
            match.groupValues[1].toInt(),
            match.groupValues[2].toInt()
        )
    }

    private fun readDensity(
        output: String,
        type: String
    ): Int? {

        return Regex(
            "$type density:\\s*(\\d+)",
            RegexOption.IGNORE_CASE
        ).find(output)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
    }

    @Synchronized
    fun activateBoost(): String {

        if (!ShellExecutor.hasPermission()) {
            return "Chưa được cấp quyền Shizuku."
        }

        val log = mutableListOf<String>()

        val sizeResult = shell("wm size")
        val densityResult = shell("wm density")

        if (!sizeResult.success ||
            !densityResult.success
        ) {
            return "Không thể đọc cấu hình màn hình."
        }

        val physicalSize = readSize(
            sizeResult.output,
            "Physical"
        ) ?: return "Không xác định được độ phân giải."

        val physicalDensity = readDensity(
            densityResult.output,
            "Physical"
        ) ?: return "Không xác định được DPI."

        val overrideSize = readSize(
            sizeResult.output,
            "Override"
        )

        val overrideDensity = readDensity(
            densityResult.output,
            "Override"
        )

        if (!preferences.getBoolean(
                "backup_exists",
                false
            )
        ) {

            val peak = shell(
                "settings get system peak_refresh_rate"
            )

            val minimum = shell(
                "settings get system min_refresh_rate"
            )

            if (!peak.success || !minimum.success) {
                return "Không thể sao lưu tần số quét."
            }

            val saved = preferences.edit()
                .putBoolean("backup_exists", true)
                .putString(
                    "original_size",
                    overrideSize?.let {
                        "${it.first}x${it.second}"
                    } ?: ""
                )
                .putInt(
                    "original_density",
                    overrideDensity ?: -1
                )
                .putString(
                    "original_peak",
                    peak.output
                )
                .putString(
                    "original_min",
                    minimum.output
                )
                .commit()

            if (!saved) {
                return "Không thể lưu cấu hình dự phòng."
            }
        }

        val width =
            ((physicalSize.first * 0.75f)
                .roundToInt() / 2) * 2

        val height =
            ((physicalSize.second * 0.75f)
                .roundToInt() / 2) * 2

        val density =
            (physicalDensity * 0.75f)
                .roundToInt()
                .coerceAtLeast(72)

        val sizeChanged = executeAndLog(
            "wm size ${width}x${height}",
            log
        )

        if (sizeChanged) {

            val densityChanged = executeAndLog(
                "wm density $density",
                log
            )

            if (!densityChanged) {
                log.add(restoreOriginal())
                return log.joinToString("\n")
            }
        }

        executeAndLog(
            "cmd power set-fixed-performance-mode-enabled true",
            log
        )

        val displayManager =
            context.getSystemService(
                Context.DISPLAY_SERVICE
            ) as android.hardware.display.DisplayManager

        val display = displayManager.getDisplay(
            android.view.Display.DEFAULT_DISPLAY
        )

        val supportedRates = display
            ?.supportedModes
            ?.map { it.refreshRate }
            .orEmpty()

        val maximumRate = supportedRates.maxOrNull()

        if (maximumRate != null) {

            val targetRate =
                maximumRate.coerceAtMost(120f)

            executeAndLog(
                "settings put system peak_refresh_rate $targetRate",
                log
            )

            executeAndLog(
                "settings put system min_refresh_rate $targetRate",
                log
            )

        } else {

            log.add(
                "Không xác định được tần số quét hỗ trợ."
            )
        }

        log.add(
            "Độ phân giải mục tiêu: ${width}x${height}"
        )

        log.add("DPI mục tiêu: $density")

        log.add(
            "Cấu hình thực tế:\n" +
                shell("wm size").output +
                "\n" +
                shell("wm density").output
        )

        return log.joinToString("\n")
    }

    fun runningThirdPartyPackages(): List<String> {

        val userResult = shell(
            "am get-current-user"
        )

        val userId = userResult.output
            .trim()
            .toIntOrNull()
            ?: return emptyList()

        val packagesResult = shell(
            "pm list packages -3 --user $userId"
        )

        val processResult = shell(
            "ps -A -o NAME"
        )

        if (!packagesResult.success ||
            !processResult.success
        ) {
            return emptyList()
        }

        val runningProcesses =
            processResult.output.lineSequence()
                .map { it.trim().substringBefore(":") }
                .toSet()

        val protectedPackages = mutableSetOf(
            context.packageName,
            "moe.shizuku.privileged.api",
            "com.android.systemui",
            "com.android.settings"
        )

        val homeIntent = android.content.Intent(
            android.content.Intent.ACTION_MAIN
        ).addCategory(
            android.content.Intent.CATEGORY_HOME
        )

        context.packageManager.resolveActivity(
            homeIntent,
            android.content.pm.PackageManager
                .MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName?.let {
            protectedPackages.add(it)
        }

        val keyboard = shell(
            "settings get secure default_input_method"
        ).output.substringBefore("/").trim()

        if (keyboard.isNotBlank()) {
            protectedPackages.add(keyboard)
        }

        return packagesResult.output
            .lineSequence()
            .map {
                it.removePrefix("package:").trim()
            }
            .filter {
                it.matches(
                    Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
                )
            }
            .filter {
                it !in protectedPackages &&
                    it in runningProcesses
            }
            .distinct()
            .sorted()
            .toList()
    }

    @Synchronized
    fun stopPackages(
        selectedPackages: List<String>
    ): String {

        val allowedPackages =
            runningThirdPartyPackages().toSet()

        val userId = shell(
            "am get-current-user"
        ).output.trim().toIntOrNull()
            ?: return "Không xác định được người dùng Android."

        val log = mutableListOf<String>()

        var stopped = 0

        selectedPackages.distinct().forEach { packageName ->

            if (packageName in allowedPackages) {

                val success = executeAndLog(
                    "am force-stop --user $userId $packageName",
                    log
                )

                if (success) {
                    stopped++
                }
            }
        }

        log.add("Đã force-stop $stopped ứng dụng.")

        return log.joinToString("\n")
    }

    private fun restoreRefreshSetting(
        key: String,
        value: String,
        log: MutableList<String>
    ): Boolean {

        return if (
            value.isBlank() ||
            value == "null"
        ) {

            executeAndLog(
                "settings delete system $key",
                log
            )

        } else if (
            value.toFloatOrNull() != null
        ) {

            executeAndLog(
                "settings put system $key $value",
                log
            )

        } else {

            log.add("Giá trị sao lưu không hợp lệ: $key")
            false
        }
    }

    @Synchronized
    fun restoreOriginal(): String {

        if (!ShellExecutor.hasPermission()) {
            return "Chưa được cấp quyền Shizuku."
        }

        if (!preferences.getBoolean(
                "backup_exists",
                false
            )
        ) {
            return "Không có cấu hình đã sao lưu."
        }

        val log = mutableListOf<String>()

        val originalSize =
            preferences.getString(
                "original_size",
                ""
            ).orEmpty()

        val originalDensity =
            preferences.getInt(
                "original_density",
                -1
            )

        val sizeOk = executeAndLog(
            if (
                originalSize.matches(
                    Regex("\\d+x\\d+")
                )
            ) {
                "wm size $originalSize"
            } else {
                "wm size reset"
            },
            log
        )

        val densityOk = executeAndLog(
            if (originalDensity > 0) {
                "wm density $originalDensity"
            } else {
                "wm density reset"
            },
            log
        )

        val powerOk = executeAndLog(
            "cmd power set-fixed-performance-mode-enabled false",
            log
        )

        val peakOk = restoreRefreshSetting(
            "peak_refresh_rate",
            preferences.getString(
                "original_peak",
                "null"
            ).orEmpty(),
            log
        )

        val minimumOk = restoreRefreshSetting(
            "min_refresh_rate",
            preferences.getString(
                "original_min",
                "null"
            ).orEmpty(),
            log
        )

        if (
            sizeOk &&
            densityOk &&
            peakOk &&
            minimumOk &&
            powerOk
        ) {
            preferences.edit().clear().apply()
            log.add("Đã khôi phục cấu hình.")
        } else {
            log.add(
                "Một số lệnh khôi phục chưa thành công."
            )
        }

        return log.joinToString("\n")
    }

    @Synchronized
    fun resetDefaults(): String {

        val log = mutableListOf<String>()

        val results = listOf(
            executeAndLog("wm size reset", log),
            executeAndLog("wm density reset", log),
            executeAndLog(
                "cmd power set-fixed-performance-mode-enabled false",
                log
            ),
            executeAndLog(
                "settings delete system peak_refresh_rate",
                log
            ),
            executeAndLog(
                "settings delete system min_refresh_rate",
                log
            )
        )

        if (results.all { it }) {
            preferences.edit().clear().apply()
        }

        return log.joinToString("\n")
    }
}
