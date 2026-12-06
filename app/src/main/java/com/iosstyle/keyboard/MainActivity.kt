package com.iosstyle.keyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val prefs = getSharedPreferences("ios_kb", Context.MODE_PRIVATE)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(40), dp(20), dp(20))

        val title = TextView(this)
        title.text = "iOS Style Keyboard"
        title.textSize = 24f
        root.addView(title)

        val guide = TextView(this)
        guide.text = "Bước 1: Bật bàn phím trong Cài đặt.\nBước 2: Chọn bàn phím này làm bàn phím đang dùng."
        guide.setPadding(0, dp(12), 0, dp(12))
        root.addView(guide)

        val b1 = Button(this)
        b1.text = "1. Bật bàn phím"
        b1.setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        root.addView(b1)

        val b2 = Button(this)
        b2.text = "2. Chọn bàn phím"
        b2.setOnClickListener {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
        root.addView(b2)

        fun sw(label: String, key: String): Switch {
            val s = Switch(this)
            s.text = label
            s.isChecked = prefs.getBoolean(key, true)
            s.setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean(key, v).apply() }
            s.setPadding(0, dp(12), 0, dp(12))
            return s
        }
        root.addView(sw("Âm thanh phím", "sound"))
        root.addView(sw("Rung khi gõ", "haptic"))

        val test = EditText(this)
        test.hint = "Gõ thử tại đây..."
        root.addView(test)

        setContentView(root)
    }
}
