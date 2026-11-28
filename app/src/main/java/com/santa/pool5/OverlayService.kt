package com.santa.pool5

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var reopenButton: Button? = null
    private var guide: GuideView? = null
    private var dragHandle: TextView? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var originX = 0f
    private var originY = 0f
    private var lineWidth = 4f
    private var circleRadius = 10f
    private var status: TextView? = null
    private var screenW = 0
    private var screenH = 0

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
        val metrics = resources.displayMetrics
        screenW = metrics.widthPixels
        screenH = metrics.heightPixels
        originX = screenW * 0.5f
        originY = screenH * 0.52f

        guide = GuideView()
        wm.addView(guide, overlayParams(true))

        // The guide itself is not touchable, so the pool game remains usable.
        // Only this small handle receives touch and can be dragged.
        dragHandle = TextView(this).apply {
            text = "⊙"
            textSize = 34f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setShadowLayer(5f, 0f, 0f, Color.BLACK)
            setOnTouchListener { view, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> true
                    MotionEvent.ACTION_MOVE -> {
                        val p = handleParams ?: return@setOnTouchListener true
                        val rawX = event.rawX
                        val rawY = event.rawY
                        val bounds = tableBounds()
                        originX = rawX.coerceIn(bounds[0], bounds[2])
                        originY = rawY.coerceIn(bounds[1], bounds[3])
                        p.x = (originX - dp(22)).toInt()
                        p.y = (originY - dp(22)).toInt()
                        wm.updateViewLayout(view, p)
                        guide?.invalidate()
                        true
                    }
                    MotionEvent.ACTION_UP -> true
                    else -> true
                }
            }
        }
        handleParams = overlayParams().apply {
            width = dp(44)
            height = dp(44)
            x = (originX - dp(22)).toInt()
            y = (originY - dp(22)).toInt()
        }
        wm.addView(dragHandle, handleParams)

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

        fun control(parent: LinearLayout, label: String, action: () -> Unit, translucent: Boolean = false) {
            parent.addView(Button(this).apply {
                text = label
                textSize = 14f
                minWidth = dp(150)
                setPadding(8, 5, 8, 5)
                if (translucent) {
                    setTextColor(Color.WHITE)
                    setBackgroundColor(0x66505050)
                    alpha = 0.78f
                }
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).apply {
                bottomMargin = dp(5)
            })
        }

        // كل أزرار التحكم مرتبة عموديًا، زر في كل سطر.
        control(box, "الخط −") { lineWidth = max(1.5f, lineWidth - 1f); refresh() }
        control(box, "الخط +") { lineWidth = min(16f, lineWidth + 1f); refresh() }
        control(box, "الدوائر −") { circleRadius = max(3f, circleRadius - 1.5f); refresh() }
        control(box, "الدوائر +") { circleRadius = min(28f, circleRadius + 1.5f); refresh() }
        control(box, "إعادة") {
            originX = screenW * 0.5f
            originY = screenH * 0.52f
            lineWidth = 4f
            circleRadius = 10f
            moveHandle()
            refresh()
        }
        control(box, "إخفاء القائمة", {
            val p = panel ?: return@control
            try { wm.removeView(p) } catch (_: Exception) {}
            panel = null
            reopenButton = Button(this).apply {
                text = "☰"
                textSize = 20f
                setTextColor(Color.WHITE)
                setBackgroundColor(0x55303030)
                alpha = 0.65f
                setOnClickListener {
                    val toggle = reopenButton
                    toggle?.let { try { wm.removeView(it) } catch (_: Exception) {} }
                    reopenButton = null
                    panel = box
                    wm.addView(box, overlayParams().apply { x = dp(8); y = dp(80) })
                }
            }
            wm.addView(reopenButton, overlayParams().apply {
                width = dp(52); height = dp(52); x = dp(8); y = dp(80)
            })
        }, translucent = true)
        control(box, "إغلاق") { stopSelf() }

        panel = box
        wm.addView(box, overlayParams().apply { x = dp(8); y = dp(80) })
        refresh()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    // Approximate play-surface bounds; all guide geometry is clamped inside it.
    private fun tableBounds(): FloatArray = floatArrayOf(
        screenW * 0.20f, screenH * 0.21f,
        screenW * 0.80f, screenH * 0.87f
    )

    private fun moveHandle() {
        val p = handleParams ?: return
        val h = dragHandle ?: return
        p.x = (originX - dp(22)).toInt()
        p.y = (originY - dp(22)).toInt()
        try { wm.updateViewLayout(h, p) } catch (_: Exception) {}
        guide?.invalidate()
    }

    private fun refresh() {
        status?.text = "اسحب ⊙ لتحريك الخطوط | سمك الخط: ${lineWidth.toInt()} | حجم الدائرة: ${circleRadius.toInt()}"
        guide?.invalidate()
    }

    private inner class GuideView : View(this@OverlayService) {
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            strokeCap = Paint.Cap.ROUND
        }
        private val pocket = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFD54F.toInt()
            style = Paint.Style.STROKE
        }
        private val center = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.CYAN
            style = Paint.Style.STROKE
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val b = tableBounds()
            val left = b[0]; val top = b[1]; val right = b[2]; val bottom = b[3]
            val midX = (left + right) / 2f
            val points = arrayOf(
                left to top, midX to top, right to top,
                left to bottom, midX to bottom, right to bottom
            )
            line.strokeWidth = lineWidth
            pocket.strokeWidth = max(2f, lineWidth * 0.65f)
            center.strokeWidth = max(2f, lineWidth * 0.7f)

            points.forEach { (x, y) ->
                canvas.drawLine(originX, originY, x, y, line)
                canvas.drawCircle(x, y, circleRadius, pocket)
            }
            canvas.drawCircle(originX, originY, circleRadius + 4f, center)
        }
    }

    override fun onDestroy() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        reopenButton?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        dragHandle?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        guide?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
        dragHandle = null
        guide = null
        super.onDestroy()
    }
}
