package com.josephlawyer.app.library.quran.ui.screens

import com.josephlawyer.app.library.quran.data.ArabicText
import java.util.Locale

// ─────────────────────────────────────────────────────────────────────────────
// تنسيق الأرقام والأحجام وسرعات التنزيل
// ─────────────────────────────────────────────────────────────────────────────

private fun formatNumberString(s: String): String {
    val builder = StringBuilder()
    for (ch in s) {
        if (ch in '0'..'9') {
            builder.append('\u0660' + (ch - '0'))
        } else if (ch == '.') {
            builder.append('٫')
        } else {
            builder.append(ch)
        }
    }
    return builder.toString()
}

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "٠ بايت"
    val units = listOf("بايت", "ك.ب", "م.ب", "ج.ب")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) {
        v /= 1024
        i++
    }
    val num = if (i == 0) ArabicText.toEastern(bytes.toInt()) else formatNumberString(String.format(Locale.US, "%.1f", v))
    return "$num ${units[i]}"
}

internal fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0) return ""
    return "${formatBytes(bytesPerSec)}/ث"
}
