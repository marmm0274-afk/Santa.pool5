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

class MainActivity : Activity() {
    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 28, 24, 28)
        }
        root.addView(TextView(this).apply {
            text = "Santa Pool Tools\nأدوات مساعدة للتصويب"
            textSize = 24f
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "\nنسخة تجريبية: خط تصويب يدوي قابل للتدوير فوق اللعبة.\nكشف الكرات التلقائي وحساب الارتداد غير مضافين بعد."
            textSize = 16f
            gravity = Gravity.CENTER
        })
        root.addView(button("السماح بالظهور فوق التطبيقات") { requestOverlayPermission() })
        root.addView(button("تشغيل أدوات التصويب") {
            if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) startService(Intent(this, OverlayService::class.java))
            else requestOverlayPermission()
        })
        root.addView(button("إيقاف أدوات التصويب") { stopService(Intent(this, OverlayService::class.java)) })
        setContentView(root)
    }
    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }
}
