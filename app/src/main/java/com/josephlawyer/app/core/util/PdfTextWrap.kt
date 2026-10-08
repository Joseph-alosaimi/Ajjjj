package com.josephlawyer.app.core.util

import android.graphics.Paint

/**
 * ===================== تجزئة Exporter =====================
 * لفّ النص العربي على أسطر ضمن عرض محدد لتقارير PDF (مع علامة الاتجاه RTL).
 * منقول حرفيًا من [Exporter] بلا أي تغيير في السلوك.
 */
internal object PdfTextWrap {
    /**
     * تقسيم النص إلى أسطر متعددة بحيث يتناسب مع العرض المتاح.
     * يقسم النص بالمسافات أولاً، وإذا كانت كلمة واحدة أطول من العرض المتاح يقسمها حرفًا بحرف.
     */
    fun wrapText(text: String, paint: Paint, maxWidth: Float, mark: String = "\u200F"): List<String> {
        if (text.isEmpty()) return listOf("")
        fun w(s: String) = paint.measureText("$mark$s$mark")
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var currentLine = StringBuilder()

        for (word in words) {
            val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (w(testLine) <= maxWidth) {
                if (currentLine.isEmpty()) currentLine = StringBuilder(word)
                else currentLine.append(" ").append(word)
            } else {
                if (currentLine.isNotEmpty()) {
                    lines.add(currentLine.toString())
                    currentLine = StringBuilder()
                }
                if (w(word) > maxWidth) {
                    var chunk = StringBuilder()
                    for (char in word) {
                        val testChunk = if (chunk.isEmpty()) char.toString() else "$chunk$char"
                        if (w(testChunk) <= maxWidth) {
                            if (chunk.isEmpty()) chunk = StringBuilder(char.toString())
                            else chunk.append(char)
                        } else {
                            if (chunk.isNotEmpty()) lines.add(chunk.toString())
                            chunk = StringBuilder(char.toString())
                        }
                    }
                    if (chunk.isNotEmpty()) currentLine = chunk
                } else {
                    currentLine = StringBuilder(word)
                }
            }
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine.toString())

        return if (lines.isEmpty()) listOf("") else lines
    }

}
