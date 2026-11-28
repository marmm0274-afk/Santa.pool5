package com.santa.pool5

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*
import kotlin.math.roundToInt

class SettingsPanelView(context:Context,private val settings:OverlaySettings,private val listener:Listener):ScrollView(context){
    interface Listener{
        fun changed();fun close();fun reset();fun clear();fun hideMain()
        fun saveProfile(slot:Int,name:String);fun loadProfile(slot:Int);fun nudge(dx:Float,dy:Float)
    }
    private val density=resources.displayMetrics.density
    private val root=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(10),dp(12),dp(10));background=bg(0xF21A140D.toInt(),0xFFFF861F.toInt(),15)}
    private val palette=intArrayOf(Color.RED,0xFFFF861F.toInt(),Color.WHITE,Color.CYAN,Color.MAGENTA,0xFF4285F4.toInt(),Color.GREEN,Color.YELLOW,Color.BLACK)
    init{isFillViewport=true;addView(root);build()}
    private fun dp(v:Int)=(v*density).toInt()
    private fun bg(color:Int,stroke:Int=0xFFFF861F.toInt(),radius:Int=10)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat();setStroke(dp(1),stroke)}
    private fun params()=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(5)}
    private fun row()=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;background=bg(0xA91B180D.toInt(),0xFF4B3217.toInt());setPadding(dp(7),dp(5),dp(7),dp(5))}
    private fun label(s:String,size:Float=13f)=TextView(context).apply{text=s;textSize=size;setTextColor(0xFFE8DDC8.toInt());gravity=Gravity.CENTER_VERTICAL}
    private fun button(s:String,action:()->Unit)=TextView(context).apply{text=s;textSize=14f;gravity=Gravity.CENTER;setTextColor(0xFFFFC65C.toInt());background=bg(0xFF17130D.toInt());setPadding(dp(9),dp(8),dp(9),dp(8));setOnClickListener{action()}}
    private fun section(s:String){root.addView(TextView(context).apply{text=s;textSize=15f;gravity=Gravity.RIGHT or Gravity.CENTER_VERTICAL;setTextColor(0xFFFF861F.toInt());setPadding(dp(5),dp(10),dp(5),dp(5))},params())}
    private fun addSlider(title:String,value:Float,minimum:Float,maximum:Float,step:Float=.1f,format:Int=1,set:(Float)->Unit){
        val box=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;background=bg(0xA91B180D.toInt(),0xFF4B3217.toInt());setPadding(dp(8),dp(5),dp(8),dp(5))}
        val head=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        val valueLabel=label(String.format(java.util.Locale.US,"%.${format}f",value),13f)
        head.addView(valueLabel,LinearLayout.LayoutParams(0,dp(34),1f));head.addView(label(title,13f),LinearLayout.LayoutParams(dp(145),dp(34)));box.addView(head)
        val count=((maximum-minimum)/step).roundToInt().coerceAtLeast(1)
        val seek=SeekBar(context).apply{max=count;progress=((value-minimum)/step).roundToInt().coerceIn(0,count);progressTintList=android.content.res.ColorStateList.valueOf(0xFF536A9F.toInt());thumbTintList=android.content.res.ColorStateList.valueOf(0xFF536A9F.toInt())}
        box.addView(seek);seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean){val v=minimum+p*step;valueLabel.text=String.format(java.util.Locale.US,"%.${format}f",v);if(user){set(v);listener.changed()}}
            override fun onStartTrackingTouch(s:SeekBar?){}
            override fun onStopTrackingTouch(s:SeekBar?){}
        });root.addView(box,params())
    }
    private fun addColor(title:String,set:(Int)->Unit){
        val r=row();val chips=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        palette.forEach{color->val chip=TextView(context).apply{background=bg(color,0xFFFF861F.toInt(),6)};chips.addView(chip,LinearLayout.LayoutParams(dp(23),dp(29)).apply{marginEnd=dp(3)});chip.setOnClickListener{set(color);listener.changed()}}
        r.addView(chips,LinearLayout.LayoutParams(0,dp(38),1f));r.addView(label(title),LinearLayout.LayoutParams(dp(120),dp(38)));root.addView(r,params())
    }
    private fun build(){
        val titleRow=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        titleRow.addView(button("×"){listener.close()},LinearLayout.LayoutParams(dp(42),dp(38)))
        titleRow.addView(label("إعدادات الخطوط",19f).apply{gravity=Gravity.CENTER;setTextColor(0xFFFFC65C.toInt())},LinearLayout.LayoutParams(0,dp(42),1f))
        root.addView(titleRow,params())
        section("دقة الخطوط والدوائر")
        addSlider("سُمك الخطوط الثلاثة",settings.lineWidthPx,.5f,16f,.5f,1){settings.lineWidthPx=it}
        addSlider("حجم الدائرة والمسافة بين الخطوط",settings.circleRadiusPx,2f,36f,.5f,1){settings.circleRadiusPx=it}
        addSlider("سُمك حدود الدوائر",settings.circleStrokeWidthPx,.5f,8f,.5f,1){settings.circleStrokeWidthPx=it}
        addSlider("سُمك حدود الإطار",settings.frameStrokeWidthPx,.5f,8f,.5f,1){settings.frameStrokeWidthPx=it}
        addSlider("شفافية الرسم",settings.opacity,.1f,1f,.05f,2){settings.opacity=it}
        section("أبعاد الإطار")
        addSlider("الهامش الأيسر",settings.marginLeftDp,0f,180f,1f,0){settings.marginLeftDp=it}
        addSlider("الهامش الأيمن",settings.marginRightDp,0f,180f,1f,0){settings.marginRightDp=it}
        addSlider("الهامش العلوي",settings.marginTopDp,0f,250f,1f,0){settings.marginTopDp=it}
        addSlider("الهامش السفلي",settings.marginBottomDp,0f,250f,1f,0){settings.marginBottomDp=it}
        section("الألوان")
        addColor("الخطان الخارجيان"){settings.sideLineColor=it}
        addColor("الخط الأوسط"){settings.centerLineColor=it}
        addColor("الدوائر"){settings.circleColor=it}
        addColor("حدود المستطيل"){settings.borderColor=it}
        section("السلوك والمظهر")
        addSlider("عدد ارتدادات N (حتى 3)",settings.bounceCount.toFloat(),1f,3f,1f,0){settings.bounceCount=it.toInt()}
        addSlider("حجم الأزرار",settings.toolbarScale,.55f,1.35f,.05f,2){settings.toolbarScale=it}
        val side=row();side.addView(button(if(settings.toolbarRight)"الأزرار في يمين الشاشة ✓" else "الأزرار في يسار الشاشة"){settings.toolbarRight=!settings.toolbarRight;listener.changed()});root.addView(side,params())
        val actionsRow=row();actionsRow.addView(button("إخفاء أو إظهار جميع محتويات الطبقة"){listener.hideMain()});actionsRow.addView(button("مسح جميع الخطوط"){listener.clear()});root.addView(actionsRow,params())
        section("الحفظ والتحميل");(1..ProfileStore.SLOT_COUNT).forEach{addProfileRow(it)}
        section("التحريك الدقيق")
        val pad=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER}
        val up=LinearLayout(context).apply{gravity=Gravity.CENTER};up.addView(button("↑"){listener.nudge(0f,-2f)});pad.addView(up)
        val mid=LinearLayout(context).apply{gravity=Gravity.CENTER};mid.addView(button("←"){listener.nudge(-2f,0f)});mid.addView(button("↓"){listener.nudge(0f,2f)});mid.addView(button("→"){listener.nudge(2f,0f)});pad.addView(mid);root.addView(pad,params())
        val bottom=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER};bottom.addView(button("إعادة الضبط"){listener.reset()});bottom.addView(button("إغلاق"){listener.close()});root.addView(bottom,params())
    }
    private fun addProfileRow(slot:Int){
        val r=row();val name=EditText(context).apply{setSingleLine(true);textSize=12f;setTextColor(Color.WHITE);setHintTextColor(0xFFB99B6B.toInt());hint=ProfileStore.defaultName(slot);setText(ProfileStore.getName(context,slot));background=bg(0xFF241D13.toInt());setPadding(dp(5),0,dp(5),0)}
        r.addView(name,LinearLayout.LayoutParams(0,dp(40),1f));r.addView(button("حفظ"){listener.saveProfile(slot,name.text.toString())});r.addView(button("تحميل"){listener.loadProfile(slot)});root.addView(r,params())
    }
}
