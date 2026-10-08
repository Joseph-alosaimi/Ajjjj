package com.josephlawyer.app.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room

/**
 * ===================== تجزئة AppDatabase =====================
 * شبكة أمان فتح قاعدة البيانات: تُفصل هنا ليبقى [AppDatabase] مقتصرًا على تعريف
 * المخطط وDAOs وبناء النسخة. المنطق منقول حرفيًا بلا أي تغيير في السلوك؛
 * اسم الملف ودالة البناء يُمرَّران كوسيطين بدل قراءتهما من ثوابت [AppDatabase].
 */
internal object AppDatabaseRecovery {
    /**
     * شبكة أمان لحزم التطوير القديمة التي استُخدم فيها رقم مخطط واحد لبنيتين
     * مختلفتين. لا يُحذف شيء إذا وُجد أي سجل للمستخدم؛ أما قاعدة فارغة تمامًا
     * وغير قابلة للترحيل فتُعاد تهيئتها بدل إبقاء التطبيق في حلقة انهيار.
     * (إصلاح 4.1): في حال تعطل جداول الموسوعة أو الراية القابلة لإعادة البناء،
     * يتم إسقاط جداول الكاش وحدها وإعادة بنائها دون المساس ببيانات الموكلين والقضايا.
     */
    fun openWithSafeEmptyRecovery(context: Context, databaseName: String, build: (Context) -> AppDatabase): AppDatabase {
        var database = build(context)
        try {
            // إجبار Room على تنفيذ الترحيل والتحقق الآن، داخل كتلة الاستثناء،
            // بدل تأجيل الخطأ إلى أول استعلام في واجهة المستخدم.
            database.openHelper.writableDatabase
            return database
        } catch (openError: Exception) {
            runCatching { database.close() }
            if (!isDatabaseSafelyEmpty(context, databaseName)) {
                val recovered = tryRepairRegenerableTables(context, databaseName)
                if (recovered) {
                    try {
                        database = build(context)
                        database.openHelper.writableDatabase
                        return database
                    } catch (_: Exception) {
                        runCatching { database.close() }
                    }
                }
                throw openError
            }

            val deleted = context.deleteDatabase(databaseName)
            if (!deleted && context.getDatabasePath(databaseName).exists()) throw openError

            database = build(context)
            database.openHelper.writableDatabase
            return database
        }
    }

    /** إصلاح 4.1: تنظيف جداول كاش المكتبة والموسوعة القابلة لإعادة الاستيراد دون لمس أي بيانات مستخدم. */
    private fun tryRepairRegenerableTables(context: Context, databaseName: String): Boolean {
        val file = context.getDatabasePath(databaseName)
        if (!file.exists()) return false
        return try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { sqlite ->
                val regenerableTables = listOf(
                    "encyclopedia_law_articles",
                    "encyclopedia_import_state",
                    "alraaya_articles",
                    "alraaya_import_state",
                )
                regenerableTables.forEach { tbl ->
                    runCatching { sqlite.execSQL("DROP TABLE IF EXISTS `$tbl`") }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /** يفحص كل جداول بيانات المستخدم، ويتجاهل فقط جداول Room وكاش الموسوعة والراية القابل لإعادة البناء. */
    private fun isDatabaseSafelyEmpty(context: Context, databaseName: String): Boolean {
        val file = context.getDatabasePath(databaseName)
        if (!file.exists()) return true
        return try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { sqlite ->
                val tables = mutableListOf<String>()
                sqlite.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'",
                    null,
                ).use { cursor ->
                    while (cursor.moveToNext()) tables += cursor.getString(0)
                }

                val regenerablePrefixes = listOf(
                    "encyclopedia_law_articles",
                    "encyclopedia_import_state",
                    "alraaya_articles",
                    "alraaya_import_state",
                )
                val userTables = tables.filterNot { table ->
                    table == "android_metadata" ||
                        table == "room_master_table" ||
                        regenerablePrefixes.any { prefix -> table.startsWith(prefix) }
                }

                userTables.none { table ->
                    val escaped = table.replace("`", "``")
                    sqlite.rawQuery("SELECT 1 FROM `$escaped` LIMIT 1", null).use { it.moveToFirst() }
                }
            }
        } catch (_: Exception) {
            // عند تعذر إثبات أن القاعدة فارغة نحافظ عليها ولا نخاطر بحذفها.
            false
        }
    }
}
