package com.assist.volumeassistoverlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.app.NotificationCompat

class FloatingVolumeService : Service() {
    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: FrameLayout
    private var overlayParams: WindowManager.LayoutParams? = null
    private var popupWindow: PopupWindow? = null
    private val handler = Handler(Looper.getMainLooper())
    private val hideRunnable = Runnable { overlayView.alpha = 0.45f }
    private val audioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val vibrator by lazy { getSystemService(Context.VIBRATOR_SERVICE) as Vibrator }
    private val prefs by lazy { AppPreferences.get(applicationContext) }
    private val touchSlop by lazy { ViewConfiguration.get(this).scaledTouchSlop }
    private var isDragging = false
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createOverlayView()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        prefs.isOverlayRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        removePopup()
        removeOverlayView()
        handler.removeCallbacks(hideRunnable)
        prefs.isOverlayRunning = false
        super.onDestroy()
    }

    private fun createOverlayView() {
        val iconSizePx = dpToPx(prefs.iconSize.dpValue)
        overlayView = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(iconSizePx, iconSizePx)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#7C53FF"))
                setStroke(dpToPx(1), Color.WHITE)
            }
            alpha = 1f
            isClickable = true
            isFocusable = true
        }

        val iconView = ImageView(this).apply {
            setImageResource(R.drawable.ic_volume_assist)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12))
            contentDescription = "Volume assist floating icon"
        }
        overlayView.addView(iconView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        overlayParams = WindowManager.LayoutParams(
            iconSizePx,
            iconSizePx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = prefs.lastIconX.takeIf { it >= 0 } ?: dpToPx(16)
            y = prefs.lastIconY.takeIf { it >= 0 } ?: dpToPx(120)
        }

        overlayView.setOnTouchListener { _, event ->
            overlayParams?.let { params ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startX = params.x
                        startY = params.y
                        isDragging = false
                        resetAutoHide()
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val deltaX = (event.rawX - downX).toInt()
                        val deltaY = (event.rawY - downY).toInt()
                        if (!isDragging && (Math.abs(deltaX) > touchSlop || Math.abs(deltaY) > touchSlop)) {
                            isDragging = true
                        }
                        if (isDragging) {
                            params.x = clampX(startX + deltaX)
                            params.y = clampY(startY + deltaY)
                            windowManager.updateViewLayout(overlayView, params)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isDragging) {
                            snapToEdge(params)
                            saveOverlayPosition(params)
                            scheduleAutoHide()
                        } else {
                            togglePopup()
                        }
                        true
                    }
                    else -> false
                }
            } ?: false
        }

        windowManager.addView(overlayView, overlayParams)
        scheduleAutoHide()
    }

    private fun clampX(value: Int): Int {
        val bounds = getDisplayWidth() - overlayParams!!.width
        return value.coerceIn(dpToPx(8), bounds.coerceAtLeast(dpToPx(8)))
    }

    private fun clampY(value: Int): Int {
        val bounds = getDisplayHeight() - overlayParams!!.height
        return value.coerceIn(dpToPx(32), bounds.coerceAtLeast(dpToPx(32)))
    }

    private fun snapToEdge(params: WindowManager.LayoutParams) {
        val midPoint = getDisplayWidth() / 2
        params.x = if (params.x + params.width / 2 < midPoint) dpToPx(8) else getDisplayWidth() - params.width - dpToPx(8)
        params.y = clampY(params.y)
        windowManager.updateViewLayout(overlayView, params)
    }

    private fun saveOverlayPosition(params: WindowManager.LayoutParams) {
        prefs.lastIconX = params.x
        prefs.lastIconY = params.y
    }

    private fun resetAutoHide() {
        overlayView.alpha = 1f
        handler.removeCallbacks(hideRunnable)
    }

    private fun scheduleAutoHide() {
        if (!prefs.autoHideEnabled) return
        handler.removeCallbacks(hideRunnable)
        handler.postDelayed(hideRunnable, 3500)
    }

    private fun togglePopup() {
        if (popupWindow?.isShowing == true) {
            removePopup()
        } else {
            showPopupMenu()
        }
    }

    private fun showPopupMenu() {
        removePopup()
        val menuLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12))
            background = GradientDrawable().apply {
                cornerRadius = dpToPx(16).toFloat()
                setColor(Color.parseColor("#DD222222"))
            }
        }

        val items = listOf(
            "Volume Up" to { adjustVolume(true) },
            "Volume Down" to { adjustVolume(false) },
            "Mute" to { muteVolume() },
            "Unmute" to { unmuteVolume() },
            "Close" to { removePopup() }
        )
        items.forEach { (text, action) ->
            val button = TextView(this).apply {
                this.text = text
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding(dpToPx(14), dpToPx(10), dpToPx(14), dpToPx(10))
                setOnClickListener {
                    action()
                    removePopup()
                }
            }
            menuLayout.addView(button)
        }

        popupWindow = PopupWindow(menuLayout, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, true).apply {
            isOutsideTouchable = true
            setBackgroundDrawable(null)
            elevation = dpToPx(8).toFloat()
            setTouchInterceptor { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    removePopup()
                    true
                } else false
            }
        }

        menuLayout.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val popupWidth = menuLayout.measuredWidth
        val popupHeight = menuLayout.measuredHeight
        val params = overlayParams ?: return

        val screenWidth = getDisplayWidth()
        val screenHeight = getDisplayHeight()
        val desiredX = (params.x + params.width / 2) - popupWidth / 2
        val popupX = desiredX.coerceIn(dpToPx(8), screenWidth - popupWidth - dpToPx(8))
        val showAbove = params.y > screenHeight / 2
        val popupY = if (showAbove) params.y - popupHeight - dpToPx(10) else params.y + params.height + dpToPx(10)
            .coerceIn(dpToPx(8), screenHeight - popupHeight - dpToPx(8))

        popupWindow?.showAtLocation(overlayView, Gravity.NO_GRAVITY, popupX, popupY)
    }

    private fun removePopup() {
        popupWindow?.dismiss()
        popupWindow = null
    }

    private fun adjustVolume(increase: Boolean) {
        val direction = if (increase) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        vibrateIfEnabled()
    }

    private fun muteVolume() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        } else {
            @Suppress("DEPRECATION")
            audioManager.setStreamMute(AudioManager.STREAM_MUSIC, true)
        }
        vibrateIfEnabled()
    }

    private fun unmuteVolume() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
        } else {
            @Suppress("DEPRECATION")
            audioManager.setStreamMute(AudioManager.STREAM_MUSIC, false)
            if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            }
        }
        vibrateIfEnabled()
    }

    private fun vibrateIfEnabled() {
        if (!prefs.vibrationEnabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(10)
        }
    }

    private fun removeOverlayView() {
        if (::overlayView.isInitialized && overlayView.parent != null) {
            windowManager.removeView(overlayView)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(NOTIFICATION_CHANNEL_ID, "Volume Assist Overlay", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Foreground service for the floating volume assist overlay"
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification() = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
        .setContentTitle("Volume Assist is running")
        .setContentText("Tap to open Volume Assist")
        .setSmallIcon(R.mipmap.ic_launcher)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
                PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            )
        )
        .build()

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun getDisplayWidth(): Int {
        return resources.displayMetrics.widthPixels
    }

    private fun getDisplayHeight(): Int {
        return resources.displayMetrics.heightPixels
    }

    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "volume_assist_overlay_channel"
        private const val NOTIFICATION_ID = 1024
        private const val ACTION_STOP = "com.assist.volumeassistoverlay.action.STOP_OVERLAY"

        fun startService(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingVolumeService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            context.startService(Intent(context, FloatingVolumeService::class.java).setAction(ACTION_STOP))
        }
    }
}
