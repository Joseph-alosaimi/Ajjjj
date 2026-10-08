package com.josephlawyer.app.core.data.local

import android.content.Context
import java.io.FileInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * قارئ بيانات الموسوعة القانونية.
 *
 * تُحمَّل البيانات عبر الإنترنت من مجلد Google Drive العام المرتبط (RemoteAssets)
 * وتُخزَّن محليًا في التخزين الخاص للتطبيق عند أول فتح لكل صفحة، ثم تُقرأ من الكاش
 * في المرات التالية دون إعادة تنزيل — بدلاً من تضمين الملفات داخل التطبيق.
 *
 * إن تعذّر التنزيل ووُجدت نسخة مضمّنة في assets (كمسار احتياطي)، تُستخدم. وإلا
 * يُرمى استثناء يظهر كحالة خطأ/إعادة محاولة في الشاشة.
 *
 * يستمر باقي التطبيق في طلب الاسم المنطقي مثل ‎Civil_laws.json‎ أو
 * ‎alrayh/madani_data.json‎، وهذا القارئ يحوّله إلى الاسم الفيزيائي المضغوط
 * ‎...jsongzip‎ ويفكّ ضغط GZIP أثناء القراءة.
 */
object EmbeddedJsonAssets {
    fun readText(context: Context, fileName: String): String =
        openDecoded(context, fileName).bufferedReader(Charsets.UTF_8).use { it.readText() }

    /** يتيح للمستودع تحليل JSON مباشرةً من تيار GZIP دون إنشاء String ضخم وسيط. */
    fun openDecoded(context: Context, fileName: String): InputStream {
        val (stream, compressed) = openPossiblyCompressed(context, fileName)
        return if (compressed) GZIPInputStream(stream, 64 * 1024) else stream
    }

    /** الاسم الفيزيائي المضغوط: ‎X.json‎ → ‎X.jsongzip‎ (أو كما هو إن كان مضغوطًا). */
    private fun physicalName(fileName: String): String = when {
        fileName.endsWith(".gz") || fileName.endsWith(".gzip") || fileName.endsWith("gzip") -> fileName
        else -> "${fileName}gzip"
    }

    private fun openPossiblyCompressed(context: Context, fileName: String): Pair<InputStream, Boolean> {
        val physical = physicalName(fileName)

        // 1) المصدر الأساسي: كاش محلي (يعمل دون إنترنت)، وإلا تنزيل من الإنترنت لأول مرة.
        if (RemoteAssets.isKnown(physical)) {
            // نسخة مضمّنة داخل assets (نادرة) تُقدَّم على التنزيل إن وُجدت.
            embeddedStreamOrNull(context, fileName)?.let { return it }
            // خلاف ذلك نُرجع (أو نرمي) نتيجة الكاش/التنزيل — تُميَّز أخطاؤها لعرض
            // رسالة عربية دقيقة (لا إنترنت / لا بيانات / فشل تنزيل) دون كشف اسم الملف.
            val file = RemoteAssets.fetch(context, physical)
            return FileInputStream(file) to true
        }

        // 2) أصل غير مُدار عن بُعد: نقرؤه من assets مباشرةً (مسار قديم).
        embeddedStreamOrNull(context, fileName)?.let { return it }
        return context.assets.open(fileName) to false
    }

    /** يفتح النسخة المضمّنة داخل assets إن وُجدت، وإلا null. */
    private fun embeddedStreamOrNull(context: Context, fileName: String): Pair<InputStream, Boolean>? {
        val assetManager = context.assets
        if (fileName.endsWith(".gz") || fileName.endsWith(".gzip") || fileName.endsWith("gzip")) {
            return runCatching { assetManager.open(fileName) to true }.getOrNull()
        }
        return runCatching { assetManager.open("${fileName}gzip") to true }
            .recoverCatching { assetManager.open("$fileName.gz") to true }
            .getOrNull()
    }
}
