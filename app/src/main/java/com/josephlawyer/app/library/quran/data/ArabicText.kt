package com.josephlawyer.app.library.quran.data

object ArabicText {

    private val diacritics = Regex(
        "[\u064B-\u065F\u0670\u06D6-\u06ED\u08D3-\u08E1\u08E3-\u08FF" +
            "\u0610-\u061A\u06E0-\u06E4\u06E7\u06E8\u06EA-\u06ED]",
    )

    private val extraMarks = Regex("[\u200C\u200D\u200E\u200F\u061C\u06DE\u06E5\u06E6\u06E9]")

    private val tatweel = "\u0640"

    fun stripTashkeel(input: String): String {
        return input
            .replace(diacritics, "")
            .replace(extraMarks, "")
            .replace(tatweel, "")
            .replace("\u06D4", ".")
            .trim()
    }

    fun normalize(input: String): String {
        var s = stripTashkeel(input)
        s = s
            .replace('\u0671', '\u0627') // ٱ
            .replace('\u0622', '\u0627') // آ
            .replace('\u0623', '\u0627') // أ
            .replace('\u0625', '\u0627') // إ
            .replace('\u0670', '\u0627')
            .replace('\u0649', '\u064A') // ى -> ي
            .replace('\u0629', '\u0647') // ة -> ه
            .replace('\u0624', '\u0648') // ؤ
            .replace('\u0626', '\u064A') // ئ
            .replace('\u06A9', '\u0643') // ک
            .replace('\u06CC', '\u064A') // ی
            .replace('\u06BE', '\u0647')
            .replace('\u06C1', '\u0647')
        s = s.replace(Regex("[^\\p{IsArabic}\\s]"), " ")
        s = s.replace(Regex("\\s+"), " ").trim()
        return s
    }

    /**
     * تطبيع نص (سبق تجريده من التشكيل) مع خريطة فهارس:
     * يُرجع النص المطبَّع ومصفوفة تربط كل حرف مطبَّع بفهرس حرفه الأصلي في المُدخل.
     * تُستخدم لتظليل نتائج البحث في موضعها الصحيح من النص المعروض.
     */
    fun normalizeWithMap(input: String): Pair<String, IntArray> {
        val sb = StringBuilder(input.length)
        val map = ArrayList<Int>(input.length)
        var lastWasSpace = true
        for (i in input.indices) {
            val original = input[i]
            val replaced = when (original) {
                '\u0671', '\u0622', '\u0623', '\u0625', '\u0670' -> '\u0627'
                '\u0649', '\u0626', '\u06CC' -> '\u064A'
                '\u0629', '\u06BE', '\u06C1' -> '\u0647'
                '\u0624' -> '\u0648'
                '\u06A9' -> '\u0643'
                else -> original
            }
            val isArabic = Character.UnicodeScript.of(replaced.code) == Character.UnicodeScript.ARABIC
            if (isArabic && !replaced.isWhitespace()) {
                sb.append(replaced)
                map.add(i)
                lastWasSpace = false
            } else {
                if (!lastWasSpace) {
                    sb.append(' ')
                    map.add(i)
                    lastWasSpace = true
                }
            }
        }
        // إزالة الفراغ الختامي إن وُجد
        var len = sb.length
        while (len > 0 && sb[len - 1] == ' ') len--
        return sb.substring(0, len) to IntArray(len) { map[it] }
    }

    fun toEastern(n: Int): String {
        val western = n.toString()
        val sb = StringBuilder(western.length)
        for (ch in western) {
            sb.append(if (ch in '0'..'9') ('٠' + (ch - '0')) else ch)
        }
        return sb.toString()
    }

    /**
     * زخرفة رقم الآية بالقوسين المزخرفين ﴿﴾ (U+FD3F/U+FD3E).
     * ملاحظة عرض: عند اختيار «خط الجهاز» تُعرض هذه الزخرفة في القارئ بخط «أميري»
     * المدمج (انظر buildMushafContent) حتى لا تظهر مربعات على الأجهزة التي لا
     * تدعم خطوطها هذه المحارف.
     */
    fun ayahOrnament(n: Int): String = "﴿${toEastern(n)}﴾"
}
