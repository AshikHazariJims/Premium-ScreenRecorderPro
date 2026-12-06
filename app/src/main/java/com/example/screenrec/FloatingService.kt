package com.example.screenrec

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import kotlin.math.abs

/**
 * Idle button : recording na cholle red button (tap = start)
 * Panel       : recording PAUSE hole [Resume] [Stop] ashe (pause-er shomoy kichu record hoy na)
 * Recording cholar shomoy kichui dekhay na, tai video-te ashe na.
 */
class FloatingService : Service() {

    companion object {
        const val SHOW = "show"
        const val HIDE = "hide"
        const val CLOSE = "close"
        const val SHOW_PANEL = "show_panel"
        const val HIDE_PANEL = "hide_panel"
        private const val CH = "float_channel"
        private const val NID = 2

        fun send(ctx: Context, action: String, force: Boolean = false) {
            val on = ctx.getSharedPreferences("rec", Context.MODE_PRIVATE).getBoolean("floating", false)
            if (!on && !force) return
            try { ctx.startService(Intent(ctx, FloatingService::class.java).setAction(action)) } catch (_: Exception) {}
        }
    }

    private lateinit var wm: WindowManager
    private var btn: View? = null
    private var panel: View? = null
    private val prefs by lazy { getSharedPreferences("rec", Context.MODE_PRIVATE) }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        when (i?.action) {
            SHOW -> { goForeground(); show() }
            HIDE -> hide()
            SHOW_PANEL -> { goForeground(); hide(); showPanel() }
            HIDE_PANEL -> {
                hidePanel()
                if (!prefs.getBoolean("floating", false)) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            }
            CLOSE -> { hide(); hidePanel(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun goForeground() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH, "Floating button", NotificationManager.IMPORTANCE_MIN))
            val n = Notification.Builder(this, CH)
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentTitle("Floating record button chalu ache")
                .setOngoing(true)
                .build()
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(NID, n)
        } catch (_: Exception) {}
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun newParams(w: Int, h: Int) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = prefs.getInt("fx", 0)
        y = prefs.getInt("fy", dp(200))
    }

    private fun circle(color: String) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor(color))
        setStroke(dp(2), Color.WHITE)
    }

    private fun iconView(layers: LayerDrawable, size: Int) = ImageView(this).apply {
        setImageDrawable(layers)
        scaleType = ImageView.ScaleType.FIT_XY
        layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
    }

    /** Drag korle move kore, shudhu tap korle onClick chole */
    private fun makeDraggable(target: View, root: View, lp: WindowManager.LayoutParams, onClick: (() -> Unit)?) {
        var downX = 0f; var downY = 0f; var sx = 0; var sy = 0; var moved = false
        target.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; sx = lp.x; sy = lp.y; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) > 12 || abs(dy) > 12) moved = true
                    if (moved) {
                        lp.x = sx + dx.toInt(); lp.y = sy + dy.toInt()
                        try { wm.updateViewLayout(root, lp) } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) prefs.edit().putInt("fx", lp.x).putInt("fy", lp.y).apply()
                    else onClick?.invoke()
                    true
                }
                else -> false
            }
        }
    }

    // ---------------- Idle button ----------------
    private fun show() {
        if (btn != null || !Settings.canDrawOverlays(this)) return
        val bg = LayerDrawable(arrayOf(
            circle("#CCE53935"),
            GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
        )).apply { val p = dp(17); setLayerInset(1, p, p, p, p) }

        val v = ImageView(this).apply { setImageDrawable(bg); scaleType = ImageView.ScaleType.FIT_XY }
        val lp = newParams(dp(52), dp(52))
        makeDraggable(v, v, lp) {
            hide() // tap korar sathe sathe lukiye jay
            startActivity(Intent(this, CaptureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        wm.addView(v, lp)
        btn = v
    }

    private fun hide() {
        btn?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        btn = null
    }

    // ---------------- Pause panel: [Resume] [Stop] ----------------
    private fun showPanel() {
        if (panel != null || !Settings.canDrawOverlays(this)) return
        val size = dp(48)

        val resumeBg = LayerDrawable(arrayOf(
            circle("#E643A047"),
            resources.getDrawable(android.R.drawable.ic_media_play, theme).mutate().apply { setTint(Color.WHITE) }
        )).apply { val p = dp(11); setLayerInset(1, p, p, p, p) }

        val stopBg = LayerDrawable(arrayOf(
            circle("#E6E53935"),
            GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = dp(3).toFloat(); setColor(Color.WHITE) }
        )).apply { val p = dp(16); setLayerInset(1, p, p, p, p) }

        val resume = iconView(resumeBg, size)
        val stop = iconView(stopBg, size)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(32).toFloat()
                setColor(Color.parseColor("#CC202124"))
            }
            addView(resume); addView(stop)
        }
        val lp = newParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)

        makeDraggable(resume, root, lp) {
            startService(Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_RESUME))
        }
        makeDraggable(stop, root, lp) {
            startService(Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_STOP))
        }
        makeDraggable(root, root, lp, null)
        wm.addView(root, lp)
        panel = root
    }

    private fun hidePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
    }

    override fun onDestroy() { hide(); hidePanel(); super.onDestroy() }
}
