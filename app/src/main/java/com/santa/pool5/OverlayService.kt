package com.santa.pool5

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var reopenButton: Button? = null
    private var hiddenPanel: View? = null
    private var guide: GuideView? = null
    private var screenW = 0
    private var screenH = 0
    private var lineWidth = 4f
    private var circleRadius = 10f
    private var buttonSize = 114
    private var lineMoveMode = false
    private var tableEditMode = false
    private var rightButtons = true
    private var linesVisible = true
    private var lineColors = intArrayOf(0xFF00E5FF.toInt(), 0xFFFF00D4.toInt(), 0xFF4285F4.toInt(), 0xFF00E600.toInt())
    private val corners = arrayOf(floatArrayOf(0f,0f),floatArrayOf(0f,0f),floatArrayOf(0f,0f),floatArrayOf(0f,0f))
    private val lineEnds = Array(6) { floatArrayOf(0f,0f) }
    private val handles = mutableListOf<HandleView>()
    private val handleParams = mutableListOf<WindowManager.LayoutParams>()
    private var originX = 0f
    private var originY = 0f

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (panel == null) showOverlay()
        return START_STICKY
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun overlayParams(full: Boolean = false) = WindowManager.LayoutParams(
        if (full) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
        if (full) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            (if (full) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0) or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun bg(color: Int, stroke: Int = 0xFFFF861F.toInt(), radius: Int = 12): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke) }

    private fun showOverlay() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        screenW = resources.displayMetrics.widthPixels
        screenH = resources.displayMetrics.heightPixels
        resetTable()
        guide = GuideView()
        wm.addView(guide, overlayParams(true))
        createHandles()

        fun makeButton(text: String, height: Int = 42): TextView = TextView(this).apply {
            this.text = text; textSize = 15f; gravity = Gravity.CENTER
            setTextColor(0xFFFFD18A.toInt())
            background = bg(0xE91A140D.toInt(), 0xFFFF861F.toInt(), 9)
            isClickable = true; isFocusable = true
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(height)).apply { bottomMargin = dp(5) }
        }
        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(5), dp(7), dp(5), dp(7))
            background = bg(0xE9161209.toInt(), 0xFFFF861F.toInt(), 13)
        }
        val title = TextView(this).apply {
            text = "SANTA"; textSize = 11f; gravity = Gravity.CENTER
            setTextColor(0xFFFFB33B.toInt())
        }
        side.addView(title, LinearLayout.LayoutParams(dp(44), dp(22)))
        listOf("Q", "N", "↔", "↕", "↶", "×").forEachIndexed { index, letter ->
            val b = makeButton(letter, 39)
            side.addView(b)
            b.setOnClickListener { runQuickAction(index) }
        }
        val settings = makeButton("⚙", 42); side.addView(settings)
        val hide = makeButton("إخفاء", 38); side.addView(hide)
        panel = side
        val sideParams = overlayParams().apply {
            width = dp(54); height = WindowManager.LayoutParams.WRAP_CONTENT
            gravity = Gravity.CENTER_VERTICAL or Gravity.END; x = dp(7)
        }
        wm.addView(side, sideParams)
        hide.setOnClickListener { hideSideMenu() }
        settings.setOnClickListener { showSettingsDialog() }
        updateHandleModes()
    }

    private fun hideSideMenu() {
        hiddenPanel = panel
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
        if (reopenButton == null) {
            reopenButton = Button(this).apply {
                text = "☰"; textSize = 18f; setTextColor(0xFFFFD18A.toInt())
                background = bg(0xE9161209.toInt(), 0xFFFF861F.toInt(), 24)
            }
            val p = overlayParams().apply {
                width = dp(48); height = dp(48)
                gravity = Gravity.CENTER_VERTICAL or Gravity.END; x = dp(8)
            }
            wm.addView(reopenButton, p)
            reopenButton?.setOnClickListener {
                try { reopenButton?.let { v -> wm.removeView(v) } } catch (_: Exception) {}
                reopenButton = null
                hiddenPanel?.let { v ->
                    val p = overlayParams().apply { width = dp(54); height = WindowManager.LayoutParams.WRAP_CONTENT; gravity = Gravity.CENTER_VERTICAL or Gravity.END; x = dp(5) }
                    try { wm.addView(v, p); panel = v; hiddenPanel = null } catch (_: Exception) {}
                }
            }
        }
    }

    private fun showSettingsDialog() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = bg(0xF21A140D.toInt(), 0xFFFF861F.toInt(), 16)
        }
        content.addView(label("الإعدادات", 19f).apply {
            setTextColor(0xFFFFC65C.toInt())
        }, LinearLayout.LayoutParams(-1, dp(42)))

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }

        section(content, "التحكم في الخطوط والدوائر")
        hint(content, "غيّر الحجم بالسحب أو باستخدام + و −")
        settingRow(content, "سُمك الخطوط") { lineWidth = it.toFloat(); refreshGuide() }
        settingRow(content, "حجم الدوائر") { circleRadius = it.toFloat(); refreshGuide() }
        angleRow(content)

        section(content, "ألوان الخطوط")
        colorRow(content, "الخطوط الجانبية", 0)
        colorRow(content, "الخط الأوسط", 1)
        colorRow(content, "الخطوط الإضافية", 2)
        colorRow(content, "دوائر الأطراف", 3)

        section(content, "الحفظ والاسترجاع")
        val profiles = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        (1..3).forEach { slot ->
            val save = outlineButton("حفظ " + slot)
            val load = outlineButton("فتح " + slot)
            profiles.addView(save, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(4) })
            profiles.addView(load, LinearLayout.LayoutParams(0, dp(42), 1f))
            save.setOnClickListener { saveProfile(slot) }; load.setOnClickListener { loadProfile(slot) }
        }
        content.addView(profiles, rowParams())
        section(content, "تحريك دقيق")
        val nudge = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf("←", "↑", "↓", "→").forEachIndexed { index, symbol ->
            val move = outlineButton(symbol)
            nudge.addView(move, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(3) })
            move.setOnClickListener { nudgeAll(index) }
        }
        content.addView(nudge, rowParams())

        section(content, "أوضاع التحريك")
        val tableToggle = CheckBox(this).apply {
            text = "تحريك إطار الطاولة"
            textSize = 14f
            setTextColor(0xFFE8DDC8.toInt())
            buttonTintList = android.content.res.ColorStateList.valueOf(0xFFFF861F.toInt())
            isChecked = tableEditMode
        }
        content.addView(tableToggle, rowParams())
        tableToggle.setOnCheckedChangeListener { _, checked ->
            tableEditMode = checked
            updateHandleModes()
        }
        val lineToggle = CheckBox(this).apply {
            text = "تحريك نقطة بداية الخطوط"
            textSize = 14f
            setTextColor(0xFFE8DDC8.toInt())
            buttonTintList = android.content.res.ColorStateList.valueOf(0xFFFF861F.toInt())
            isChecked = lineMoveMode
        }
        content.addView(lineToggle, rowParams())
        lineToggle.setOnCheckedChangeListener { _, checked ->
            lineMoveMode = checked
            updateHandleModes()
        }

        val close = orangeButton("إغلاق")
        content.addView(close, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(8) })
        val p = overlayParams().apply {
            width = min(dp(270), (screenW * .72f).toInt())
            height = min((screenH * .80f).toInt(), dp(540))
            gravity = Gravity.CENTER
        }
        wm.addView(scroll, p)
        close.setOnClickListener { try { wm.removeView(scroll) } catch (_: Exception) {} }
    }

    private fun angleRow(parent: LinearLayout) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(0xA91B180D.toInt(),0xFF4B3217.toInt()); setPadding(dp(8),dp(5),dp(8),dp(4)) }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val value = label("0°",15f)
        head.addView(value, LinearLayout.LayoutParams(0,dp(38),1f))
        head.addView(label("زاوية الخطوط",15f), LinearLayout.LayoutParams(dp(125),dp(38)))
        box.addView(head)
        val seek = SeekBar(this).apply { max = 360; progressTintList = android.content.res.ColorStateList.valueOf(0xFF536A9F.toInt()); thumbTintList = android.content.res.ColorStateList.valueOf(0xFF536A9F.toInt()) }
        box.addView(seek)
        var previous = 0
        seek.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                value.text = p.toString() + "°"
                if (user) {
                    val delta = Math.toRadians((p - previous).toDouble())
                    val cs = kotlin.math.cos(delta).toFloat()
                    val sn = kotlin.math.sin(delta).toFloat()
                    for (pt in lineEnds) {
                        val dx = pt[0] - originX
                        val dy = pt[1] - originY
                        pt[0] = originX + dx * cs - dy * sn
                        pt[1] = originY + dx * sn + dy * cs
                    }
                    previous = p
                    updateHandlePositions()
                    refreshGuide()
                }
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        parent.addView(box,rowParams())
    }

    private fun showOverlayRefreshStatus() { /* menu values are recreated on next open */ }
    private fun resetTable() {
        corners[0] = floatArrayOf(screenW*.20f,screenH*.21f)
        corners[1] = floatArrayOf(screenW*.80f,screenH*.21f)
        corners[2] = floatArrayOf(screenW*.80f,screenH*.87f)
        corners[3] = floatArrayOf(screenW*.20f,screenH*.87f)
        originX = screenW*.5f; originY = screenH*.52f
        syncLineEnds()
    }
    private fun rowBase() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = bg(0xA91B180D.toInt(), 0xFF4B3217.toInt(), 10)
        setPadding(dp(6), dp(4), dp(6), dp(4))
    }
    private fun rowParams() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
    private fun label(textValue: String, size: Float) = TextView(this).apply {
        text = textValue; textSize = size; gravity = Gravity.CENTER
        setTextColor(0xFFE8DDC8.toInt())
    }
    private fun orangeButton(textValue: String) = TextView(this).apply {
        text = textValue; textSize = 15f; gravity = Gravity.CENTER
        setTextColor(Color.BLACK); background = bg(0xFFFF861F.toInt(), 0xFFFFA13B.toInt(), 10)
    }
    private fun outlineButton(textValue: String) = TextView(this).apply {
        text = textValue; textSize = 17f; gravity = Gravity.CENTER
        setTextColor(0xFFFFB33B.toInt()); background = bg(0xFF17130D.toInt(), 0xFFFF861F.toInt(), 10)
    }
    private fun section(parent: LinearLayout, textValue: String) {
        parent.addView(TextView(this).apply {
            text = textValue; textSize = 16f; gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setTextColor(0xFFFF861F.toInt()); setPadding(dp(5), dp(9), dp(5), dp(5))
        }, rowParams())
    }
    private fun hint(parent: LinearLayout, textValue: String) {
        parent.addView(TextView(this).apply {
            text = textValue; textSize = 13f; gravity = Gravity.RIGHT
            setTextColor(0xFFB99B6B.toInt()); setPadding(dp(5), dp(3), dp(5), dp(7))
        })
    }
    private fun settingRow(parent: LinearLayout, titleText: String, changed: (Int) -> Unit) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(0xA91B180D.toInt(),0xFF4B3217.toInt()); setPadding(dp(8),dp(5),dp(8),dp(4)) }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val plus = outlineButton("+"); val minus = outlineButton("−"); val value = label(if (titleText.contains("الخطوط")) lineWidth.toInt().toString() else circleRadius.toInt().toString(),15f)
        head.addView(plus, LinearLayout.LayoutParams(dp(40),dp(40)))
        head.addView(value, LinearLayout.LayoutParams(0,dp(40),1f))
        head.addView(minus, LinearLayout.LayoutParams(dp(40),dp(40)))
        head.addView(label(titleText,15f), LinearLayout.LayoutParams(dp(125),dp(40)))
        box.addView(head)
        val seek = SeekBar(this).apply { max = 30; progress = if (titleText.contains("الخطوط")) lineWidth.toInt() else circleRadius.toInt(); progressTintList = android.content.res.ColorStateList.valueOf(0xFF536A9F.toInt()); thumbTintList = android.content.res.ColorStateList.valueOf(0xFF536A9F.toInt()) }
        box.addView(seek)
        seek.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { val v=max(1,p); value.text=v.toString(); changed(v) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        plus.setOnClickListener { seek.progress=min(30,seek.progress+1) }; minus.setOnClickListener { seek.progress=max(1,seek.progress-1) }
        parent.addView(box,rowParams())
    }
    private fun colorRow(parent: LinearLayout, titleText: String, index: Int) {
        val row = rowBase()
        val colors = intArrayOf(0xFFFF2525.toInt(),0xFFFF861F.toInt(),0xFFFFF5E5.toInt(),0xFF00E5FF.toInt(),0xFFFF00D4.toInt(),0xFF4285F4.toInt(),0xFF00E600.toInt(),0xFF000000.toInt())
        val picker = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        colors.forEach { color ->
            val chip = TextView(this).apply { background = bg(color,0xFFFF861F.toInt(),7); text = ""; }
            picker.addView(chip, LinearLayout.LayoutParams(dp(24),dp(30)).apply { marginEnd = dp(3) })
            chip.setOnClickListener { lineColors[index] = color; refreshGuide() }
        }
        row.addView(picker, LinearLayout.LayoutParams(0,dp(42),1f))
        row.addView(label(titleText,15f), LinearLayout.LayoutParams(dp(135),dp(42)))
        parent.addView(row,rowParams())
    }

    private fun runQuickAction(action: Int) {
        when (action) {
            0 -> { linesVisible = true; syncLineEnds() }
            1 -> { linesVisible = true; for (pt in lineEnds) pt[0] = 2f * originX - pt[0] }
            2 -> { linesVisible = true; for (pt in lineEnds) pt[1] = 2f * originY - pt[1] }
            3 -> linesVisible = !linesVisible
            4 -> { resetTable(); linesVisible = true }
            5 -> { lineEnds.forEach { it[0] = originX; it[1] = originY }; linesVisible = false }
        }
        updateHandlePositions(); refreshGuide()
    }

    private fun saveProfile(slot: Int) {
        val e = getSharedPreferences("santa_profiles", MODE_PRIVATE).edit()
        e.putFloat("ox" + slot, originX).putFloat("oy" + slot, originY)
        e.putFloat("lw" + slot, lineWidth).putFloat("cr" + slot, circleRadius)
        for (i in corners.indices) { e.putFloat("cx" + slot + "_" + i, corners[i][0]); e.putFloat("cy" + slot + "_" + i, corners[i][1]) }
        for (i in lineEnds.indices) { e.putFloat("lx" + slot + "_" + i, lineEnds[i][0]); e.putFloat("ly" + slot + "_" + i, lineEnds[i][1]) }
        for (i in lineColors.indices) e.putInt("color" + slot + "_" + i, lineColors[i])
        e.putBoolean("visible" + slot, linesVisible).apply()
    }

    private fun loadProfile(slot: Int) {
        val p = getSharedPreferences("santa_profiles", MODE_PRIVATE)
        if (!p.contains("ox" + slot)) return
        originX = p.getFloat("ox" + slot, originX); originY = p.getFloat("oy" + slot, originY)
        lineWidth = p.getFloat("lw" + slot, lineWidth); circleRadius = p.getFloat("cr" + slot, circleRadius)
        for (i in corners.indices) { corners[i][0] = p.getFloat("cx" + slot + "_" + i, corners[i][0]); corners[i][1] = p.getFloat("cy" + slot + "_" + i, corners[i][1]) }
        for (i in lineEnds.indices) { lineEnds[i][0] = p.getFloat("lx" + slot + "_" + i, lineEnds[i][0]); lineEnds[i][1] = p.getFloat("ly" + slot + "_" + i, lineEnds[i][1]) }
        for (i in lineColors.indices) lineColors[i] = p.getInt("color" + slot + "_" + i, lineColors[i])
        linesVisible = p.getBoolean("visible" + slot, true)
        updateHandlePositions(); refreshGuide()
    }

    private fun nudgeAll(direction: Int) {
        val step = dp(2).toFloat()
        val dx = if (direction == 0) -step else if (direction == 3) step else 0f
        val dy = if (direction == 1) -step else if (direction == 2) step else 0f
        originX += dx; originY += dy
        lineEnds.forEach { it[0] += dx; it[1] += dy }
        corners.forEach { it[0] += dx; it[1] += dy }
        updateHandlePositions(); refreshGuide()
    }

    private fun syncLineEnds() {
        val topY=(corners[0][1]+corners[1][1])/2f; val bottomY=(corners[2][1]+corners[3][1])/2f
        val leftX=(corners[0][0]+corners[3][0])/2f; val rightX=(corners[1][0]+corners[2][0])/2f; val midX=(leftX+rightX)/2f
        val pts=arrayOf(floatArrayOf(corners[0][0],topY),floatArrayOf(midX,topY),floatArrayOf(corners[1][0],topY),floatArrayOf(corners[3][0],bottomY),floatArrayOf(midX,bottomY),floatArrayOf(corners[2][0],bottomY))
        for(i in pts.indices){ lineEnds[i][0]=pts[i][0]; lineEnds[i][1]=pts[i][1] }
    }
    private fun createHandles() {
        repeat(11) { index ->
            val h=HandleView(index).apply { text=if(index<4) "□" else if(index==10) "⊙" else "○"; textSize=if(index==10)27f else 22f; gravity=Gravity.CENTER; setTextColor(if(index<4)0xFFFFD54F.toInt() else Color.WHITE); setShadowLayer(5f,0f,0f,Color.BLACK) }
            val p=overlayParams().apply { width=dp(42); height=dp(42) }
            handles.add(h); handleParams.add(p); wm.addView(h,p)
            h.setOnTouchListener { _,event ->
                when(event.action){
                    MotionEvent.ACTION_DOWN -> true
                    MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP -> {
                        val x=event.rawX.coerceIn(0f,screenW.toFloat()); val y=event.rawY.coerceIn(0f,screenH.toFloat())
                        if(index in 4..9 && lineMoveMode) { lineEnds[index-4][0]=x; lineEnds[index-4][1]=y }
                        else if(index<4 && tableEditMode) {
                            when(index){
                                0->{corners[0][0]=x;corners[3][0]=x;corners[0][1]=y;corners[1][1]=y}
                                1->{corners[1][0]=x;corners[2][0]=x;corners[0][1]=y;corners[1][1]=y}
                                2->{corners[1][0]=x;corners[2][0]=x;corners[2][1]=y;corners[3][1]=y}
                                3->{corners[0][0]=x;corners[3][0]=x;corners[2][1]=y;corners[3][1]=y}
                            }; syncLineEnds()
                        } else if(index==10 && lineMoveMode){ originX=x; originY=y }
                        updateHandlePositions(); refreshGuide(); true
                    }
                    else -> true
                }
            }
        }
        updateHandlePositions()
    }
    private inner class HandleView(val index:Int):TextView(this@OverlayService)
    private fun updateHandlePositions(){
        if(handles.isEmpty())return
        for(i in handles.indices){
            val pt=when(i){in 0..3->corners[i];in 4..9->lineEnds[i-4];else->floatArrayOf(originX,originY)}
            val p=handleParams[i];p.x=(pt[0]-dp(21)).toInt();p.y=(pt[1]-dp(21)).toInt()
            try{wm.updateViewLayout(handles[i],p)}catch(_:Exception){}
        }
    }
    private fun updateHandleModes(){handles.forEachIndexed{i,h->h.visibility=when{ i<4&&tableEditMode->View.VISIBLE;i in 4..9&&lineMoveMode->View.VISIBLE;i==10&&lineMoveMode->View.VISIBLE;else->View.GONE }}}
    private fun refreshGuide(){guide?.invalidate()}
    private inner class GuideView:View(this@OverlayService){
        private val line=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;strokeCap=Paint.Cap.ROUND;style=Paint.Style.STROKE}
        private val frame=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=0xAA111111.toInt();strokeWidth=2f;style=Paint.Style.STROKE}
        private val pocket=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=0xFFFFD54F.toInt();style=Paint.Style.STROKE}
        private val center=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.CYAN;style=Paint.Style.STROKE}
        override fun onDraw(canvas:Canvas){
            super.onDraw(canvas); line.strokeWidth=lineWidth; pocket.strokeWidth=max(2f,lineWidth*.65f); center.strokeWidth=max(2f,lineWidth*.7f)
            val path=android.graphics.Path().apply{moveTo(corners[0][0],corners[0][1]);lineTo(corners[1][0],corners[1][1]);lineTo(corners[2][0],corners[2][1]);lineTo(corners[3][0],corners[3][1]);close()}
            canvas.drawPath(path,frame)
            if (linesVisible) {
                for(i in lineEnds.indices){line.color=lineColors[if(i==1||i==4)1 else 0];canvas.drawLine(originX,originY,lineEnds[i][0],lineEnds[i][1],line);pocket.color=lineColors[3];canvas.drawCircle(lineEnds[i][0],lineEnds[i][1],circleRadius,pocket)}
                center.color=lineColors[1];canvas.drawCircle(originX,originY,circleRadius+4f,center)
            }
        }
    }
    override fun onDestroy(){
        panel?.let{try{wm.removeView(it)}catch(_:Exception){}}
        reopenButton?.let{try{wm.removeView(it)}catch(_:Exception){}}
        handles.forEach{try{wm.removeView(it)}catch(_:Exception){}}
        guide?.let{try{wm.removeView(it)}catch(_:Exception){}}
        handles.clear();handleParams.clear();panel=null;guide=null
        super.onDestroy()
    }
}