package com.example.buddy

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

class OverlayService : Service() {

    companion object {
        @Volatile
        var running = false
        const val ACTION_STOP = "com.example.buddy.STOP"
        private const val CHANNEL = "buddy"
    }

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var character: CharacterView? = null
    private var panel: LinearLayout? = null
    private var answerView: TextView? = null
    private var input: EditText? = null

    private val history = JSONArray()
    private var lastAnswer = "Привет! Спроси меня о чём угодно 🙂"

    private val idleRunnable = Runnable { character?.state = CharacterView.State.IDLE }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) {
            startAsForeground()
            wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            createCharacter()
            running = true
        }
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Помощник", NotificationManager.IMPORTANCE_LOW)
        )
        val stopPi = PendingIntent.getService(
            this, 0,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val openPi = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CHANNEL)
            .setContentTitle("Помощник включён")
            .setContentText("Нажми на персонажа, чтобы задать вопрос")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(openPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Выключить", stopPi)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    // ---------- персонаж ----------

    private fun createCharacter() {
        val size = dp(110)
        val cv = CharacterView(this)
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(8)
            y = dp(300)
        }

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        cv.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0
            var startY = 0
            var downX = 0f
            var downY = 0f
            var moved = false

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = lp.x; startY = lp.y
                        downX = e.rawX; downY = e.rawY
                        moved = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - downX
                        val dy = e.rawY - downY
                        if (abs(dx) > slop || abs(dy) > slop) moved = true
                        if (moved) {
                            lp.x = startX + dx.toInt()
                            lp.y = startY + dy.toInt()
                            wm.updateViewLayout(cv, lp)
                        }
                    }
                    MotionEvent.ACTION_UP -> if (!moved) togglePanel()
                }
                return true
            }
        })

        wm.addView(cv, lp)
        character = cv
    }

    // ---------- окошко вопроса/ответа ----------

    private fun togglePanel() {
        if (panel == null) showPanel() else hidePanel()
    }

    private class MaxHeightScroll(c: Context, val maxH: Int) : ScrollView(c) {
        override fun onMeasure(w: Int, h: Int) {
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
        }
    }

    private fun showPanel() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(0xF5FFFFFF.toInt())
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), 0x33000000)
            }
        }

        val answer = TextView(this).apply {
            text = lastAnswer
            textSize = 16f
            setTextColor(Color.BLACK)
            setTextIsSelectable(true)
        }
        val scroll = MaxHeightScroll(this, dp(220)).apply { addView(answer) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, -2))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val et = EditText(this).apply {
            hint = "Твой вопрос"
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEND
            setTextColor(Color.BLACK)
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) { send(); true } else false
            }
        }
        val sendBtn = Button(this).apply { text = "➤"; setOnClickListener { send() } }
        val closeBtn = Button(this).apply { text = "✕"; setOnClickListener { hidePanel() } }
        row.addView(et, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(sendBtn, LinearLayout.LayoutParams(dp(56), -2))
        row.addView(closeBtn, LinearLayout.LayoutParams(dp(56), -2))
        root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        val lp = WindowManager.LayoutParams(
            resources.displayMetrics.widthPixels - dp(24),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(56)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        }

        wm.addView(root, lp)
        panel = root
        answerView = answer
        input = et
        et.post { et.requestFocus() }
    }

    private fun hidePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
        answerView = null
        input = null
    }

    // ---------- запрос к Claude ----------

    private fun send() {
        val q = input?.text?.toString()?.trim().orEmpty()
        if (q.isEmpty()) return
        input?.setText("")

        val key = getSharedPreferences("prefs", 0).getString("api_key", "").orEmpty()
        if (key.isBlank()) {
            showAnswer("Сначала введи API-ключ в приложении.")
            return
        }

        history.put(JSONObject().put("role", "user").put("content", q))
        while (history.length() > 12) { history.remove(0); history.remove(0) }
        val snapshot = JSONArray(history.toString())

        handler.removeCallbacks(idleRunnable)
        character?.state = CharacterView.State.THINKING
        answerView?.text = "Думаю…"

        Thread {
            val result = runCatching { ClaudeClient.ask(key, snapshot) }
            handler.post {
                if (!running) return@post
                result.onSuccess { text ->
                    history.put(JSONObject().put("role", "assistant").put("content", text))
                    showAnswer(text)
                }.onFailure { e ->
                    history.remove(history.length() - 1)
                    showAnswer("Не получилось: ${e.message}")
                }
            }
        }.start()
    }

    private fun showAnswer(text: String) {
        lastAnswer = text
        answerView?.text = text
        character?.state = CharacterView.State.TALKING
        handler.removeCallbacks(idleRunnable)
        val ms = (text.length * 45L).coerceIn(1500L, 8000L)
        handler.postDelayed(idleRunnable, ms)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        hidePanel()
        character?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        character = null
        super.onDestroy()
    }
}
