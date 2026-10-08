package com.josephlawyer.app.core.util

import java.util.Locale

/**
 * يبني مفتاح بحث عربي موحّدًا دون تغيير النص المحفوظ أو المعروض.
 *
 * يوحّد أشكال الألف، والهاء/التاء المربوطة، والياء/الألف المقصورة،
 * والواو المهموزة، كما يحذف التشكيل والتطويل ويوحّد الأرقام العربية
 * والفارسية والإنجليزية. بذلك تتطابق كتابة المستخدم مع اختلاف الرسم.
 */
fun normalizeArabicSearch(text: String): String {
    val normalized = buildString(text.length) {
        text.lowercase(Locale.ROOT).forEach { char ->
            when (char) {
                'أ', 'إ', 'آ', 'ٱ', 'ا' -> append('ا')
                'ة', 'ه' -> append('ه')
                'ى', 'ي', 'ئ', 'ی' -> append('ي')
                'ؤ', 'و' -> append('و')
                in '٠'..'٩' -> append('0' + (char - '٠'))
                in '۰'..'۹' -> append('0' + (char - '۰'))
                // التشكيل العربي، علامات الضبط القرآنية، والتطويل.
                in '\u064B'..'\u065F', '\u0670', in '\u06D6'..'\u06ED', '\u0640' -> Unit
                else -> append(char)
            }
        }
    }
    return normalized.trim().replace(Regex("\\s+"), " ")
}

/** يطابق الاستعلام مع أي حقل بعد التطبيع العربي الكامل. */
fun matchesArabicSearch(query: String, vararg values: String): Boolean {
    val key = normalizeArabicSearch(query)
    return key.isEmpty() || values.any { normalizeArabicSearch(it).contains(key) }
}
