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
    private var originX = 0f
    private var originY = 0f
    private var angleStep = 1f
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
            setPadding(8, 6, 8, 6)
            setBackgroundColor(0xE620242A.toInt())
        }
        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(4, 2, 4, 6)
        }
        box.addView(status)

        fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun control(parent: LinearLayout, label: String, action: () -> Unit) {
            parent.addView(Button(this).apply {
                text = label
                textSize = 13f
                minWidth = 42
                setPadding(4, 0, 4, 0)
                setOnClickListener { action() }
            })
        }

        val aimRow = row()
        control(aimRow, "↶") { angle -= angleStep; refresh() }
        control(aimRow, "↷") { angle += angleStep; refresh() }
        control(aimRow, "±1° / 5°") {
            angleStep = if (angleStep == 1f) 5f else 1f
            refresh()
        }
        control(aimRow, "إعادة") {
            angle = -90f
            length = 520f
            originX = 0f
            originY = 0f
            angleStep = 1f
            refresh()
        }
        box.addView(aimRow)

        val lengthRow = row()
        control(lengthRow, "طول −") { length = (length - 50f).coerceAtLeast(100f); refresh() }
        control(lengthRow, "طول +") { length = (length + 50f).coerceAtMost(1800f); refresh() }
        box.addView(lengthRow)

        val positionRow = row()
        control(positionRow, "◀") { originX -= 15f; refresh() }
        control(positionRow, "▶") { originX += 15f; refresh() }
        control(positionRow, "▲") { originY -= 15f; refresh() }
        control(positionRow, "▼") { originY += 15f; refresh() }
        control(positionRow, "إغلاق") { stopSelf() }
        box.addView(positionRow)

        panel = box
        wm.addView(box, overlayParams().apply { x = 8; y = 80 })
        refresh()
    }

    private fun refresh() {
        status?.text = "زاوية: ${angle.toInt()}°   |   طول: ${length.toInt()}   |   الأسهم لتحريك نقطة البداية"
        guide?.invalidate()
    }

    private inner class GuideView : View(this@OverlayService) {
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.YELLOW
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        private val cueBall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.RED
            style = Paint.Style.FILL
        }
        private val endpoint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.CYAN
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val centerMark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 2f
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val sx = width * 0.5f + originX
            val sy = height * 0.68f + originY
            val radians = Math.toRadians(angle.toDouble())
            val dx = cos(radians).toFloat()
            val dy = sin(radians).toFloat()
            val ex = sx + dx * length
            val ey = sy + dy * length

            canvas.drawLine(sx, sy, ex, ey, line)
            canvas.drawCircle(sx, sy, 12f, cueBall)
            canvas.drawCircle(ex, ey, 10f, endpoint)
            canvas.drawLine(sx - 18f, sy, sx + 18f, sy, centerMark)
            canvas.drawLine(sx, sy - 18f, sx, sy + 18f, centerMark)
        }
    }

    override fun onDestroy() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        guide?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
        guide = null
        super.onDestroy()
    }
}
