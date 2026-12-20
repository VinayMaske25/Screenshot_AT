package com.example.assistivescreenshot

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import android.widget.Toast
import kotlin.math.abs

class AssistiveTouchService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())

    private var bubble: ImageView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var slop = 0
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false

    // Fires after the bubble has been held for HOLD_MS without moving
    private val holdRunnable = Runnable {
        bubble?.let { b ->
            b.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            b.alpha = 0f // hide the bubble so it does not appear in the screenshot
            val delay = prefs.getInt(KEY_DELAY_MS, 0).toLong()
            handler.postDelayed({
                takeScreenshot()
                handler.postDelayed({ bubble?.alpha = 1f }, 400)
            }, delay)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(this)
        slop = ViewConfiguration.get(this).scaledTouchSlop
        applySettings()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (::prefs.isInitialized) prefs.unregisterOnSharedPreferenceChangeListener(this)
        removeBubble()
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(p: SharedPreferences?, key: String?) {
        handler.post { applySettings() }
    }

    private fun applySettings() {
        if (!prefs.getBoolean(KEY_ACTIVE, true)) {
            removeBubble()
            return
        }
        val size = dp(prefs.getInt(KEY_SIZE_DP, 56))
        val params = lp
        if (bubble == null || params == null) {
            addBubble(size)
            return
        }
        params.width = size
        params.height = size
        bubble?.setPadding(size / 4, size / 4, size / 4, size / 4)
        bubble?.let { wm.updateViewLayout(it, params) }
    }

    private fun addBubble(size: Int) {
        val view = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_camera)
            setColorFilter(Color.WHITE)
            setPadding(size / 4, size / 4, size / 4, size / 4)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC1E88E5.toInt())
                setStroke(dp(2), Color.WHITE)
            }
            setOnTouchListener { _, e -> onTouch(e) }
        }
        val params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = dp(200)
        }
        lp = params
        bubble = view
        wm.addView(view, params)
    }

    private fun onTouch(e: MotionEvent): Boolean {
        val params = lp ?: return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = e.rawX
                downRawY = e.rawY
                startX = params.x
                startY = params.y
                dragging = false
                handler.postDelayed(holdRunnable, HOLD_MS)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downRawX
                val dy = e.rawY - downRawY
                if (!dragging && (abs(dx) > slop || abs(dy) > slop)) {
                    dragging = true
                    handler.removeCallbacks(holdRunnable) // moving cancels the hold
                }
                if (dragging) {
                    params.x = startX + dx.toInt()
                    params.y = startY + dy.toInt()
                    bubble?.let { wm.updateViewLayout(it, params) }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(holdRunnable)
            }
        }
        return true
    }

    private fun takeScreenshot() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            Toast.makeText(this, if (ok) "Screenshot taken" else "Screenshot failed", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Screenshots need Android 9 or newer", Toast.LENGTH_LONG).show()
        }
    }

    private fun removeBubble() {
        handler.removeCallbacks(holdRunnable)
        bubble?.let { wm.removeViewImmediate(it) }
        bubble = null
        lp = null
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val PREFS = "assistive_prefs"
        const val KEY_ACTIVE = "active"
        const val KEY_SIZE_DP = "size_dp"
        const val KEY_DELAY_MS = "delay_ms"
        const val HOLD_MS = 1000L
    }
}
