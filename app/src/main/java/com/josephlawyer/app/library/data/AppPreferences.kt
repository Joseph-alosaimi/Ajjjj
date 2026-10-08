package com.josephlawyer.app.library.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.josephlawyer.app.core.data.LawyerSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appPreferencesStore by preferencesDataStore(name = "library_app_prefs")

/**
 * تفضيلات مشتركة على مستوى التطبيق (المظهر وغيره)
 * توحّد التخزين بين قسمَي القرآن والحديث.
 */
class AppPreferences(private val context: Context) {

    val themeMode: Flow<String> = context.appPreferencesStore.data.map {
        it[THEME_MODE] ?: "system"
    }

    suspend fun setThemeMode(mode: String) {
        val normalized = when (mode.lowercase()) {
            "light", "dark", "system" -> mode.lowercase()
            else -> "system"
        }
        context.appPreferencesStore.edit { it[THEME_MODE] = normalized }
        // إصلاح 3.3: توحيد مصدر الثيم بين المكتب والمكتبة — الوضع الصريح يُعكَس
        // فورًا على إعداد المكتب؛ «النظام» لا يمسّه حتى لا يُفقَد كخيار مستقل.
        if (normalized != "system") {
            val want = normalized == "dark"
            if (LawyerSettings.getDarkMode(context).first() != want) {
                LawyerSettings.saveDarkMode(context, want)
            }
        }
    }

    companion object {
        private val THEME_MODE = stringPreferencesKey("theme_mode")

        @Volatile private var instance: AppPreferences? = null

        fun get(context: Context): AppPreferences {
            val app = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: AppPreferences(app).also { instance = it }
            }
        }
    }
}

fun resolveDarkTheme(themeMode: String, systemDark: Boolean): Boolean = when (themeMode.lowercase()) {
    "light", "parchment" -> false
    "dark" -> true
    else -> systemDark
}
