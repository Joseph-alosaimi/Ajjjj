package com.josephlawyer.app.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.josephlawyer.app.core.data.local.RemoteAssets
import com.josephlawyer.app.library.data.AppPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lawyer_settings")

object LawyerSettings {
    private val LAWYER_NAME = stringPreferencesKey("lawyer_name")
    private val LAWYER_PHONE = stringPreferencesKey("lawyer_phone")
    private val HIJRI_OFFSET = intPreferencesKey("hijri_offset")
    private val REMINDER_HOUR = intPreferencesKey("reminder_hour")
    private val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    private val LAST_BACKUP_TIME = longPreferencesKey("last_backup_time")
    private val LAST_DATA_CHANGE = longPreferencesKey("last_data_change")
    private val LAST_AUTO_BACKUP = longPreferencesKey("last_auto_backup")
    private val DARK_MODE = booleanPreferencesKey("dark_mode")
    private val APP_LANGUAGE = stringPreferencesKey("app_language")
    private val STATUS_MIGRATION_DONE = booleanPreferencesKey("status_migration_done")
    private val DEMO_LOADED = booleanPreferencesKey("demo_loaded")
    private val FEE_CURRENCY = stringPreferencesKey("fee_currency")

    // مفاتيح حفظ فرز القضايا
    private val CASE_SORT_BY = stringPreferencesKey("case_sort_by")
    private val CASE_SORT_ASCENDING = booleanPreferencesKey("case_sort_ascending")

    // مفاتيح حفظ فرز الموكلين
    private val CLIENT_SORT_BY = stringPreferencesKey("client_sort_by")
    private val CLIENT_SORT_ASCENDING = booleanPreferencesKey("client_sort_ascending")

    // مفاتيح حفظ فرز ملفات المكتب
    private val OFFICE_FILE_SORT_BY = stringPreferencesKey("office_file_sort_by")
    private val OFFICE_FILE_SORT_ASCENDING = booleanPreferencesKey("office_file_sort_ascending")
    private val DATE_TOOL_SAVED = stringPreferencesKey("date_tool_saved")
    private val ENCYCLOPEDIA_SOURCE_URL = stringPreferencesKey("encyclopedia_source_url")

    // شعار مكتب المحامي — يُخزَّن كملف داخل مساحة التطبيق الخاصة (filesDir) ويظهر
    // أعلى صفحات تقارير PDF بدل شعار التطبيق. LAWYER_LOGO_UPDATED طابع زمني يُستخدم
    // كمفتاح لإبطال أي تخزين مؤقت للصورة عند تغييرها فتظهر الصورة الجديدة فورًا.
    private val LAWYER_LOGO_PATH = stringPreferencesKey("lawyer_logo_path")
    private val LAWYER_LOGO_UPDATED = longPreferencesKey("lawyer_logo_updated")

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun getLawyerName(context: Context): Flow<String> =
        context.dataStore.data.map { it[LAWYER_NAME] ?: "" }

    /** قراءة اسم المحامي مرة واحدة (للاستخدام في السياقات غير التركيبية مثل الإشعارات) */
    suspend fun getLawyerNameOnce(context: Context): String =
        context.dataStore.data.map { it[LAWYER_NAME] ?: "" }.first()

    fun getLawyerPhone(context: Context): Flow<String> =
        context.dataStore.data.map { it[LAWYER_PHONE] ?: "" }

    suspend fun getLawyerPhoneOnce(context: Context): String =
        context.dataStore.data.map { it[LAWYER_PHONE] ?: "" }.first()

    fun getHijriOffset(context: Context): Flow<Int> =
        context.dataStore.data.map { it[HIJRI_OFFSET] ?: 0 }

    /** قراءة إزاحة التقويم الهجري مرة واحدة (قراءة متزامنة عند أول دخول للشاشة لمنع وميض الزر) */
    suspend fun getHijriOffsetOnce(context: Context): Int =
        context.dataStore.data.map { it[HIJRI_OFFSET] ?: 0 }.first()

    /** ساعة التذكير في اليوم (الافتراضي 8 صباحًا) */
    fun getReminderHour(context: Context): Flow<Int> =
        context.dataStore.data.map { it[REMINDER_HOUR] ?: 8 }

    /** دقيقة التذكير (الافتراضي 0) */
    fun getReminderMinute(context: Context): Flow<Int> =
        context.dataStore.data.map { it[REMINDER_MINUTE] ?: 0 }

    suspend fun saveReminderTime(context: Context, hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[REMINDER_HOUR] = hour
            prefs[REMINDER_MINUTE] = minute
        }
    }

    /** قراءة ساعة التذكير مرة واحدة باستخدام first() بدلاً من collect المعلّق */
    suspend fun getReminderHourOnce(context: Context): Int {
        return context.dataStore.data.map { it[REMINDER_HOUR] ?: 8 }.first()
    }

    /** قراءة دقيقة التذكير مرة واحدة باستخدام first() بدلاً من collect المعلّق */
    suspend fun getReminderMinuteOnce(context: Context): Int {
        return context.dataStore.data.map { it[REMINDER_MINUTE] ?: 0 }.first()
    }

    // ===== فرز القضايا =====
    fun getCaseSortBy(context: Context): Flow<String> =
        context.dataStore.data.map { it[CASE_SORT_BY] ?: "تاريخ الإضافة" }

    fun getCaseSortAscending(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[CASE_SORT_ASCENDING] ?: false }

    suspend fun saveCaseSort(context: Context, sortBy: String, ascending: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[CASE_SORT_BY] = sortBy
            prefs[CASE_SORT_ASCENDING] = ascending
        }
    }

    // ===== فرز الموكلين =====
    fun getClientSortBy(context: Context): Flow<String> =
        context.dataStore.data.map { it[CLIENT_SORT_BY] ?: "الاسم" }

    fun getClientSortAscending(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[CLIENT_SORT_ASCENDING] ?: true }

    suspend fun saveClientSort(context: Context, sortBy: String, ascending: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[CLIENT_SORT_BY] = sortBy
            prefs[CLIENT_SORT_ASCENDING] = ascending
        }
    }

    // ===== فرز ملفات المكتب =====
    fun getOfficeFileSortBy(context: Context): Flow<String> =
        context.dataStore.data.map { it[OFFICE_FILE_SORT_BY] ?: "رقم الملف" }

    fun getOfficeFileSortAscending(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[OFFICE_FILE_SORT_ASCENDING] ?: true }

    suspend fun saveOfficeFileSort(context: Context, sortBy: String, ascending: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[OFFICE_FILE_SORT_BY] = sortBy
            prefs[OFFICE_FILE_SORT_ASCENDING] = ascending
        }
    }

    suspend fun saveHijriOffset(context: Context, offset: Int) {
        context.dataStore.edit { prefs ->
            prefs[HIJRI_OFFSET] = offset
        }
    }

    suspend fun saveLawyerInfo(context: Context, name: String, phone: String) {
        context.dataStore.edit { prefs ->
            prefs[LAWYER_NAME] = name
            prefs[LAWYER_PHONE] = phone
        }
    }

    // ===== شعار مكتب المحامي (يظهر أعلى ملفات PDF) =====

    /** الملف الثابت الذي يُحفظ فيه شعار المكتب داخل مساحة التطبيق الخاصة. */
    fun lawyerLogoFile(context: Context): File = File(context.filesDir, "lawyer_logo.png")

    /** مسار ملف الشعار المحفوظ (فارغ إن لم يُضَف شعار). */
    fun getLawyerLogoPath(context: Context): Flow<String> =
        context.dataStore.data.map { it[LAWYER_LOGO_PATH] ?: "" }

    /** طابع زمني لآخر تحديث للشعار — يُستخدم لإبطال التخزين المؤقت عند العرض. */
    fun getLawyerLogoUpdated(context: Context): Flow<Long> =
        context.dataStore.data.map { it[LAWYER_LOGO_UPDATED] ?: 0L }

    /**
     * نسخ الصورة المختارة إلى ملف الشعار الثابت بجودة عالية (PNG بلا فقدان)
     * ثم حفظ مساره. يُفك التشفير دون تصغير حسب كثافة الشاشة حتى يظهر الشعار
     * واضحًا أعلى صفحات PDF.
     */
    suspend fun saveLawyerLogo(context: Context, uri: Uri) {
        val dest = lawyerLogoFile(context)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val srcW = bounds.outWidth.coerceAtLeast(1)
        val srcH = bounds.outHeight.coerceAtLeast(1)
        val maxSide = 1024
        var sample = 1
        while (srcW / sample > maxSide * 2 || srcH / sample > maxSide * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
            inDither = false
            inSampleSize = sample
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (decoded != null) {
            val longest = maxOf(decoded.width, decoded.height)
            val out = if (longest > maxSide) {
                val scale = maxSide.toFloat() / longest
                val w = (decoded.width * scale).toInt().coerceAtLeast(1)
                val h = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, w, h, true).also { scaled ->
                    if (scaled !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            FileOutputStream(dest).use { output ->
                out.compress(Bitmap.CompressFormat.PNG, 100, output)
                output.flush()
            }
            if (!out.isRecycled) out.recycle()
        } else {
            FileOutputStream(dest).use { it.write(bytes) }
        }
        context.dataStore.edit { prefs ->
            prefs[LAWYER_LOGO_PATH] = dest.absolutePath
            prefs[LAWYER_LOGO_UPDATED] = System.currentTimeMillis()
        }
    }

    /** حذف شعار المكتب — يعود التطبيق لاستخدام شعاره الافتراضي في ملفات PDF. */
    suspend fun clearLawyerLogo(context: Context) {
        runCatching { lawyerLogoFile(context).delete() }
        context.dataStore.edit { prefs ->
            prefs.remove(LAWYER_LOGO_PATH)
            prefs[LAWYER_LOGO_UPDATED] = System.currentTimeMillis()
        }
    }

    // ===== تاريخ آخر نسخة احتياطية =====
    fun getLastBackupTime(context: Context): Flow<Long> =
        context.dataStore.data.map { it[LAST_BACKUP_TIME] ?: 0L }

    suspend fun saveBackupTime(context: Context, time: Long) {
        context.dataStore.edit { prefs ->
            prefs[LAST_BACKUP_TIME] = time
        }
    }

    suspend fun markDataChanged(context: Context) {
        context.dataStore.edit { prefs -> prefs[LAST_DATA_CHANGE] = System.currentTimeMillis() }
    }

    suspend fun getLastDataChangeOnce(context: Context): Long =
        context.dataStore.data.map { it[LAST_DATA_CHANGE] ?: 0L }.first()

    suspend fun getLastAutoBackupOnce(context: Context): Long =
        context.dataStore.data.map { it[LAST_AUTO_BACKUP] ?: 0L }.first()

    suspend fun saveAutoBackupTime(context: Context, time: Long) {
        context.dataStore.edit { prefs -> prefs[LAST_AUTO_BACKUP] = time }
    }

    fun getSavedDateTools(context: Context): Flow<List<SavedDateToolItem>> =
        context.dataStore.data.map { prefs ->
            prefs[DATE_TOOL_SAVED]?.let { raw ->
                runCatching { json.decodeFromString<List<SavedDateToolItem>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
        }

    suspend fun getSavedDateToolsOnce(context: Context): List<SavedDateToolItem> =
        getSavedDateTools(context).first()

    suspend fun addSavedDateTool(context: Context, item: SavedDateToolItem) {
        context.dataStore.edit { prefs ->
            val current = prefs[DATE_TOOL_SAVED]?.let { raw ->
                runCatching { json.decodeFromString<List<SavedDateToolItem>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            prefs[DATE_TOOL_SAVED] = json.encodeToString(listOf(item) + current)
        }
    }

    suspend fun deleteSavedDateTool(context: Context, id: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[DATE_TOOL_SAVED]?.let { raw ->
                runCatching { json.decodeFromString<List<SavedDateToolItem>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            prefs[DATE_TOOL_SAVED] = json.encodeToString(current.filterNot { it.id == id })
        }
    }

    suspend fun updateSavedDateToolNote(context: Context, id: Long, note: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[DATE_TOOL_SAVED]?.let { raw ->
                runCatching { json.decodeFromString<List<SavedDateToolItem>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            prefs[DATE_TOOL_SAVED] = json.encodeToString(
                current.map { if (it.id == id) it.copy(note = note.trim()) else it },
            )
        }
    }

    suspend fun replaceSavedDateTools(context: Context, items: List<SavedDateToolItem>) {
        context.dataStore.edit { prefs ->
            prefs[DATE_TOOL_SAVED] = json.encodeToString(items)
        }
    }

    fun getEncyclopediaSourceUrl(context: Context): Flow<String> =
        context.dataStore.data.map { it[ENCYCLOPEDIA_SOURCE_URL] ?: "" }

    suspend fun getEncyclopediaSourceUrlOnce(context: Context): String =
        context.dataStore.data.map { it[ENCYCLOPEDIA_SOURCE_URL] ?: "" }.first()

    suspend fun saveEncyclopediaSourceUrl(context: Context, url: String) {
        val cleaned = url.trim()
        context.dataStore.edit { prefs -> prefs[ENCYCLOPEDIA_SOURCE_URL] = cleaned }
        RemoteAssets.setCustomReleaseBase(cleaned)
    }

    // ===== علم ترحيل حالة القضايا (يُنفّذ مرة واحدة فقط) =====
    suspend fun isStatusMigrationDone(context: Context): Boolean {
        return context.dataStore.data.map { it[STATUS_MIGRATION_DONE] ?: false }.first()
    }

    suspend fun markStatusMigrationDone(context: Context) {
        context.dataStore.edit { prefs ->
            prefs[STATUS_MIGRATION_DONE] = true
        }
    }

    // ===== الوضع الداكن =====
    fun getDarkMode(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[DARK_MODE] ?: false }

    suspend fun saveDarkMode(context: Context, dark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[DARK_MODE] = dark
        }
        // إصلاح 3.3: مصدر واحد للحقيقة للثيم — اختيار الوضع في المكتب يُعكَس فورًا
        // على تفضيلات المكتبة (القرآن/الحديث)؛ الحارس أدناه (اختلاف القيمة فقط)
        // يمنع الارتداد اللانهائي بين المصدرين.
        val libraryPrefs = AppPreferences.get(context)
        val want = if (dark) "dark" else "light"
        if (libraryPrefs.themeMode.first() != want) libraryPrefs.setThemeMode(want)
    }

    // ===== لغة الواجهة (ع/إ) — إصلاح 3.2 =====
    fun getAppLanguage(context: Context): Flow<String> =
        context.dataStore.data.map { prefs ->
            val v = prefs[APP_LANGUAGE]
            if (v == "ar" || v == "en") v else ""
        }

    suspend fun getAppLanguageOnce(context: Context): String =
        context.dataStore.data.map { prefs ->
            val v = prefs[APP_LANGUAGE]
            if (v == "ar" || v == "en") v else ""
        }.first()

    suspend fun saveAppLanguage(context: Context, language: String) {
        val normalized = if (language == "en") "en" else "ar"
        context.dataStore.edit { prefs ->
            prefs[APP_LANGUAGE] = normalized
        }
    }

    // ===================== سجل البحث في الخدمات الأونلاين =====================
    //
    // يُحفظ آخر 50 مصطلح بحث لكل دليل على حدة، بترتيب الأحدث أولًا.
    // التخزين نصي بفاصل \n لأن كل عنصر سطر واحد ولا يحتمل أسطرًا داخلية،
    // وهذا أخف من تسلسل JSON لقائمة نصوص بسيطة.

    /** الحد الأقصى لعدد عمليات البحث المحفوظة في كل دليل */
    const val SEARCH_HISTORY_LIMIT = 50

    private val LAWYER_SEARCH_HISTORY = stringPreferencesKey("lawyer_search_history")
    private val CASSATION_SEARCH_HISTORY = stringPreferencesKey("cassation_search_history")
    private val NOTICE_SEARCH_HISTORY = stringPreferencesKey("notice_search_history")
    private val ADEN_CASSATION_SEARCH_HISTORY = stringPreferencesKey("aden_cassation_search_history")

    private const val SEP = "\n"

    private fun decode(raw: String): List<String> =
        if (raw.isBlank()) emptyList()
        else raw.split(SEP).map { it.trim() }.filter { it.isNotEmpty() }

    /**
     * إضافة مصطلح بحث للسجل:
     * - يُزال أي تكرار سابق (مقارنة غير حساسة لحالة الأحرف) ثم يُوضع في المقدمة.
     * - تُقصّ القائمة عند الحد الأقصى (50).
     */
    private fun push(existing: List<String>, term: String): List<String> {
        val t = term.trim()
        if (t.isEmpty()) return existing
        return (listOf(t) + existing.filterNot { it.equals(t, ignoreCase = true) })
            .take(SEARCH_HISTORY_LIMIT)
    }

    // ----- دليل المحامين -----
    fun getLawyerSearchHistory(context: Context): Flow<List<String>> =
        context.dataStore.data.map { decode(it[LAWYER_SEARCH_HISTORY] ?: "") }

    suspend fun addLawyerSearch(context: Context, term: String) {
        context.dataStore.edit { prefs ->
            val updated = push(decode(prefs[LAWYER_SEARCH_HISTORY] ?: ""), term)
            prefs[LAWYER_SEARCH_HISTORY] = updated.joinToString(SEP)
        }
    }

    suspend fun removeLawyerSearch(context: Context, term: String) {
        context.dataStore.edit { prefs ->
            val updated = decode(prefs[LAWYER_SEARCH_HISTORY] ?: "")
                .filterNot { it.equals(term, ignoreCase = true) }
            prefs[LAWYER_SEARCH_HISTORY] = updated.joinToString(SEP)
        }
    }

    suspend fun clearLawyerSearchHistory(context: Context) {
        context.dataStore.edit { it[LAWYER_SEARCH_HISTORY] = "" }
    }

    // ----- دليل النقض -----
    fun getCassationSearchHistory(context: Context): Flow<List<String>> =
        context.dataStore.data.map { decode(it[CASSATION_SEARCH_HISTORY] ?: "") }

    suspend fun addCassationSearch(context: Context, term: String) {
        context.dataStore.edit { prefs ->
            val updated = push(decode(prefs[CASSATION_SEARCH_HISTORY] ?: ""), term)
            prefs[CASSATION_SEARCH_HISTORY] = updated.joinToString(SEP)
        }
    }

    suspend fun removeCassationSearch(context: Context, term: String) {
        context.dataStore.edit { prefs ->
            val updated = decode(prefs[CASSATION_SEARCH_HISTORY] ?: "")
                .filterNot { it.equals(term, ignoreCase = true) }
            prefs[CASSATION_SEARCH_HISTORY] = updated.joinToString(SEP)
        }
    }

    suspend fun clearCassationSearchHistory(context: Context) {
        context.dataStore.edit { it[CASSATION_SEARCH_HISTORY] = "" }
    }

    // ----- دليل البلاغات الواردة -----
    fun getNoticeSearchHistory(context: Context): Flow<List<String>> =
        context.dataStore.data.map { decode(it[NOTICE_SEARCH_HISTORY] ?: "") }

    suspend fun addNoticeSearch(context: Context, term: String) {
        context.dataStore.edit { prefs ->
            val updated = push(decode(prefs[NOTICE_SEARCH_HISTORY] ?: ""), term)
            prefs[NOTICE_SEARCH_HISTORY] = updated.joinToString(SEP)
        }
    }

    suspend fun removeNoticeSearch(context: Context, term: String) {
        context.dataStore.edit { prefs ->
            val updated = decode(prefs[NOTICE_SEARCH_HISTORY] ?: "")
                .filterNot { it.equals(term, ignoreCase = true) }
            prefs[NOTICE_SEARCH_HISTORY] = updated.joinToString(SEP)
        }
    }

    suspend fun clearNoticeSearchHistory(context: Context) {
        context.dataStore.edit { it[NOTICE_SEARCH_HISTORY] = "" }
    }

    // ----- دليل النقض - عدن -----
    fun getAdenCassationSearchHistory(context: Context): Flow<List<String>> =
        context.dataStore.data.map { decode(it[ADEN_CASSATION_SEARCH_HISTORY] ?: "") }

    suspend fun addAdenCassationSearch(context: Context, term: String) {
        context.dataStore.edit { prefs ->
            val updated = push(decode(prefs[ADEN_CASSATION_SEARCH_HISTORY] ?: ""), term)
            prefs[ADEN_CASSATION_SEARCH_HISTORY] = updated.joinToString(SEP)
        }
    }

    suspend fun removeAdenCassationSearch(context: Context, term: String) {
        context.dataStore.edit { prefs ->
            val updated = decode(prefs[ADEN_CASSATION_SEARCH_HISTORY] ?: "")
                .filterNot { it.equals(term, ignoreCase = true) }
            prefs[ADEN_CASSATION_SEARCH_HISTORY] = updated.joinToString(SEP)
        }
    }

    suspend fun clearAdenCassationSearchHistory(context: Context) {
        context.dataStore.edit { it[ADEN_CASSATION_SEARCH_HISTORY] = "" }
    }


    // ===== عملة الأتعاب =====
    fun getFeeCurrency(context: Context): Flow<String> =
        context.dataStore.data.map {
            val v = it[FEE_CURRENCY] ?: "ر.ي"
            if (v in listOf("ر.ي", "ر.س", "$", "€", "¥", "£", "¢", "₽", "₿")) v else "ر.ي"
        }

    suspend fun getFeeCurrencyOnce(context: Context): String =
        getFeeCurrency(context).first()

    suspend fun saveFeeCurrency(context: Context, currency: String) {
        val v = if (currency in listOf("ر.ي", "ر.س", "$", "€", "¥", "£", "¢", "₽", "₿")) currency else "ر.ي"
        context.dataStore.edit { prefs -> prefs[FEE_CURRENCY] = v }
        com.josephlawyer.app.core.util.FeeCurrencyCache.update(v)
    }

    // ----- حالة تحميل البيانات التجريبية -----
    fun isDemoLoaded(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[DEMO_LOADED] ?: false }

    suspend fun isDemoLoadedOnce(context: Context): Boolean =
        context.dataStore.data.map { it[DEMO_LOADED] ?: false }.first()

    suspend fun setDemoLoaded(context: Context, loaded: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[DEMO_LOADED] = loaded
        }
    }

    // ===== المنطقة الزمنية (Time Zone) =====
    private val SELECTED_TIMEZONE = stringPreferencesKey("selected_timezone")
    private val TIMEZONE_SORT_BY_OFFSET = booleanPreferencesKey("timezone_sort_by_offset")

    private const val TIMEZONE_PREFS = "timezone_prefs"
    private const val KEY_TIMEZONE_SORT_BY_OFFSET = "timezone_sort_by_offset"
    private const val KEY_SELECTED_TIMEZONE = "selected_timezone_id"

    @Volatile
    var inMemoryTimeZone: String? = null
        internal set

    @Volatile
    var inMemoryTimeZoneSortByOffset: Boolean = false
        internal set

    fun getSelectedTimeZone(context: Context): Flow<String> =
        context.dataStore.data.map {
            val tz = it[SELECTED_TIMEZONE] ?: ""
            inMemoryTimeZone = tz
            tz
        }

    suspend fun getSelectedTimeZoneOnce(context: Context): String =
        inMemoryTimeZone ?: context.dataStore.data.map { it[SELECTED_TIMEZONE] ?: "" }.first().also { inMemoryTimeZone = it }

    fun getSelectedTimeZoneBlocking(context: Context): String {
        inMemoryTimeZone?.let { return it }
        val spTz = context.getSharedPreferences(TIMEZONE_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SELECTED_TIMEZONE, null)
        if (!spTz.isNullOrEmpty()) {
            inMemoryTimeZone = spTz
            return spTz
        }
        return kotlinx.coroutines.runBlocking {
            context.dataStore.data.map { it[SELECTED_TIMEZONE] ?: "" }.first().also { inMemoryTimeZone = it }
        }
    }

    suspend fun saveSelectedTimeZone(context: Context, timeZoneId: String) {
        inMemoryTimeZone = timeZoneId
        runCatching {
            context.getSharedPreferences(TIMEZONE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SELECTED_TIMEZONE, timeZoneId)
                .apply()
        }
        context.dataStore.edit { it[SELECTED_TIMEZONE] = timeZoneId }
        applyAppTimeZone(timeZoneId)
    }

    fun getTimeZoneSortByOffset(context: Context): Flow<Boolean> =
        context.dataStore.data.map {
            val sort = it[TIMEZONE_SORT_BY_OFFSET] ?: false
            inMemoryTimeZoneSortByOffset = sort
            sort
        }

    suspend fun getTimeZoneSortByOffsetOnce(context: Context): Boolean =
        context.dataStore.data.map { it[TIMEZONE_SORT_BY_OFFSET] ?: false }.first().also { inMemoryTimeZoneSortByOffset = it }

    fun getTimeZoneSortByOffsetSync(context: Context): Boolean {
        val spSort = context.getSharedPreferences(TIMEZONE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_TIMEZONE_SORT_BY_OFFSET, inMemoryTimeZoneSortByOffset)
        inMemoryTimeZoneSortByOffset = spSort
        return spSort
    }

    suspend fun saveTimeZoneSortByOffset(context: Context, sortByOffset: Boolean) {
        inMemoryTimeZoneSortByOffset = sortByOffset
        runCatching {
            context.getSharedPreferences(TIMEZONE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_TIMEZONE_SORT_BY_OFFSET, sortByOffset)
                .apply()
        }
        context.dataStore.edit { it[TIMEZONE_SORT_BY_OFFSET] = sortByOffset }
    }

    private val deviceTimeZone: java.util.TimeZone = java.util.TimeZone.getDefault()

    fun applyAppTimeZone(timeZoneId: String) {
        if (timeZoneId.isBlank()) {
            java.util.TimeZone.setDefault(deviceTimeZone)
            return
        }
        if (timeZoneId.isNotBlank()) {
            try {
                if (timeZoneId !in java.util.TimeZone.getAvailableIDs()) return
                val tz = java.util.TimeZone.getTimeZone(timeZoneId)
                java.util.TimeZone.setDefault(tz)
                // ICU Calendar instances follow the process default time zone on creation.
                // android.icu.util.TimeZone does not expose setDefault on Android.
            } catch (_: Exception) {}
        }
    }

    // ===== العناصر المثبتة في أعلى القوائم =====
    private val PINNED_CASES = stringPreferencesKey("pinned_cases")
    private val PINNED_CLIENTS = stringPreferencesKey("pinned_clients")
    private val PINNED_ALERTS = stringPreferencesKey("pinned_alerts")
    private val PINNED_ADMIN_TASKS = stringPreferencesKey("pinned_admin_tasks")

    fun getPinnedCases(context: Context): Flow<Set<Long>> =
        context.dataStore.data.map { prefs ->
            prefs[PINNED_CASES]?.split(",")?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        }

    suspend fun togglePinnedCase(context: Context, id: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[PINNED_CASES]?.split(",")?.mapNotNull { it.toLongOrNull() }?.toMutableSet() ?: mutableSetOf()
            if (current.contains(id)) current.remove(id) else current.add(id)
            prefs[PINNED_CASES] = current.joinToString(",")
        }
    }

    fun getPinnedClients(context: Context): Flow<Set<Long>> =
        context.dataStore.data.map { prefs ->
            prefs[PINNED_CLIENTS]?.split(",")?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        }

    suspend fun togglePinnedClient(context: Context, id: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[PINNED_CLIENTS]?.split(",")?.mapNotNull { it.toLongOrNull() }?.toMutableSet() ?: mutableSetOf()
            if (current.contains(id)) current.remove(id) else current.add(id)
            prefs[PINNED_CLIENTS] = current.joinToString(",")
        }
    }

    fun getPinnedAlerts(context: Context): Flow<Set<Long>> =
        context.dataStore.data.map { prefs ->
            prefs[PINNED_ALERTS]?.split(",")?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        }

    suspend fun togglePinnedAlert(context: Context, id: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[PINNED_ALERTS]?.split(",")?.mapNotNull { it.toLongOrNull() }?.toMutableSet() ?: mutableSetOf()
            if (current.contains(id)) current.remove(id) else current.add(id)
            prefs[PINNED_ALERTS] = current.joinToString(",")
        }
    }

    fun getPinnedAdminTasks(context: Context): Flow<Set<Long>> =
        context.dataStore.data.map { prefs ->
            prefs[PINNED_ADMIN_TASKS]?.split(",")?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        }

    suspend fun togglePinnedAdminTask(context: Context, id: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[PINNED_ADMIN_TASKS]?.split(",")?.mapNotNull { it.toLongOrNull() }?.toMutableSet() ?: mutableSetOf()
            if (current.contains(id)) current.remove(id) else current.add(id)
            prefs[PINNED_ADMIN_TASKS] = current.joinToString(",")
        }
    }
}

@Serializable
data class SavedDateToolItem(
    val id: Long = System.currentTimeMillis(),
    val kind: String,
    val title: String,
    val body: String,
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
)
