package com.josephlawyer.app.office.files
import androidx.compose.ui.graphics.Color
import com.josephlawyer.app.R

/**
 * ألوان/وسوم ملفات المكتب — مفاتيح ثابتة للتخزين، مع ترتيب ثابت للفرز.
 */
object OfficeFileColors {
    data class Option(
        val key: String,
        val emoji: String,
        val labelRes: Int,
        val swatch: Color,
        val rank: Int,
    )

    val options: List<Option> = listOf(
        Option("general", "⚫", R.string.office_file_color_general, Color(0xFF212121), 0),
        Option("red", "🔴", R.string.office_file_color_red, Color(0xFFE53935), 1),
        Option("yellow", "🟡", R.string.office_file_color_yellow, Color(0xFFFDD835), 2),
        Option("green", "🟢", R.string.office_file_color_green, Color(0xFF43A047), 3),
        Option("white", "⚪", R.string.office_file_color_white, Color(0xFFFAFAFA), 4),
        Option("blue", "🔵", R.string.office_file_color_blue, Color(0xFF1E88E5), 5),
        Option("brown", "🟤", R.string.office_file_color_brown, Color(0xFF6D4C41), 6),
        Option("purple", "🟣", R.string.office_file_color_purple, Color(0xFF8E24AA), 7),
        Option("orange", "🟠", R.string.office_file_color_orange, Color(0xFFFB8C00), 8),
        Option("box", "📓", R.string.office_file_color_box, Color(0xFF5D4037), 9),
    )

    fun option(key: String): Option =
        options.firstOrNull { it.key == key } ?: options.first()

    fun rank(key: String): Int = option(key).rank
}
