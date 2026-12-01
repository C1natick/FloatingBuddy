package com.example.buddy

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var toggle: Button
    private lateinit var keyField: EditText
    private lateinit var status: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(64), dp(24), dp(24))
        }

        val title = TextView(this).apply {
            text = "Плавающий помощник"
            textSize = 24f
            gravity = Gravity.CENTER
        }
        keyField = EditText(this).apply {
            hint = "API-ключ Claude (sk-ant-...)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(getSharedPreferences("prefs", 0).getString("api_key", ""))
        }
        toggle = Button(this).apply { textSize = 20f }
        status = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
        }

        root.addView(title, LinearLayout.LayoutParams(-1, -2))
        root.addView(keyField, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(32) })
        root.addView(toggle, LinearLayout.LayoutParams(-1, dp(72)).apply { topMargin = dp(24) })
        root.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        setContentView(root)

        toggle.setOnClickListener { onToggle() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        if (OverlayService.running) {
            toggle.text = "Выключить"
            status.text = "Помощник включён"
        } else {
            toggle.text = "Включить"
            status.text = "Помощник выключен"
        }
    }

    private fun onToggle() {
        val svc = Intent(this, OverlayService::class.java)

        if (OverlayService.running) {
            svc.action = OverlayService.ACTION_STOP
            startService(svc)
            Handler(Looper.getMainLooper()).postDelayed({ refresh() }, 400)
            return
        }

        val key = keyField.text.toString().trim()
        if (key.isEmpty()) {
            Toast.makeText(this, "Вставь API-ключ", Toast.LENGTH_SHORT).show()
            return
        }
        getSharedPreferences("prefs", 0).edit().putString("api_key", key).apply()

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Разреши «Поверх других приложений» и нажми снова", Toast.LENGTH_LONG).show()
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        startForegroundService(svc)
        Handler(Looper.getMainLooper()).postDelayed({ refresh() }, 400)
    }
}
