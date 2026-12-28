package com.stailegrow.lifevpn.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Палитра приложения — Life VPN 2.0. Та же роль-ориентированная модель,
 * что и в 1.0 (см. Theme.kt / LocalPalette), только сами цвета теперь
 * четыре сохранённые темы Life, Life night, Персик и Роза. Экраны по-прежнему не знают конкретных
 * цветов, только роли — смена темы ничего не требует от разметки.
 */
data class Palette(
    val id: String,
    val nameRU: String,
    val nameEN: String,

    val background: Color,
    val card: Color,
    val cardBorder: Color,

    val accentStart: Color,
    val accentEnd: Color,
    val idleRing: Color,

    val textPrimary: Color,
    val textSecondary: Color,

    val good: Color,
    val warn: Color,
    val bad: Color,

    // Пятна живого фона (см. AppBackground.kt) — своя тройка цветов на тему.
    val blob1: Color,
    val blob2: Color,
    val blob3: Color,

    /** Тёмная тема (Ночь/AMOLED) — влияет на выбор базовой Material-схемы
     *  в Theme.kt (darkColorScheme vs lightColorScheme) для ролей, которые
     *  палитра явно не переопределяет. */
    val isDark: Boolean = false,
    val accentText: Color? = null,
    val connectedAccentEnd: Color? = null,
    val onAccent: Color? = null,
) {
    val name: String get() = nameRU
    val accent: Color get() = accentText ?: accentStart
    // Preserve bright decorative/status fills but use appropriate foregrounds
    // for the small status captions in the darker light palettes.
    val goodText: Color get() = if (isDark) good else Color(0xFF15593D)
    val warnText: Color get() = if (isDark) warn else Color(0xFF73460F)
    val badText: Color get() = if (isDark) bad else Color(0xFF8A2842)

    /** Absolute alpha (not a modifier on the whole subtree); RGB/gradients stay untouched. */
    fun glassFill(solid: Boolean = false): Color = card.copy(alpha = if (solid) 1f else if (isDark) 0.20f else 0.16f)
    val glassEdge: Color get() = Color.White.copy(alpha = if (isDark) 0.15f else 0.70f)

    companion object {
        val peach = Palette(
            id = "peach", nameRU = "Персик", nameEN = "Peach",
            background = Color(0xFFEAD5C2), card = Color(0xB3FFFFFF), cardBorder = Color(0x80FFFFFF),
            accentStart = Color(0xFFF0B583), accentEnd = Color(0xFFF6CDA3), idleRing = Color(0x3352453C),
            textPrimary = Color(0xFF564A3E), textSecondary = Color(0xFF5C4C41),
            good = Color(0xFF8FD9BE), warn = Color(0xFFF3C696), bad = Color(0xFFF3A3AE),
            blob1 = Color(0xFFE3C4A5), blob2 = Color(0xFFE5B9B0), blob3 = Color(0xFFE7D6AB),
            accentText = Color(0xFF863C13),
        )

        /** Розовая тема остаётся в списке выбора, но не служит темой по умолчанию. */
        val rose = Palette(
            id = "rose", nameRU = "Роза", nameEN = "Rose",
            background = Color(0xFFEBD1DF), card = Color(0xB3FFFFFF), cardBorder = Color(0x80FFFFFF),
            accentStart = Color(0xFFEEA6C1), accentEnd = Color(0xFFF3BFD4), idleRing = Color(0x3352414A),
            textPrimary = Color(0xFF564650), textSecondary = Color(0xFF5B4654),
            good = Color(0xFF8FD9BE), warn = Color(0xFFF3C696), bad = Color(0xFFF3A3AE),
            blob1 = Color(0xFFE5BCD2), blob2 = Color(0xFFE2B8C2), blob3 = Color(0xFFE8D1AC),
            accentText = Color(0xFF843456),
        )

        /** «Life night» — настоящий чёрный фон под AMOLED-экраны (экономия
         *  батареи) с нежными акцентами, как в macOS-версии. Идентификатор
         *  остался прежним, «amoled», — от него зависят сохранённый выбор и
         *  чёрная кнопка в покое (см. ConnectSlab). */
        val amoled = Palette(
            id = "amoled", nameRU = "Life night", nameEN = "Life night",
            background = Color(0xFF000000), card = Color(0xFF121214), cardBorder = Color(0x26FFFFFF),
            accentStart = Color(0xFF9AC2F2), accentEnd = Color(0xFFC2AEF7), idleRing = Color(0x33FFFFFF),
            textPrimary = Color(0xFFF5F6FA), textSecondary = Color(0xFF8C8F9C),
            good = Color(0xFF7FD9B8), warn = Color(0xFFF0C283), bad = Color(0xFFF08FA0),
            blob1 = Color(0xFF121722), blob2 = Color(0xFF17121F), blob3 = Color(0xFF0F1A18),
            isDark = true,
        )

        /** «Life» — основная тема с версии 3.0, в цветах панели управления
         *  серверами Life Panel и macOS-клиента: тёплый почти чёрный фон,
         *  коричневатые карточки и оранжевый акцент. */
        val life = Palette(
            id = "life", nameRU = "Life", nameEN = "Life",
            background = Color(0xFF0C0A09), card = Color(0xFF1C1714), cardBorder = Color(0x14FFFFFF),
            accentStart = Color(0xFFF97316), accentEnd = Color(0xFFFF9A4D), idleRing = Color(0x33FFFFFF),
            textPrimary = Color(0xFFF5F1ED), textSecondary = Color(0xFF9C9087),
            good = Color(0xFF3CCB7F), warn = Color(0xFFF5B451), bad = Color(0xFFFF6B6B),
            blob1 = Color(0xFF4A2310), blob2 = Color(0xFF2E1608), blob3 = Color(0xFF3A1C0C),
            isDark = true,
        )

        /** Seasonal palette, without changing any geometry or replacing the Life orb. */
        val holiday = Palette(
            id = "holiday", nameRU = "Новый год", nameEN = "New Year",
            background = Color(0xFF0B2D2E), card = Color(0xFF1B4132), cardBorder = Color(0x26FFFFFF),
            accentStart = Color(0xFFC62820), accentEnd = Color(0xFFD63220), idleRing = Color(0x33FFFFFF),
            textPrimary = Color(0xFFFBF1DF), textSecondary = Color(0xFFC2D3C7),
            good = Color(0xFF78E0B0), warn = Color(0xFFF4D591), bad = Color(0xFFFF8796),
            blob1 = Color(0xFF2D7654), blob2 = Color(0xFF653025), blob3 = Color(0xFFB38F5C),
            isDark = true, accentText = Color(0xFFFF6A60), connectedAccentEnd = Color(0xFF46B77C), onAccent = Color.White,
        )

        /** Existing saved IDs stay unchanged; seasonal is opt-in. */
        val all: List<Palette> = listOf(life, amoled, peach, rose, holiday)

        fun named(id: String): Palette = all.firstOrNull { it.id == com.stailegrow.lifevpn.core.ThemeStore.normalize(id) } ?: life
    }
}

/** Диагональный градиент start→end — Android-аналог Palette.accentGradient. */
fun Palette.accentBrush(): Brush = Brush.linearGradient(listOf(accentStart, accentEnd))
