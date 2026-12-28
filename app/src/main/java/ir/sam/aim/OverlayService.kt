package ir.sam.aim

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.abs

class OverlayService : Service() {

    companion object {
        @Volatile var alive = false
        @Volatile var ringOn = true
        @Volatile var fireOn = false
        @Volatile var radiusDp = 55f
        @Volatile var offsetDp = 0f
        @Volatile var alpha = 0.6f
        var inst: OverlayService? = null
    }

    private lateinit var wm: WindowManager
    private var ring: AimView? = null
    private var panel: View? = null
    private var fire: View? = null

    override fun onCreate() {
        super.onCreate()
        alive = true; inst = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        fg(); addRing(); addPanel(); refreshFire()
    }

    private fun fg() {
        val ch = NotificationChannel("sam", "سام اِیم", NotificationManager.IMPORTANCE_MIN)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        val n = Notification.Builder(this, "sam")
            .setContentTitle("سام اِیم فعال است").setContentText("قفل و دایره‌ی هدف روشن است")
            .setSmallIcon(R.drawable.ic_sam).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    private fun lp(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT)

    private fun addRing() {
        val v = AimView(this)
        ring = v
        wm.addView(v, lp(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS))
    }

    private fun ball(text: String, sizeDp: Int): TextView {
        val d = resources.displayMetrics.density
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#22D3EE"))
            textSize = 12f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC0B1220"))
                setStroke((2 * d).toInt(), Color.parseColor("#22D3EE"))
            }
            tag = (sizeDp * d).toInt()
        }
    }

    private fun addPanel() {
        val v = ball("سام", 52)
        val size = v.tag as Int
        val p = lp(size, size, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        p.gravity = Gravity.TOP or Gravity.START
        p.x = 24; p.y = 220

        var dx = 0f; var dy = 0f; var ix = 0; var iy = 0
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; ix = p.x; iy = p.y; true }
                MotionEvent.ACTION_MOVE -> {
                    p.x = ix + (e.rawX - dx).toInt(); p.y = iy + (e.rawY - dy).toInt()
                    wm.updateViewLayout(v, p); true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(e.rawX - dx) < 12 && abs(e.rawY - dy) < 12) {
                        ringOn = !ringOn; ring?.invalidate()
                    }
                    true
                }
                else -> false
            }
        }
        panel = v
        wm.addView(v, p)
    }

    fun refreshFire() {
        val need = fireOn && AimService.alive
        if (need && fire == null) {
            val v = ball("شلیک", 96)
            val size = v.tag as Int
            val p = lp(size, size, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            p.gravity = Gravity.TOP or Gravity.START
            p.x = 40; p.y = 900

            var dx = 0f; var dy = 0f; var ix = 0; var iy = 0
            v.setOnTouchListener { _, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        dx = e.rawX; dy = e.rawY; ix = p.x; iy = p.y
                        AimService.inst?.fire(p.x + size / 2f, p.y + size / 2f); true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        p.x = ix + (e.rawX - dx).toInt(); p.y = iy + (e.rawY - dy).toInt()
                        wm.updateViewLayout(v, p); true
                    }
                    else -> true
                }
            }
            fire = v
            runCatching { wm.addView(v, p) }
        } else if (!need && fire != null) {
            fire?.let { runCatching { wm.removeView(it) } }
            fire = null
        }
    }

    fun refresh() { ring?.invalidate(); refreshFire() }

    override fun onDestroy() {
        alive = false; inst = null
        ring?.let { runCatching { wm.removeView(it) } }
        panel?.let { runCatching { wm.removeView(it) } }
        fire?.let { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}

class AimView(c: Context) : View(c) {

    private val d = resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        if (!OverlayService.ringOn) return
        val cx = width / 2f
        val cy = height / 2f - OverlayService.offsetDp * d
        val a = (OverlayService.alpha * 255).toInt().coerceIn(0, 255)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * d
            color = Color.argb(a, 34, 211, 238)
        }
        canvas.drawCircle(cx, cy, OverlayService.radiusDp * d, p)
        canvas.drawCircle(cx, cy, 2f * d, Paint(p).apply { style = Paint.Style.FILL })
        val dash = Paint(p).apply {
            strokeWidth = 1.4f * d
            pathEffect = DashPathEffect(floatArrayOf(5f * d, 7f * d), 0f)
        }
        canvas.drawLine(cx, cy + OverlayService.radiusDp * d, cx, height / 2f + 8f * d, dash)
    }
}
