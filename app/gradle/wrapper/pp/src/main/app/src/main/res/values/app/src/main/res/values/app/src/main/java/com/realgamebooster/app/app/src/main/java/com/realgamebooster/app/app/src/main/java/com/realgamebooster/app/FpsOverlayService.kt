package com.realgamebooster.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.util.Locale

class FpsOverlayService :
    Service(),
    Choreographer.FrameCallback {

    private lateinit var windowManager: WindowManager

    private var overlayView: TextView? = null

    private var monitoring = false

    private var frameCount = 0

    private var startTime = 0L

    companion object {

        private const val CHANNEL_ID =
            "real_game_booster_overlay"

        private const val NOTIFICATION_ID = 1001

        const val ACTION_STOP =
            "com.realgamebooster.app.STOP_OVERLAY"
    }

    override fun onBind(
        intent: Intent?
    ): IBinder? = null

    override fun onCreate() {

        super.onCreate()

        windowManager = getSystemService(
            WINDOW_SERVICE
        ) as WindowManager

        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = createNotification()

        if (Build.VERSION.SDK_INT >= 34) {

            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )

        } else {

            startForeground(
                NOTIFICATION_ID,
                notification
            )
        }

        if (!monitoring) {

            try {

                createOverlay()

                monitoring = true

                frameCount = 0
                startTime = 0L

                Choreographer.getInstance()
                    .postFrameCallback(this)

            } catch (e: Exception) {

                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int {

        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    private fun createOverlay() {

        val textView = TextView(this).apply {

            text = "UI FPS: --"

            textSize = 13f

            setTextColor(
                Color.parseColor("#39FF88")
            )

            setTypeface(
                android.graphics.Typeface.MONOSPACE,
                android.graphics.Typeface.BOLD
            )

            setPadding(
                dp(10),
                dp(6),
                dp(10),
                dp(6)
            )

            background = GradientDrawable().apply {

                setColor(
                    Color.parseColor("#D9001008")
                )

                cornerRadius = dp(8).toFloat()

                setStroke(
                    dp(1),
                    Color.parseColor("#39FF88")
                )
            }
        }

        val parameters = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )

        parameters.gravity =
            Gravity.TOP or Gravity.END

        parameters.x = dp(8)
        parameters.y = dp(45)
        parameters.alpha = 0.75f

        windowManager.addView(
            textView,
            parameters
        )

        overlayView = textView
    }

    override fun doFrame(
        frameTimeNanos: Long
    ) {

        if (!monitoring) {
            return
        }

        if (startTime == 0L) {

            startTime = frameTimeNanos
            frameCount = 0

        } else {

            frameCount++

            val elapsed =
                frameTimeNanos - startTime

            if (elapsed >= 1_000_000_000L) {

                val fps =
                    frameCount * 1_000_000_000.0 /
                        elapsed

                overlayView?.text =
                    String.format(
                        Locale.US,
                        "UI FPS: %.1f",
                        fps
                    )

                frameCount = 0
                startTime = frameTimeNanos
            }
        }

        Choreographer.getInstance()
            .postFrameCallback(this)
    }

    private fun createNotificationChannel() {

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Game Booster Frame Monitor",
            NotificationManager.IMPORTANCE_LOW
        )

        getSystemService(
            NotificationManager::class.java
        ).createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {

        val openIntent = Intent(
            this,
            MainActivity::class.java
        )

        val openPendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )

        val stopIntent = Intent(
            this,
            FpsOverlayService::class.java
        ).apply {
            action = ACTION_STOP
        }

        val stopPendingIntent =
            PendingIntent.getService(
                this,
                1,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )

        return Notification.Builder(
            this,
            CHANNEL_ID
        )
            .setContentTitle("Real Game Booster")
            .setContentText(
                "Đang theo dõi callback khung hình"
            )
            .setSmallIcon(
                android.R.drawable.ic_menu_view
            )
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Tắt Overlay",
                    stopPendingIntent
                ).build()
            )
            .build()
    }

    override fun onDestroy() {

        monitoring = false

        Choreographer.getInstance()
            .removeFrameCallback(this)

        overlayView?.let {

            runCatching {
                windowManager.removeView(it)
            }
        }

        overlayView = null

        stopForeground(STOP_FOREGROUND_REMOVE)

        super.onDestroy()
    }
}
