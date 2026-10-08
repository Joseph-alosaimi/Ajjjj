package com.josephlawyer.app.core.util

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.ui.unit.LayoutDirection
import com.josephlawyer.app.core.data.LawyerSettings
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * لغة واجهة التطبيق (عربية/إنجليزية).
 * تُحفظ في DataStore عبر [LawyerSettings] وتُستعاد عند الإقلاع (إصلاح 3.2).
 * تُطبَّق على كل Activity عبر [wrap]/[attachBaseContext].
 */
object SessionLocale {
    @Volatile
    var tag: String? = null

    /**
     * يُستدعى مرة عند بدء التطبيق لتحميل اللغة المحفوظة قبل رسم الواجهة.
     * يقرأ DataStore عبر Future غير حاجز (بدون runBlocking على الخيط الرئيسي)
     * مع مهلة قصيرة؛ عند التعذّر تُستخدم لغة النظام حتى يكتمل التحميل لاحقًا.
     */
    fun bootstrap(context: Context) {
        if (tag == "ar" || tag == "en") return
        val app = context.applicationContext
        // تحميل غير متزامن بالكامل — لا runBlocking ولا future.get على الخيط الرئيسي
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val saved = LawyerSettings.getAppLanguageOnce(app)
                if (saved == "ar" || saved == "en") tag = saved
            }
        }
    }

    fun currentTag(): String {
        val chosen = tag
        if (chosen == "ar" || chosen == "en") return chosen
        val system = Locale.getDefault().language
        return if (system.startsWith("ar", ignoreCase = true)) "ar" else "en"
    }

    fun layoutDirection(): LayoutDirection =
        if (isArabic()) LayoutDirection.Rtl else LayoutDirection.Ltr

    fun wrap(base: Context): Context {
        // طبّق المحفوظ أو المختار صراحةً؛ وإلا لغة النظام عبر currentTag عند الرسم فقط
        val chosen = tag ?: return base
        return apply(base, chosen)
    }

    fun apply(base: Context, language: String): Context {
        val locale = if (language == "ar") Locale("ar") else Locale.ENGLISH
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(locale))
        } else {
            @Suppress("DEPRECATION")
            config.locale = locale
        }
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /** تعيين اللغة في الذاكرة وحفظها فورًا. */
    suspend fun setLanguage(context: Context, language: String) {
        val normalized = if (language == "en") "en" else "ar"
        tag = normalized
        LawyerSettings.saveAppLanguage(context.applicationContext, normalized)
    }

    fun isArabic(): Boolean = currentTag() == "ar"
}
