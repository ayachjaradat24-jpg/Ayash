package com.islamickbd.ime.data

import android.content.Context

class KeyboardPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("islamic_keyboard_prefs", Context.MODE_PRIVATE)

    fun getStyle(): String = prefs.getString(KEY_STYLE, "samsung") ?: "samsung"
    fun setStyle(style: String) = prefs.edit().putString(KEY_STYLE, style).apply()

    fun getBackgroundPreset(): String = prefs.getString(KEY_BG_PRESET, "light") ?: "light"
    fun setBackgroundPreset(preset: String) {
        prefs.edit()
            .putString(KEY_BG_PRESET, preset)
            .remove(KEY_BG_URI)
            .apply()
    }

    fun getBackgroundImageUri(): String? = prefs.getString(KEY_BG_URI, null)
    fun setBackgroundImageUri(uri: String) = prefs.edit().putString(KEY_BG_URI, uri).apply()

    companion object {
        private const val KEY_STYLE = "kbd_style"
        private const val KEY_BG_PRESET = "kbd_bg_preset"
        private const val KEY_BG_URI = "kbd_bg_uri"
    }
}