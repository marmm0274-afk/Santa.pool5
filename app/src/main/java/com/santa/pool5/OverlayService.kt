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
    private var guide: GuideView? = null
    private var screenW = 0
    private var screenH = 0
    private var lineWidth = 4f
    private var circleRadius = 10f
    private var buttonSize = 114
    private var lineMoveMode = false
    private var tableEditMode = false
    private var rightButtons = true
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

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg(0xE9161209.toInt(), 0xFFFF861F.toInt(), 18)
            setPadding(dp(8), dp(7), dp(8), dp(8))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        val close = TextView(this).apply {
            text = "×"; textSize = 25f; gravity = Gravity.CENTER
            setTextColor(0xFFFFB33B.toInt()); background = bg(0xFF21180D.toInt())
        }
        header.addView(close, LinearLayout.LayoutParams(dp(42), dp(42)))
        close.setOnClickListener { stopSelf() }
        val title = TextView(this).apply {
            text = "إعدادات الخطوط"; textSize = 20f; gravity = Gravity.CENTER
            setTextColor(0xFFFFC65C.toInt())
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(44), 1f))
        outer.addView(header)

        val scroll = ScrollView(this).apply { isFillViewport = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        outer.addView(scroll, LinearLayout.LayoutParams( dp(360), 0, 1f))

        section(content, "التحميل")
        hint(content, "بروفايل الأبعاد والألوان والأحجام وبقية الإعدادات")
        for (i in 1..5) {
            val row = rowBase()
            val action = orangeButton("تحميل")
            row.addView(action, LinearLayout.LayoutParams(dp(76), dp(42)))
            val label = label("بروفايل $i", 16f)
            row.addView(label, LinearLayout.LayoutParams(0, dp(42), 1f))
            content.addView(row, rowParams())
            action.setOnClickListener { refreshGuide() }
        }

        section(content, "الخطوط والدوائر")
        settingRow(content, "الخطوط الثلاثة") { value ->
            lineWidth = value.toFloat()
            refreshGuide()
        }
        settingRow(content, "حجم الدوائر") { value ->
            circleRadius = value.toFloat()
            refreshGuide()
        }
        colorRow(content, "الخطآن الخارجيان", 0)
        colorRow(content, "الخط الأوسط", 1)
        colorRow(content, "حدود المستطيل", 2)
        colorRow(content, "الدوائر", 3)

        section(content, "السلوك والمظهر")
        val checkRow = rowBase()
        val check = CheckBox(this).apply {
            text = "الأزرار في يمين الشاشة"; textSize = 15f
            setTextColor(0xFFEADFC8.toInt()); buttonTintList = android.content.res.ColorStateList.valueOf(0xFFFF861F.toInt())
            isChecked = rightButtons
        }
        check.setOnCheckedChangeListener { _, checked -> rightButtons = checked }
        checkRow.addView(check)
        content.addView(checkRow, rowParams())

        val sizeBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bg(0xB91A170D.toInt(), 0xFF513316.toInt())
            setPadding(dp(8), dp(7), dp(8), dp(7))
        }
        val sizeHead = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val plus = outlineButton("+")
        val minus = outlineButton("−")
        val number = label(buttonSize.toString(), 16f)
        sizeHead.addView(plus, LinearLayout.LayoutParams(dp(42), dp(42)))
        sizeHead.addView(number, LinearLayout.LayoutParams(0, dp(42), 1f))
        sizeHead.addView(minus, LinearLayout.LayoutParams(dp(42), dp(42)))
        sizeBox.addView(sizeHead)
        val seek = SeekBar(this).apply { max = 200; progress = buttonSize - 20; progressTintList = android.content.res.ColorStateList.valueOf(0xFF536A9F.toInt()); thumbTintList = android.content.res.ColorStateList.valueOf(0xFF536A9F.toInt()) }
        sizeBox.addView(seek)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { buttonSize = p + 20; number.text = buttonSize.toString() }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        plus.setOnClickListener { seek.progress = min(200, seek.progress + 1) }
        minus.setOnClickListener { seek.progress = max(0, seek.progress - 1) }
        content.addView(sizeBox, rowParams())

        val footer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; }
        val reset = orangeButton("إعادة الضبط")
        val clear = outlineButton("مسح الرسومات")
        footer.addView(reset, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(5) })
        footer.addView(clear, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(5) })
        outer.addView(footer)
        reset.setOnClickListener { lineWidth = 4f; circleRadius = 10f; buttonSize = 114; resetTable(); refreshGuide(); showOverlayRefreshStatus() }
        clear.setOnClickListener { resetTable(); refreshGuide() }

        panel = outer
        val params = overlayParams().apply {
            width = min(dp(390), (screenW * .78f).toInt())
            height = (screenH * .86f).toInt()
            gravity = Gravity.CENTER
        }
        wm.addView(outer, params)
        updateHandleModes()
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
                        if(index<4 && tableEditMode) {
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
    private fun updateHandleModes(){handles.forEachIndexed{i,h->h.visibility=when{ i<4&&tableEditMode->View.VISIBLE;i==10&&lineMoveMode->View.VISIBLE;else->View.GONE }}}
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
            for(i in lineEnds.indices){line.color=lineColors[if(i==1||i==4)1 else 0];canvas.drawLine(originX,originY,lineEnds[i][0],lineEnds[i][1],line);pocket.color=lineColors[3];canvas.drawCircle(lineEnds[i][0],lineEnds[i][1],circleRadius,pocket)}
            center.color=lineColors[1];canvas.drawCircle(originX,originY,circleRadius+4f,center)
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