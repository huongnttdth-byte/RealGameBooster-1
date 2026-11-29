package com.realgamebooster.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val neon =
        Color.parseColor("#39FF88")

    private val backgroundColor =
        Color.parseColor("#080E15")

    private val panelColor =
        Color.parseColor("#111E24")

    private val secondaryText =
        Color.parseColor("#93A7B5")

    private val worker =
        Executors.newSingleThreadExecutor()

    private lateinit var booster: GameBooster

    private lateinit var root: LinearLayout

    private lateinit var statusText: TextView

    private lateinit var logText: TextView

    private lateinit var engineText: TextView

    private val actionButtons =
        mutableListOf<Button>()

    private var busy = false

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener {
            requestCode,
            grantResult ->

            if (requestCode == 100) {

                runOnUiThread {

                    updateStatus()

                    appendLog(
                        if (
                            grantResult ==
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            "Đã cấp quyền Shizuku."
                        } else {
                            "Quyền Shizuku bị từ chối."
                        }
                    )
                }
            }
        }

    private val binderReceivedListener =
        Shizuku.OnBinderReceivedListener {

            runOnUiThread {
                updateStatus()
            }
        }

    private val binderDeadListener =
        Shizuku.OnBinderDeadListener {

            runOnUiThread {
                updateStatus()
                appendLog("Mất kết nối Shizuku.")
            }
        }

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        super.onCreate(savedInstanceState)

        booster = GameBooster(
            applicationContext
        )

        createInterface()

        Shizuku.addRequestPermissionResultListener(
            permissionListener
        )

        Shizuku.addBinderReceivedListenerSticky(
            binderReceivedListener
        )

        Shizuku.addBinderDeadListener(
            binderDeadListener
        )

        updateStatus()
    }

    override fun onResume() {

        super.onResume()

        if (::statusText.isInitialized) {
            updateStatus()
        }
    }

    private fun dp(value: Int): Int {

        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    private fun roundedBackground(
        color: Int,
        radius: Int = 14,
        strokeColor: Int? = null
    ): GradientDrawable {

        return GradientDrawable().apply {

            setColor(color)

            cornerRadius =
                dp(radius).toFloat()

            strokeColor?.let {
                setStroke(dp(1), it)
            }
        }
    }

    private fun createInterface() {

        window.statusBarColor = backgroundColor

        window.navigationBarColor =
            backgroundColor

        val scrollView = ScrollView(this).apply {

            setBackgroundColor(
                backgroundColor
            )

            isFillViewport = true
        }

        root = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(18),
                dp(24),
                dp(18),
                dp(24)
            )
        }

        scrollView.addView(root)

        setContentView(scrollView)

        addText(
            "REAL GAME BOOSTER",
            25f,
            neon,
            true
        )

        addText(
            "ANDROID SYSTEM OPTIMIZER",
            11f,
            secondaryText,
            true
        )

        addSpace(22)

        statusText = addText(
            "SHIZUKU: CHECKING",
            15f,
            Color.WHITE,
            true
        ).apply {

            background = roundedBackground(
                panelColor,
                12,
                neon
            )

            setPadding(
                dp(14),
                dp(16),
                dp(14),
                dp(16)
            )
        }

        addButton(
            "KẾT NỐI / CẤP QUYỀN SHIZUKU"
        ) {
            requestShizuku()
        }

        addSpace(18)

        engineText = addText(
            "⚡\nBOOST ENGINE\nSYSTEM READY",
            24f,
            neon,
            true
        ).apply {

            gravity = Gravity.CENTER

            background = roundedBackground(
                Color.parseColor("#0B1B15"),
                20,
                Color.parseColor("#24583D")
            )

            setPadding(
                dp(10),
                dp(30),
                dp(10),
                dp(30)
            )
        }

        addSpace(12)

        addMetricRow(
            "75%",
            "RENDER SCALE",
            "120 Hz",
            "REFRESH TARGET"
        )

        addMetricRow(
            "MAX",
            "PERFORMANCE",
            "RAM",
            "APP CLEANER"
        )

        addSpace(14)

        addButton(
            "⚡ KÍCH HOẠT GAME BOOST",
            primary = true,
            requiresShell = true
        ) {

            runTask("Đang tối ưu hệ thống") {
                booster.activateBoost()
            }
        }

        addButton(
            "QUÉT VÀ GIẢI PHÓNG RAM",
            requiresShell = true
        ) {

            scanRunningApps()
        }

        addButton(
            "BẬT FLOATING FRAME MONITOR"
        ) {

            startOverlay()
        }

        addButton(
            "TẮT FLOATING FRAME MONITOR"
        ) {

            stopService(
                Intent(
                    this,
                    FpsOverlayService::class.java
                )
            )

            appendLog("Đã yêu cầu tắt Overlay.")
        }

        addButton(
            "KHÔI PHỤC CẤU HÌNH BAN ĐẦU",
            requiresShell = true
        ) {

            runTask("Đang khôi phục") {
                booster.restoreOriginal()
            }
        }

        addButton(
            "RESET MẶC ĐỊNH HỆ THỐNG",
            requiresShell = true
        ) {

            AlertDialog.Builder(this)
                .setTitle("Khôi phục mặc định")
                .setMessage(
                    "Xóa các thiết lập tùy chỉnh " +
                        "độ phân giải, DPI và tần số quét?"
                )
                .setNegativeButton(
                    "Hủy",
                    null
                )
                .setPositiveButton(
                    "Khôi phục"
                ) { _, _ ->

                    runTask("Đang reset") {
                        booster.resetDefaults()
                    }
                }
                .show()
        }

        addSpace(20)

        addText(
            "SYSTEM LOG",
            14f,
            neon,
            true
        )

        logText = addText(
            "Sẵn sàng kết nối Shizuku.",
            12f,
            secondaryText,
            false
        ).apply {

            typeface = Typeface.MONOSPACE

            setTextIsSelectable(true)

            background = roundedBackground(
                panelColor,
                12
            )

            setPadding(
                dp(12),
                dp(14),
                dp(12),
                dp(14)
            )
        }

        addSpace(12)

        addText(
            "NON-ROOT • SHIZUKU • V1.0.0",
            11f,
            secondaryText,
            false
        ).gravity = Gravity.CENTER
    }

    private fun addText(
        content: String,
        size: Float,
        color: Int,
        bold: Boolean
    ): TextView {

        val textView = TextView(this).apply {

            text = content
            textSize = size

            setTextColor(color)

            if (bold) {
                setTypeface(
                    Typeface.DEFAULT,
                    Typeface.BOLD
                )
            }
        }

        root.addView(
            textView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        return textView
    }

    private fun addSpace(height: Int) {

        root.addView(
            View(this),
            LinearLayout.LayoutParams(
                1,
                dp(height)
            )
        )
    }

    private fun addButton(
        label: String,
        primary: Boolean = false,
        requiresShell: Boolean = false,
        action: () -> Unit
    ) {

        val button = Button(this).apply {

            text = label

            textSize = 12f

            isAllCaps = false

            setTypeface(
                Typeface.DEFAULT,
                Typeface.BOLD
            )

            setTextColor(
                if (primary) {
                    backgroundColor
                } else {
                    neon
                }
            )

            background = roundedBackground(
                if (primary) neon else panelColor,
                12,
                if (primary) null else
                    Color.parseColor("#24583D")
            )

            minHeight = dp(52)

            setOnClickListener {
                if (!busy) {
                    action()
                }
            }
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(52)
        ).apply {
            topMargin = dp(9)
        }

        root.addView(button, params)

        if (requiresShell) {
            actionButtons.add(button)
        }
    }

    private fun addMetricRow(
        firstValue: String,
        firstLabel: String,
        secondValue: String,
        secondLabel: String
    ) {

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val entries = listOf(
            firstValue to firstLabel,
            secondValue to secondLabel
        )

        entries.forEachIndexed { index, item ->

            val panel = LinearLayout(this).apply {

                orientation = LinearLayout.VERTICAL

                background = roundedBackground(
                    panelColor,
                    12
                )

                setPadding(
                    dp(14),
                    dp(16),
                    dp(14),
                    dp(16)
                )
            }

            val value = TextView(this).apply {

                text = item.first
                textSize = 24f

                setTextColor(neon)

                setTypeface(
                    Typeface.DEFAULT,
                    Typeface.BOLD
                )
            }

            val label = TextView(this).apply {

                text = item.second
                textSize = 10f

                setTextColor(secondaryText)
            }

            panel.addView(value)
            panel.addView(label)

            val params = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {

                if (index == 0) {
                    marginEnd = dp(8)
                }

                bottomMargin = dp(8)
            }

            row.addView(panel, params)
        }

        root.addView(row)
    }

    private fun requestShizuku() {

        if (!ShellExecutor.isAvailable()) {

            AlertDialog.Builder(this)
                .setTitle("Shizuku chưa hoạt động")
                .setMessage(
                    "Hãy mở Shizuku và khởi động " +
                        "dịch vụ bằng Wireless Debugging " +
                        "hoặc ADB trên máy tính."
                )
                .setNegativeButton("Đóng", null)
                .setPositiveButton(
                    "Mở Shizuku"
                ) { _, _ ->

                    val launchIntent =
                        packageManager
                            .getLaunchIntentForPackage(
                                "moe.shizuku.privileged.api"
                            )

                    if (launchIntent != null) {

                        startActivity(launchIntent)

                    } else {

                        runCatching {

                            startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(
                                        "https://shizuku.rikka.app/"
                                    )
                                )
                            )
                        }
                    }
                }
                .show()

            return
        }

        if (ShellExecutor.hasPermission()) {

            appendLog("Shizuku đã được cấp quyền.")

            updateStatus()

            return
        }

        runCatching {

            Shizuku.requestPermission(100)

        }.onFailure {

            appendLog(
                it.message
                    ?: "Không thể yêu cầu quyền."
            )
        }
    }

    private fun updateStatus() {

        if (!::statusText.isInitialized) {
            return
        }

        val available =
            ShellExecutor.isAvailable()

        val granted =
            ShellExecutor.hasPermission()

        statusText.text = when {

            granted ->
                "● SHIZUKU CONNECTED"

            available ->
                "● SHIZUKU: CHƯA CẤP QUYỀN"

            else ->
                "● SHIZUKU OFFLINE"
        }

        statusText.setTextColor(
            if (granted) {
                neon
            } else {
                Color.parseColor("#FFB454")
            }
        )

        actionButtons.forEach {

            it.isEnabled = granted && !busy

            it.alpha =
                if (it.isEnabled) 1f else 0.45f
        }
    }

    private fun appendLog(message: String) {

        if (!::logText.isInitialized) {
            return
        }

        logText.text =
            (
                logText.text.toString() +
                    "\n\n" +
                    message
            ).takeLast(16000)
    }

    private fun runTask(
        title: String,
        task: () -> String
    ) {

        if (busy) {
            return
        }

        busy = true

        engineText.text =
            "⚡\n$title"

        updateStatus()

        worker.execute {

            val result = runCatching {
                task()
            }.getOrElse {
                it.message ?: "Có lỗi xảy ra."
            }

            runOnUiThread {

                if (!isDestroyed) {

                    busy = false

                    engineText.text =
                        "⚡\nBOOST ENGINE\nSYSTEM READY"

                    appendLog(result)

                    updateStatus()
                }
            }
        }
    }

    private fun scanRunningApps() {

        if (busy) {
            return
        }

        busy = true

        updateStatus()

        worker.execute {

            val packages = runCatching {
                booster.runningThirdPartyPackages()
            }.getOrDefault(emptyList())

            runOnUiThread {

                if (isDestroyed) {
                    return@runOnUiThread
                }

                busy = false

                updateStatus()

                if (packages.isEmpty()) {

                    appendLog(
                        "Không tìm thấy ứng dụng phù hợp " +
                            "hoặc không thể đọc tiến trình."
                    )

                    return@runOnUiThread
                }

                val checked =
                    BooleanArray(packages.size)

                AlertDialog.Builder(this)
                    .setTitle(
                        "Chọn ứng dụng cần force-stop"
                    )
                    .setMultiChoiceItems(
                        packages.toTypedArray(),
                        checked
                    ) { _, which, isChecked ->

                        checked[which] = isChecked
                    }
                    .setNegativeButton(
                        "Hủy",
                        null
                    )
                    .setPositiveButton(
                        "Dừng ứng dụng đã chọn"
                    ) { _, _ ->

                        val selected =
                            packages.filterIndexed {
                                index, _ ->
                                checked[index]
                            }

                        runTask(
                            "Đang giải phóng RAM"
                        ) {

                            booster.stopPackages(
                                selected
                            )
                        }
                    }
                    .show()
            }
        }
    }

    private fun startOverlay() {

        if (!Settings.canDrawOverlays(this)) {

            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse(
                        "package:$packageName"
                    )
                )
            )

            appendLog(
                "Hãy cấp quyền hiển thị trên ứng dụng khác, " +
                    "sau đó nhấn bật Overlay lần nữa."
            )

            return
        }

        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            requestPermissions(
                arrayOf(
                    Manifest.permission.POST_NOTIFICATIONS
                ),
                200
            )

            return
        }

        runCatching {

            startForegroundService(
                Intent(
                    this,
                    FpsOverlayService::class.java
                )
            )

        }.onSuccess {

            appendLog(
                "Đã gửi yêu cầu bật Frame Monitor."
            )

        }.onFailure {

            appendLog(
                it.message
                    ?: "Không thể bật Overlay."
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {

        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (
            requestCode == 200 &&
            grantResults.firstOrNull() ==
                PackageManager.PERMISSION_GRANTED
        ) {
            startOverlay()
        }
    }

    override fun onDestroy() {

        Shizuku.removeRequestPermissionResultListener(
            permissionListener
        )

        Shizuku.removeBinderReceivedListener(
            binderReceivedListener
        )

        Shizuku.removeBinderDeadListener(
            binderDeadListener
        )

        worker.shutdown()

        super.onDestroy()
    }
}
