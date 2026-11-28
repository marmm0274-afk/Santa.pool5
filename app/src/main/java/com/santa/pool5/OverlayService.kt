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
    private var status: TextView? = null
    private var screenW = 0
    private var screenH = 0
    private var lineWidth = 4f
    private var circleRadius = 10f
    private var lineMoveMode = false
    private var tableEditMode = false

    // Four corner handles keep the table straight and axis-aligned.
    // Six pocket points stay fixed on the table edges; only the center moves.
    private val corners = arrayOf(
        floatArrayOf(0f, 0f), floatArrayOf(0f, 0f),
        floatArrayOf(0f, 0f), floatArrayOf(0f, 0f)
    )
    private val lineEnds = Array(6) { floatArrayOf(0f, 0f) }
    private val handles = mutableListOf<HandleView>()
    private val handleParams = mutableListOf<WindowManager.LayoutParams>()
    private var originX = 0f
    private var originY = 0f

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
        screenW = resources.displayMetrics.widthPixels
        screenH = resources.displayMetrics.heightPixels
        corners[0] = floatArrayOf(screenW * .20f, screenH * .21f)
        corners[1] = floatArrayOf(screenW * .80f, screenH * .21f)
        corners[2] = floatArrayOf(screenW * .80f, screenH * .87f)
        corners[3] = floatArrayOf(screenW * .20f, screenH * .87f)
        originX = screenW * .5f
        originY = screenH * .52f
        syncLineEnds()

        guide = GuideView()
        wm.addView(guide, overlayParams(true))
        createHandles()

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

        fun control(label: String, translucent: Boolean = false, action: () -> Unit) {
            box.addView(Button(this).apply {
                text = label
                textSize = 14f
                minWidth = dp(150)
                setPadding(8, 5, 8, 5)
                if (translucent) {
                    setTextColor(Color.WHITE)
                    setBackgroundColor(0x66505050)
                    alpha = .78f
                }
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)).apply {
                bottomMargin = dp(4)
            })
        }

        control("ضبط الطربيزة") {
            tableEditMode = !tableEditMode
            if (tableEditMode) lineMoveMode = false
            updateHandleModes()
            refresh()
        }
        control("تحريك الخطوط") {
            lineMoveMode = !lineMoveMode
            if (lineMoveMode) tableEditMode = false
            updateHandleModes()
            refresh()
        }
        control("تثبيت الخطوط") {
            lineMoveMode = false
            tableEditMode = false
            updateHandleModes()
            refresh()
        }
        control("الخط −") { lineWidth = max(1.5f, lineWidth - 1f); refresh() }
        control("الخط +") { lineWidth = min(16f, lineWidth + 1f); refresh() }
        control("الدوائر −") { circleRadius = max(3f, circleRadius - 1.5f); refresh() }
        control("الدوائر +") { circleRadius = min(28f, circleRadius + 1.5f); refresh() }
        control("إعادة ضبط") {
            corners[0] = floatArrayOf(screenW * .20f, screenH * .21f)
            corners[1] = floatArrayOf(screenW * .80f, screenH * .21f)
            corners[2] = floatArrayOf(screenW * .80f, screenH * .87f)
            corners[3] = floatArrayOf(screenW * .20f, screenH * .87f)
            originX = screenW * .5f
            originY = screenH * .52f
            syncLineEnds()
            lineMoveMode = false
            tableEditMode = false
            updateHandlePositions()
            updateHandleModes()
            refresh()
        }
        control("إخفاء القائمة", translucent = true) {
            val p = panel ?: return@control
            try { wm.removeView(p) } catch (_: Exception) {}
            panel = null
            reopenButton = Button(this).apply {
                text = "☰"
                textSize = 20f
                setTextColor(Color.WHITE)
                setBackgroundColor(0x55303030)
                alpha = .65f
                setOnClickListener {
                    reopenButton?.let { try { wm.removeView(it) } catch (_: Exception) {} }
                    reopenButton = null
                    panel = box
                    wm.addView(box, overlayParams().apply { x = dp(8); y = dp(80) })
                }
            }
            wm.addView(reopenButton, overlayParams().apply {
                width = dp(52); height = dp(52); x = dp(8); y = dp(80)
            })
        }
        control("إغلاق") { stopSelf() }

        panel = box
        wm.addView(box, overlayParams().apply { x = dp(8); y = dp(80) })
        updateHandleModes()
        refresh()
    }

    private fun syncLineEnds() {
        val topY = (corners[0][1] + corners[1][1]) / 2f
        val bottomY = (corners[2][1] + corners[3][1]) / 2f
        val leftX = (corners[0][0] + corners[3][0]) / 2f
        val rightX = (corners[1][0] + corners[2][0]) / 2f
        val midX = (leftX + rightX) / 2f
        val pts = arrayOf(
            floatArrayOf(corners[0][0], topY), floatArrayOf(midX, topY),
            floatArrayOf(corners[1][0], topY), floatArrayOf(corners[3][0], bottomY),
            floatArrayOf(midX, bottomY), floatArrayOf(corners[2][0], bottomY)
        )
        for (i in pts.indices) {
            lineEnds[i][0] = pts[i][0]
            lineEnds[i][1] = pts[i][1]
        }
    }

    private fun createHandles() {
        // Handles 0..3 calibrate the table; only handle 10 moves the common
        // intersection point. Pocket circles are visual-only and fixed.
        repeat(11) { index ->
            val h = HandleView(index).apply {
                text = if (index < 4) "□" else if (index == 10) "⊙" else "○"
                textSize = if (index == 10) 27f else 22f
                gravity = Gravity.CENTER
                setTextColor(if (index < 4) 0xFFFFD54F.toInt() else Color.WHITE)
                setShadowLayer(5f, 0f, 0f, Color.BLACK)
            }
            val p = overlayParams().apply { width = dp(42); height = dp(42) }
            handles.add(h)
            handleParams.add(p)
            wm.addView(h, p)
            h.setOnTouchListener { view, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> true
                    MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                        val x = event.rawX.coerceIn(0f, screenW.toFloat())
                        val y = event.rawY.coerceIn(0f, screenH.toFloat())
                        if (index < 4 && tableEditMode) {
                            // Keep the table straight and axis-aligned; never skew or rotate it.
                            when (index) {
                                0 -> {
                                    corners[0][0] = x; corners[3][0] = x
                                    corners[0][1] = y; corners[1][1] = y
                                }
                                1 -> {
                                    corners[1][0] = x; corners[2][0] = x
                                    corners[0][1] = y; corners[1][1] = y
                                }
                                2 -> {
                                    corners[1][0] = x; corners[2][0] = x
                                    corners[2][1] = y; corners[3][1] = y
                                }
                                3 -> {
                                    corners[0][0] = x; corners[3][0] = x
                                    corners[2][1] = y; corners[3][1] = y
                                }
                            }
                            syncLineEnds()
                        } else if (index == 10 && lineMoveMode) {
                            // Pocket circles remain fixed; move every guide line together.
                            originX = x
                            originY = y
                        }
                        updateHandlePositions()
                        guide?.invalidate()
                        true
                    }
                    else -> true
                }
            }
        }
        updateHandlePositions()
    }

    private inner class HandleView(val index: Int) : TextView(this@OverlayService)

    private fun updateHandlePositions() {
        if (handles.isEmpty()) return
        for (i in handles.indices) {
            val pt = when (i) {
                in 0..3 -> corners[i]
                in 4..9 -> lineEnds[i - 4]
                else -> floatArrayOf(originX, originY)
            }
            val p = handleParams[i]
            p.x = (pt[0] - dp(21)).toInt()
            p.y = (pt[1] - dp(21)).toInt()
            try { wm.updateViewLayout(handles[i], p) } catch (_: Exception) {}
        }
    }

    private fun updateHandleModes() {
        handles.forEachIndexed { i, h ->
            h.visibility = when {
                i < 4 && tableEditMode -> View.VISIBLE
                i == 10 && lineMoveMode -> View.VISIBLE
                else -> View.GONE
            }
        }
    }

    private fun refresh() {
        status?.text = when {
            tableEditMode -> "اسحب المربعات الصفراء لضبط أركان الطربيزة"
            lineMoveMode -> "اسحب الدائرة الوسطى لتحريك كل الخطوط معًا؛ دوائر الجيوب ثابتة"
            else -> "الخطوط مثبتة | اضغط تحريك الخطوط للتعديل أو ضبط الطربيزة"
        } + " | سمك: ${lineWidth.toInt()} | الدوائر: ${circleRadius.toInt()}"
        guide?.invalidate()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private inner class GuideView : View(this@OverlayService) {
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        private val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xAA111111.toInt()
            strokeWidth = 2f
            style = Paint.Style.STROKE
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
            line.strokeWidth = lineWidth
            pocket.strokeWidth = max(2f, lineWidth * .65f)
            center.strokeWidth = max(2f, lineWidth * .7f)
            val path = android.graphics.Path().apply {
                moveTo(corners[0][0], corners[0][1])
                lineTo(corners[1][0], corners[1][1])
                lineTo(corners[2][0], corners[2][1])
                lineTo(corners[3][0], corners[3][1])
                close()
            }
            canvas.drawPath(path, frame)
            for (i in lineEnds.indices) {
                canvas.drawLine(originX, originY, lineEnds[i][0], lineEnds[i][1], line)
                canvas.drawCircle(lineEnds[i][0], lineEnds[i][1], circleRadius, pocket)
            }
            canvas.drawCircle(originX, originY, circleRadius + 4f, center)
        }
    }

    override fun onDestroy() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        reopenButton?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        handles.forEach { try { wm.removeView(it) } catch (_: Exception) {} }
        guide?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        handles.clear()
        handleParams.clear()
        panel = null
        guide = null
        super.onDestroy()
    }
}