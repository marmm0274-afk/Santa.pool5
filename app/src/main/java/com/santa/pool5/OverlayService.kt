package com.santa.pool5

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class OverlayService:Service(),SettingsPanelView.Listener{
    companion object{private const val CHANNEL_ID="santa_pool_overlay";private const val NOTIFICATION_ID=5107;private const val SAVE_DELAY_MS=350L;const val ACTION_STOP="com.santa.pool5.STOP"}
    private lateinit var wm:WindowManager
    private lateinit var settings:OverlaySettings
    private var canvas:OverlayCanvasView?=null
    private var toolbar:LinearLayout?=null
    private var settingsPanel:SettingsPanelView?=null
    private var nudgePad:LinearLayout?=null
    private var collapsedButton:TextView?=null
    private var toolbarParams:WindowManager.LayoutParams?=null
    private var canvasParams:WindowManager.LayoutParams?=null
    private val handler=Handler(Looper.getMainLooper())
    private var settingsSaver:Runnable?=null
    private var nudgeRepeater:Runnable?=null
    private var nudgeStartedAt=0L
    private var overlayCollapsed=false
    private var toolbarHidden=false
    private var mainVisible=true
    private var modeBeforeSettings=OverlayCanvasView.Mode.MAIN
    private var lastDrawingMode=OverlayCanvasView.Mode.MAIN
    private var mainButton:TextView?=null
    private var qButton:TextView?=null
    private var bankButton:TextView?=null
    private var nButton:TextView?=null
    private var extraButton:TextView?=null
    private var undoButton:TextView?=null
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action==ACTION_STOP){stopSelf();return START_NOT_STICKY}
        if(Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY}
        if(canvas==null){settings=OverlaySettings.load(this);wm=getSystemService(WINDOW_SERVICE) as WindowManager;createNotificationChannel();startForeground(NOTIFICATION_ID,notification());createCanvas();createToolbar();createNudgePad();refreshButtons()}
        return START_STICKY
    }
    private fun dp(v:Float)=(v*resources.displayMetrics.density).roundToInt()
    private fun params(w:Int,h:Int,g:Int=Gravity.TOP or Gravity.START,focus:Boolean=false)=WindowManager.LayoutParams(w,h,if(Build.VERSION.SDK_INT>=26)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,(if(focus)0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=g}
    private fun bg(c:Int,stroke:Int=0xFFFF861F.toInt(),r:Int=10)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r.toFloat()).toFloat();setStroke(dp(1f),stroke)}
    private fun createNotificationChannel(){if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL_ID,"Santa Pool overlay",NotificationManager.IMPORTANCE_LOW))}
    private fun notification():Notification{
        val stop=PendingIntent.getService(this,0,Intent(this,OverlayService::class.java).setAction(ACTION_STOP),PendingIntent.FLAG_UPDATE_CURRENT or (if(Build.VERSION.SDK_INT>=23)PendingIntent.FLAG_IMMUTABLE else 0))
        val b=if(Build.VERSION.SDK_INT>=26)Notification.Builder(this,CHANNEL_ID)else Notification.Builder(this)
        return b.setSmallIcon(android.R.drawable.ic_menu_compass).setContentTitle("Santa Pool Tools").setContentText("أدوات الرسم العائمة تعمل").setOngoing(true).addAction(android.R.drawable.ic_media_pause,"إيقاف",stop).build()
    }
    private fun createCanvas(){val v=OverlayCanvasView(this,settings);canvas=v;v.onGeometryChanged={scheduleSettingsSave()};val p=params(-1,-1);p.flags=p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;canvasParams=p;wm.addView(v,p)}
    private fun button(text:String)=TextView(this).apply{textViewStyle(text)}
    private fun TextView.textViewStyle(text:String){this.text=text;textSize=14f;gravity=Gravity.CENTER;setTextColor(0xFFFFD18A.toInt());background=bg(0xE9161209.toInt(),0xFFFF861F.toInt(),8);isClickable=true;isFocusable=true;minHeight=dp(46f);minWidth=dp(48f)}
    private fun addTool(bar:LinearLayout,text:String,height:Int=38,action:()->Unit):TextView{
        val v=button(text)
        v.isHapticFeedbackEnabled=false
        v.setOnClickListener{action()}
        bar.addView(v,LinearLayout.LayoutParams(dp(48f),dp(height.toFloat())).apply{bottomMargin=dp(4f)})
        return v
    }
    private fun createToolbar(){
        val bar=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(dp(4f),dp(6f),dp(4f),dp(6f));background=bg(0xEA17120B.toInt(),0xFFFF861F.toInt(),12)}
        // Compact vertical toolbar matching the supplied reference: settings first.
        addTool(bar,"⚙"){toggleSettings()}
        addTool(bar,"N"){} // reserved for the next feature
        addTool(bar,"F"){toggleFineMovement()}
        addTool(bar,"Q"){} // reserved for the next feature
        addTool(bar,"☒"){canvas?.hideAimingLines();refreshButtons()}
        addTool(bar,"○"){toggleToolbarVisibility()}
        toolbar=bar
        val g=if(settings.toolbarRight)Gravity.RIGHT or Gravity.CENTER_VERTICAL else Gravity.LEFT or Gravity.CENTER_VERTICAL
        val p=params(dp(58f*settings.toolbarScale),-2,g);p.x=dp(5f);p.y=settings.toolbarY;toolbarParams=p;wm.addView(bar,p)
        applyToolbarScale()

    }
    private fun applyToolbarScale(){
        val s=settings.toolbarScale.coerceIn(.55f,1.35f)
        toolbar?.scaleX=s;toolbar?.scaleY=s
        // Keep a full-size touch window; scaling both the window and its view
        // made the visible buttons' hit area too small and offset.
        toolbarParams?.let{it.width=dp(58f);try{wm.updateViewLayout(toolbar,it)}catch(_:Exception){}}
    }
    private fun applyToolbarPosition(){toolbarParams?.let{it.gravity=if(settings.toolbarRight)Gravity.RIGHT or Gravity.CENTER_VERTICAL else Gravity.LEFT or Gravity.CENTER_VERTICAL;it.x=dp(5f);try{wm.updateViewLayout(toolbar,it)}catch(_:Exception){}}}
    private fun createNudgePad(){
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(dp(8f),dp(7f),dp(8f),dp(7f));background=bg(0xE9161209.toInt(),0xFFFF861F.toInt(),12)}
        panel.addView(TextView(this).apply{text="التحريك الدقيق";textSize=14f;gravity=Gravity.CENTER;setTextColor(0xFFFFB33B.toInt())},LinearLayout.LayoutParams(-1,dp(28f)))
        val grid=android.widget.GridLayout(this).apply{columnCount=3;rowCount=2;setPadding(dp(2f),dp(2f),dp(2f),dp(2f))}
        fun cell(s:String,dx:Float,dy:Float){val v=button(s);grid.addView(v,android.widget.GridLayout.LayoutParams().apply{width=dp(54f);height=dp(52f);setMargins(dp(3f),dp(3f),dp(3f),dp(3f))});v.setOnTouchListener{_,e->when(e.actionMasked){MotionEvent.ACTION_DOWN->{startNudge(dx,dy);true};MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{stopNudge();true};else->true}}}
        cell("↑",0f,-1f);cell("←",-1f,0f);cell("↓",0f,1f);cell("→",1f,0f)
        panel.addView(grid,LinearLayout.LayoutParams(-2,-2))
        nudgePad=panel;val p=params(-2,-2,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL);p.y=dp(80f);wm.addView(panel,p);panel.visibility=View.GONE
    }
    private fun startNudge(dx:Float,dy:Float){stopNudge();nudgeStartedAt=System.currentTimeMillis();val r=object:Runnable{override fun run(){canvas?.nudgeActivePoint(dp(dx).toFloat(),dp(dy).toFloat());handler.postDelayed(this,if(System.currentTimeMillis()-nudgeStartedAt<500)180 else 120)}};nudgeRepeater=r;handler.post(r)}
    private fun stopNudge(){nudgeRepeater?.let{handler.removeCallbacks(it)};nudgeRepeater=null}
    private fun toggleFineMovement(){
        val v=canvas?:return
        v.toggleLinesMovable()
        val active=v.areLinesMovable()
        // F off = freeze the drawing layer and pass all screen touches through.
        canvasParams?.let{p->
            if(active)p.flags=p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            else p.flags=p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            try{wm.updateViewLayout(v,p)}catch(_:Exception){}
        }
        nudgePad?.visibility=if(active)View.VISIBLE else View.GONE
        if(!active)stopNudge()
        refreshButtons()
    }
    private fun toggleToolbarVisibility(){
        toolbarHidden=!toolbarHidden
        if(toolbarHidden){
            toolbar?.visibility=View.GONE
            if(collapsedButton==null){val b=button("○");collapsedButton=b;val p=params(dp(38f),dp(38f),if(settings.toolbarRight)Gravity.RIGHT or Gravity.CENTER_VERTICAL else Gravity.LEFT or Gravity.CENTER_VERTICAL);p.x=dp(5f);wm.addView(b,p);b.setOnClickListener{toggleToolbarVisibility()}}
        }else{
            collapsedButton?.let{remove(it)};collapsedButton=null
            toolbar?.visibility=View.VISIBLE
        }
    }
    private fun toggleMode(m:OverlayCanvasView.Mode){if(m!=OverlayCanvasView.Mode.PASS_THROUGH)lastDrawingMode=m;canvas?.setMode(m);val p=canvasParams?:return;if(m==OverlayCanvasView.Mode.PASS_THROUGH)p.flags=p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else p.flags=p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv();try{wm.updateViewLayout(canvas,p)}catch(_:Exception){};refreshButtons()}
    private fun refreshButtons(){val m=canvas?.getMode();val on=0xFFFFB33B.toInt();val off=0xFFFFD18A.toInt();mainButton?.setTextColor(if(m==OverlayCanvasView.Mode.MAIN)on else off);qButton?.setTextColor(if(m==OverlayCanvasView.Mode.FREE_Q)on else off);bankButton?.setTextColor(if(m==OverlayCanvasView.Mode.BANK)on else off);toolbar?.let{bar->if(bar.childCount>2){val f=bar.getChildAt(2) as? TextView;f?.setTextColor(if(canvas?.areLinesMovable()==true)on else off)}}}
    private fun toggleSettings(){if(settingsPanel!=null){close();return};modeBeforeSettings=canvas?.getMode()?:OverlayCanvasView.Mode.MAIN;val panel=SettingsPanelView(this,settings,this);settingsPanel=panel
        // Keep the settings window compact so the table and aiming lines remain visible.
        val p=params(minOf(dp(260f),(resources.displayMetrics.widthPixels*.72f).roundToInt()),minOf((resources.displayMetrics.heightPixels*.62f).roundToInt(),dp(430f)),Gravity.CENTER,true)
        panel.scaleX=.86f;panel.scaleY=.86f
        panel.isClickable=true
        panel.isFocusable=true
        wm.addView(panel,p)
        // Re-apply the toolbar layout after showing the panel so the settings
        // control remains a reliable, single-tap target when the panel closes.
        toolbar?.let{v->toolbarParams?.let{tp->try{wm.updateViewLayout(v,tp)}catch(_:Exception){}}}
        canvasParams?.let{it.flags=it.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;try{wm.updateViewLayout(canvas,it)}catch(_:Exception){}}
    }
    private fun remove(v:View){try{wm.removeView(v)}catch(_:Exception){}}
    override fun changed(){settings.normalize();canvas?.setSettings(settings);applyToolbarScale();applyToolbarPosition();scheduleSettingsSave()}
    override fun close(){settingsPanel?.let{it.clearFocus();remove(it)};settingsPanel=null;settings.save(this);toggleMode(modeBeforeSettings)}
    override fun reset(){settings.copyFrom(OverlaySettings());canvas?.setSettings(settings);canvas?.clearDrawings();changed()}
    override fun clear(){canvas?.clearDrawings()}
    override fun hideMain(){mainVisible=!mainVisible;if(mainVisible)canvas?.showMainInterface()else canvas?.hideMainInterface()}
    override fun saveProfile(slot:Int,name:String){ProfileStore.save(this,slot,settings,name);settings.activeProfile=slot;canvas?.refreshProfileName(name,slot);scheduleSettingsSave();Toast.makeText(this,"تم حفظ البروفايل $slot",Toast.LENGTH_SHORT).show()}
    override fun loadProfile(slot:Int){if(ProfileStore.load(this,slot,settings)){canvas?.setSettings(settings);canvas?.refreshProfileName(ProfileStore.getName(this,slot),slot);changed();Toast.makeText(this,"تم تحميل البروفايل $slot",Toast.LENGTH_SHORT).show()}else Toast.makeText(this,"البروفايل فارغ",Toast.LENGTH_SHORT).show()}
        private fun scheduleSettingsSave(){settingsSaver?.let{handler.removeCallbacks(it)};val r=Runnable{settings.save(this)};settingsSaver=r;handler.postDelayed(r,SAVE_DELAY_MS)}
    private fun toggleOverlayCollapsed(){if(!overlayCollapsed){toolbar?.let{remove(it)};toolbar=null;overlayCollapsed=true;val b=button("☰");collapsedButton=b;val p=params(dp(46f),dp(46f),if(settings.toolbarRight)Gravity.RIGHT or Gravity.CENTER_VERTICAL else Gravity.LEFT or Gravity.CENTER_VERTICAL);p.x=dp(5f);wm.addView(b,p);b.setOnClickListener{toggleOverlayCollapsed()}}else{collapsedButton?.let{remove(it)};collapsedButton=null;overlayCollapsed=false;createToolbar();refreshButtons()}}
    override fun onDestroy(){stopNudge();settingsSaver?.let{handler.removeCallbacks(it)};settingsPanel?.let{remove(it)};nudgePad?.let{remove(it)};toolbar?.let{remove(it)};collapsedButton?.let{remove(it)};canvas?.let{remove(it)};try{if(Build.VERSION.SDK_INT>=24)stopForeground(STOP_FOREGROUND_REMOVE)else stopForeground(true)}catch(_:Exception){};super.onDestroy()}
}
