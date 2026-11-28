package com.santa.pool5

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity:Activity(){
    private fun button(label:String,action:()->Unit)=Button(this).apply{this.text=label;setOnClickListener{action()}}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(24,24,24,24)}
        root.addView(TextView(this).apply{text="Santa Pool Tools";textSize=25f;gravity=Gravity.CENTER},LinearLayout.LayoutParams(-1,-2))
        root.addView(TextView(this).apply{text="أدوات التصويب والرسم العائمة";textSize=17f;gravity=Gravity.CENTER;setPadding(0,8,0,20)},LinearLayout.LayoutParams(-1,-2))
        root.addView(button("السماح بالظهور فوق التطبيقات"){requestOverlayPermission()},LinearLayout.LayoutParams(-1,-2))
        root.addView(button("تشغيل الطبقة العائمة"){startOverlay()},LinearLayout.LayoutParams(-1,-2))
        root.addView(button("إيقاف الطبقة"){stopService(Intent(this,OverlayService::class.java));Toast.makeText(this,"تم إيقاف الطبقة",Toast.LENGTH_SHORT).show()},LinearLayout.LayoutParams(-1,-2))
        setContentView(root)
    }
    private fun startOverlay(){
        if(Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(this)){requestOverlayPermission();return}
        val i=Intent(this,OverlayService::class.java)
        if(Build.VERSION.SDK_INT>=26)startForegroundService(i)else startService(i)
    }
    private fun requestOverlayPermission(){if(Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(this))startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}
}
