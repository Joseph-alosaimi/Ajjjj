package com.josephlawyer.app.library.quran.ui.theme

import androidx.compose.ui.graphics.Color

/** خلفيات القراءة المتاحة في الإعدادات — لون الخلفية والحبر والعلامات */
object ReaderPalettes {

    data class Palette(
        val key: String,
        val label: String,
        val background: Color,
        val ink: Color,
        val marker: Color,
        val header: Color,
        val isDark: Boolean,
    )

    val options = listOf(
        Palette("paper", "ورقي", Paper, Ink, GoldDeep, InkMuted, isDark = false),
        Palette("white", "أبيض", Color(0xFFFFFFFF), Color(0xFF212121), GoldDeep, Color(0xFF757575), isDark = false),
        Palette("cream", "سيفون", Color(0xFFFBF3DF), Color(0xFF3B3226), GoldDeep, Color(0xFF8A7A5C), isDark = false),
        Palette("green", "أخضر", Color(0xFFE4F0E6), Color(0xFF1C3A2A), Navy, Color(0xFF5C7A68), isDark = false),
        Palette("night", "ليلي", Color(0xFF101820), Color(0xFFDDD8CA), GoldBright, Color(0xFF9A948A), isDark = true),
        Palette("black", "أسود", Color(0xFF000000), Color(0xFFBFBFBF), Gold, Color(0xFF7A7A7A), isDark = true),
    )

    fun of(key: String): Palette = options.firstOrNull { it.key == key } ?: options.first()

    fun indexOf(key: String): Int = options.indexOfFirst { it.key == key }.coerceAtLeast(0)
}
