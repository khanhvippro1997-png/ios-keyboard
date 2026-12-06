package com.iosstyle.keyboard

import android.content.Context

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("ios_kb", Context.MODE_PRIVATE)
    fun sound(c: Context) = p(c).getBoolean("sound", true)
    fun haptic(c: Context) = p(c).getBoolean("haptic", true)
    fun vi(c: Context) = p(c).getBoolean("vi", true)
    fun setVi(c: Context, v: Boolean) = p(c).edit().putBoolean("vi", v).apply()
}
