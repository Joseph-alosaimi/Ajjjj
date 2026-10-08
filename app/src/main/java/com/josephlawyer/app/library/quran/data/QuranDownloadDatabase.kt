package com.josephlawyer.app.library.quran.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

data class DownloadedSurahEntity(
    val reciterId: Int,
    val reciterName: String,
    val surahNumber: Int,
    val fileName: String,
    val relativePath: String,
    val fileSize: Long,
    val downloadedAt: Long = System.currentTimeMillis(),
    val isValid: Boolean = true,
)

data class DualVerificationResult(
    val verifiedCount: Int = 0,
    val autoDiscoveredCount: Int = 0,
    val correctedMissingCount: Int = 0,
    val incompleteCount: Int = 0,
    val totalSize: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val isSuccess: Boolean = true,
    val message: String = "",
)

/**
 * قاعدة بيانات SQLite محلية لفهرسة تلاوات القرآن المنزّلة على الجهاز.
 * تُحفظ في مجلد قواعد بيانات التطبيق ويُحدّثها [AudioDownloader] عند
 * اكتمال/حذف أي تنزيل لتبقى مرجعاً دائماً للملفات المحلية.
 */
class QuranDownloadDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_NAME (
                $COL_RECITER_ID INTEGER NOT NULL,
                $COL_RECITER_NAME TEXT NOT NULL,
                $COL_SURAH_NUMBER INTEGER NOT NULL,
                $COL_FILE_NAME TEXT NOT NULL,
                $COL_RELATIVE_PATH TEXT NOT NULL,
                $COL_FILE_SIZE INTEGER NOT NULL,
                $COL_DOWNLOADED_AT INTEGER NOT NULL,
                $COL_IS_VALID INTEGER NOT NULL DEFAULT 1,
                PRIMARY KEY ($COL_RECITER_ID, $COL_SURAH_NUMBER)
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // إذا تغير المخطط في المستقبل
    }

    fun insertOrUpdate(entity: DownloadedSurahEntity): Boolean {
        return try {
            val db = writableDatabase
            val values = ContentValues().apply {
                put(COL_RECITER_ID, entity.reciterId)
                put(COL_RECITER_NAME, entity.reciterName)
                put(COL_SURAH_NUMBER, entity.surahNumber)
                put(COL_FILE_NAME, entity.fileName)
                put(COL_RELATIVE_PATH, entity.relativePath)
                put(COL_FILE_SIZE, entity.fileSize)
                put(COL_DOWNLOADED_AT, entity.downloadedAt)
                put(COL_IS_VALID, if (entity.isValid) 1 else 0)
            }
            db.insertWithOnConflict(TABLE_NAME, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting download entity", e)
            false
        }
    }

    fun getAll(): List<DownloadedSurahEntity> {
        val list = mutableListOf<DownloadedSurahEntity>()
        try {
            val db = readableDatabase
            db.query(
                TABLE_NAME,
                null,
                "$COL_IS_VALID = 1",
                null,
                null,
                null,
                "$COL_RECITER_ID ASC, $COL_SURAH_NUMBER ASC",
            ).use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(COL_RECITER_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(COL_RECITER_NAME)
                val surahIdx = cursor.getColumnIndexOrThrow(COL_SURAH_NUMBER)
                val fileIdx = cursor.getColumnIndexOrThrow(COL_FILE_NAME)
                val pathIdx = cursor.getColumnIndexOrThrow(COL_RELATIVE_PATH)
                val sizeIdx = cursor.getColumnIndexOrThrow(COL_FILE_SIZE)
                val timeIdx = cursor.getColumnIndexOrThrow(COL_DOWNLOADED_AT)
                val validIdx = cursor.getColumnIndexOrThrow(COL_IS_VALID)

                while (cursor.moveToNext()) {
                    list.add(
                        DownloadedSurahEntity(
                            reciterId = cursor.getInt(idIdx),
                            reciterName = cursor.getString(nameIdx),
                            surahNumber = cursor.getInt(surahIdx),
                            fileName = cursor.getString(fileIdx),
                            relativePath = cursor.getString(pathIdx),
                            fileSize = cursor.getLong(sizeIdx),
                            downloadedAt = cursor.getLong(timeIdx),
                            isValid = cursor.getInt(validIdx) == 1,
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting all downloads", e)
        }
        return list
    }

    fun getForReciter(reciterId: Int): List<DownloadedSurahEntity> {
        val list = mutableListOf<DownloadedSurahEntity>()
        try {
            val db = readableDatabase
            db.query(
                TABLE_NAME,
                null,
                "$COL_RECITER_ID = ? AND $COL_IS_VALID = 1",
                arrayOf(reciterId.toString()),
                null,
                null,
                "$COL_SURAH_NUMBER ASC",
            ).use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(COL_RECITER_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(COL_RECITER_NAME)
                val surahIdx = cursor.getColumnIndexOrThrow(COL_SURAH_NUMBER)
                val fileIdx = cursor.getColumnIndexOrThrow(COL_FILE_NAME)
                val pathIdx = cursor.getColumnIndexOrThrow(COL_RELATIVE_PATH)
                val sizeIdx = cursor.getColumnIndexOrThrow(COL_FILE_SIZE)
                val timeIdx = cursor.getColumnIndexOrThrow(COL_DOWNLOADED_AT)
                val validIdx = cursor.getColumnIndexOrThrow(COL_IS_VALID)

                while (cursor.moveToNext()) {
                    list.add(
                        DownloadedSurahEntity(
                            reciterId = cursor.getInt(idIdx),
                            reciterName = cursor.getString(nameIdx),
                            surahNumber = cursor.getInt(surahIdx),
                            fileName = cursor.getString(fileIdx),
                            relativePath = cursor.getString(pathIdx),
                            fileSize = cursor.getLong(sizeIdx),
                            downloadedAt = cursor.getLong(timeIdx),
                            isValid = cursor.getInt(validIdx) == 1,
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting downloads for reciter $reciterId", e)
        }
        return list
    }

    fun get(reciterId: Int, surahNumber: Int): DownloadedSurahEntity? {
        try {
            val db = readableDatabase
            db.query(
                TABLE_NAME,
                null,
                "$COL_RECITER_ID = ? AND $COL_SURAH_NUMBER = ?",
                arrayOf(reciterId.toString(), surahNumber.toString()),
                null,
                null,
                null,
                "1",
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    return DownloadedSurahEntity(
                        reciterId = cursor.getInt(cursor.getColumnIndexOrThrow(COL_RECITER_ID)),
                        reciterName = cursor.getString(cursor.getColumnIndexOrThrow(COL_RECITER_NAME)),
                        surahNumber = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SURAH_NUMBER)),
                        fileName = cursor.getString(cursor.getColumnIndexOrThrow(COL_FILE_NAME)),
                        relativePath = cursor.getString(cursor.getColumnIndexOrThrow(COL_RELATIVE_PATH)),
                        fileSize = cursor.getLong(cursor.getColumnIndexOrThrow(COL_FILE_SIZE)),
                        downloadedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_DOWNLOADED_AT)),
                        isValid = cursor.getInt(cursor.getColumnIndexOrThrow(COL_IS_VALID)) == 1,
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting record ($reciterId, $surahNumber)", e)
        }
        return null
    }

    fun delete(reciterId: Int, surahNumber: Int): Boolean {
        return try {
            val db = writableDatabase
            db.delete(
                TABLE_NAME,
                "$COL_RECITER_ID = ? AND $COL_SURAH_NUMBER = ?",
                arrayOf(reciterId.toString(), surahNumber.toString()),
            ) > 0
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting record ($reciterId, $surahNumber)", e)
            false
        }
    }

    fun deleteAllForReciter(reciterId: Int): Int {
        return try {
            val db = writableDatabase
            db.delete(
                TABLE_NAME,
                "$COL_RECITER_ID = ?",
                arrayOf(reciterId.toString()),
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting all for reciter $reciterId", e)
            0
        }
    }

    companion object {
        private const val TAG = "QuranDownloadDB"
        private const val DB_NAME = "qoraan_downloads.db"
        private const val DB_VERSION = 1

        const val TABLE_NAME = "quran_downloads"
        const val COL_RECITER_ID = "reciter_id"
        const val COL_RECITER_NAME = "reciter_name"
        const val COL_SURAH_NUMBER = "surah_number"
        const val COL_FILE_NAME = "file_name"
        const val COL_RELATIVE_PATH = "relative_path"
        const val COL_FILE_SIZE = "file_size"
        const val COL_DOWNLOADED_AT = "downloaded_at"
        const val COL_IS_VALID = "is_valid"
    }
}
