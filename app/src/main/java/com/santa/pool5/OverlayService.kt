package com.santa.pool5
import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var guide: GuideView? = null
    private var angle = -90f
    private var length = 520f
    private var status: TextView? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (panel == null) showOverlay()
        return START_STICKY
    }
    private fun overlayParams(full: Boolean = false) = WindowManager.LayoutParams(
        if (full) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
        if (full) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            (if (full) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0) or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }
    private fun showOverlay() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        guide = GuideView()
        wm.addView(guide, overlayParams(true))
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 6, 10, 6)
            setBackgroundColor(0xDD20242A.toInt())
        }
        status = TextView(this).apply { setTextColor(Color.WHITE); textSize = 14f }
        box.addView(status)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun control(label: String, action: () -> Unit) {
            controls.addView(Button(this).apply { text = label; setOnClickListener { action() } })
        }
        control("↶") { angle -= 2f; refresh() }
        control("↷") { angle += 2f; refresh() }
        control("+") { length = (length + 40f).coerceAtMost(1400f); refresh() }
        control("−") { length = (length - 40f).coerceAtLeast(100f); refresh() }
        control("×") { stopSelf() }
        box.addView(controls)
        panel = box
        wm.addView(box, overlayParams().apply { x = 12; y = 90 })
        refresh()
    }
    private fun refresh() {
        status?.text = "خط يدوي: ${angle.toInt()}°"
        guide?.invalidate()
    }
    private inner class GuideView : View(this@OverlayService) {
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.YELLOW; strokeWidth = 5f }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED; style = Paint.Style.FILL }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val sx = width * 0.5f
            val sy = height * 0.68f
            val r = Math.toRadians(angle.toDouble())
            val ex = sx + cos(r).toFloat() * length
            val ey = sy + sin(r).toFloat() * length
            canvas.drawLine(sx, sy, ex, ey, line)
            canvas.drawCircle(sx, sy, 10f, dot)
            canvas.drawCircle(ex, ey, 8f, dot)
        }
    }
    override fun onDestroy() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        guide?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null; guide = null
        super.onDestroy()
    }
}
