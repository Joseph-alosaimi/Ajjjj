package com.josephlawyer.app.library

import android.content.Context
import androidx.room.withTransaction
import com.josephlawyer.app.core.data.AppDatabase
import com.josephlawyer.app.library.sanhoury.data.SanhouryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * يحذف بيانات الموسوعات القانونية المحملة من مجلد التطبيق وقاعدة البيانات لتقليل حجم التطبيق،
 * دون لمس القرآن أو الأحاديث أو بيانات المكتب والمحفوظات الشخصية.
 */
object LegalLibraryDataCleaner {
    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val db = AppDatabase.get(app)
        db.withTransaction {
            val sql = db.openHelper.writableDatabase
            sql.execSQL("DELETE FROM encyclopedia_law_articles")
            sql.execSQL("DELETE FROM encyclopedia_import_state")
            sql.execSQL("DELETE FROM alrayh_articles")
            sql.execSQL("DELETE FROM alrayh_import_state")
        }

        // حذف مجلد البيانات المحملة للموسوعات بالكامل من مجلد التطبيق filesDir/remote_assets لتقليل حجم التطبيق
        val root = File(app.filesDir, "remote_assets")
        if (root.exists()) {
            root.deleteRecursively()
        }
        root.mkdirs()

        // حذف أي ملفات مؤقتة للموسوعات من مجلد الكاش
        val cacheAssets = File(app.cacheDir, "remote_assets")
        if (cacheAssets.exists()) {
            cacheAssets.deleteRecursively()
        }

        // تفريغ الذاكرة المؤقتة لمجلدات السنهوري
        SanhouryRepository(app).clearLoadedDocuments()

        // تصفير إعدادات التحقق من التعاليق
        runCatching {
            app.getSharedPreferences("taaliq_verify_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        }

        // تفريغ قاعدة البيانات واسترجاع المساحة المحررة (VACUUM) لتقليص حجم ملف قاعدة البيانات على القرص
        try {
            val sql = db.openHelper.writableDatabase
            sql.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
            sql.execSQL("VACUUM")
            sql.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
        } catch (_: Exception) {}
    }
}
