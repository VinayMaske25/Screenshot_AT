package com.example.assistivescreenshot

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = getSharedPreferences(AssistiveTouchService.PREFS, MODE_PRIVATE)

        // Mode
        val active = prefs.getBoolean(AssistiveTouchService.KEY_ACTIVE, true)
        findViewById<RadioButton>(R.id.rbActive).isChecked = active
        findViewById<RadioButton>(R.id.rbInactive).isChecked = !active
        findViewById<RadioGroup>(R.id.modeGroup).setOnCheckedChangeListener { _, id ->
            prefs.edit().putBoolean(AssistiveTouchService.KEY_ACTIVE, id == R.id.rbActive).apply()
            refreshStatus()
        }

        // Icon size: 40 to 100 dp
        val txtSize = findViewById<TextView>(R.id.txtSize)
        val seekSize = findViewById<SeekBar>(R.id.seekSize)
        seekSize.max = 60
        seekSize.progress = prefs.getInt(AssistiveTouchService.KEY_SIZE_DP, 56) - 40
        txtSize.text = "Icon size: ${seekSize.progress + 40} dp"
        seekSize.onChange { p ->
            val dp = p + 40
            txtSize.text = "Icon size: $dp dp"
            prefs.edit().putInt(AssistiveTouchService.KEY_SIZE_DP, dp).apply()
        }

        // Screenshot delay: 0 to 5 seconds in 0.5 s steps
        val txtDelay = findViewById<TextView>(R.id.txtDelay)
        val seekDelay = findViewById<SeekBar>(R.id.seekDelay)
        seekDelay.max = 10
        seekDelay.progress = prefs.getInt(AssistiveTouchService.KEY_DELAY_MS, 0) / 500
        txtDelay.text = "Screenshot delay: ${"%.1f".format(seekDelay.progress * 0.5)} s"
        seekDelay.onChange { p ->
            txtDelay.text = "Screenshot delay: ${"%.1f".format(p * 0.5)} s"
            prefs.edit().putInt(AssistiveTouchService.KEY_DELAY_MS, p * 500).apply()
        }

        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )?.contains("$packageName/${AssistiveTouchService::class.java.name}") == true
        val active = prefs.getBoolean(AssistiveTouchService.KEY_ACTIVE, true)
        findViewById<TextView>(R.id.txtStatus).text = when {
            !enabled -> "Status: service OFF. Tap the button below and turn on \"Assistive Screenshot\"."
            active -> "Status: ON. The round button is showing."
            else -> "Status: INACTIVE. The round button is hidden."
        }
    }

    private fun SeekBar.onChange(block: (Int) -> Unit) {
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) = block(p)
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
    }
}
