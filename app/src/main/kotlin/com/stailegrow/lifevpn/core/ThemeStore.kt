package com.stailegrow.lifevpn.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Выбранная палитра — Android-аналог EnvironmentValues.palette на macOS,
 * только хранится ещё и на диске (SharedPreferences), а не только в памяти
 * окна: тема должна пережить перезапуск приложения. Сама палитра по id
 * резолвится в ui/theme (см. Palette.kt, LocalPalette в Theme.kt) — этот
 * объект в core намеренно ничего не знает про Compose и про сами цвета.
 */
object ThemeStore {
    private const val PREFS_NAME = "max_strike_theme"
    private const val KEY_PALETTE_ID = "palette_id"
    private const val KEY_LIFE_APPLIED = "life_applied"
    private const val KEY_HOLIDAY_APPLIED = "holiday_3_3_1_applied"
    private const val KEY_PRE_HOLIDAY = "palette_before_holiday_3_3_1"
    const val DEFAULT_PALETTE_ID = "holiday"

    private var prefs: SharedPreferences? = null

    private val _paletteId = MutableStateFlow(DEFAULT_PALETTE_ID)
    val paletteId: StateFlow<String> = _paletteId.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = store
        // A one-time seasonal migration for 3.3.1, preserving the previous choice.
        val saved = store.getString(KEY_PALETTE_ID, null)
        val applied = store.getBoolean(KEY_HOLIDAY_APPLIED, false)
        val id = initialPalette(saved, applied)
        if (!applied || saved != id || !store.getBoolean(KEY_LIFE_APPLIED, false)) {
            val editor = store.edit().putString(KEY_PALETTE_ID, id)
                .putBoolean(KEY_HOLIDAY_APPLIED, true).putBoolean(KEY_LIFE_APPLIED, true)
            if (!applied && saved != null) editor.putString(KEY_PRE_HOLIDAY, normalize(saved))
            editor.apply()
        }
        _paletteId.value = id
    }

    internal fun initialPalette(saved: String?, holidayApplied: Boolean): String =
        if (!holidayApplied) DEFAULT_PALETTE_ID else normalize(saved)

    internal fun normalize(id: String?): String = when (id) {
        "life", "panel", "amber" -> "life"
        "amoled", "night", "amethyst", "lagoon" -> "amoled"
        "peach", "sky", "mint", "lavender" -> "peach"
        "rose" -> "rose"
        "holiday" -> "holiday"
        else -> "life"
    }

    fun select(id: String) {
        val normalized = normalize(id)
        _paletteId.value = normalized
        prefs?.edit()?.putString(KEY_PALETTE_ID, normalized)?.apply()
    }
}
