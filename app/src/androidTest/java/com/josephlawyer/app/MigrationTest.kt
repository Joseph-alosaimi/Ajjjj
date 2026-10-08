package com.josephlawyer.app

import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import com.josephlawyer.app.core.data.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * إصلاح 8: اختبارات الترحيل للقفزات الأخيرة (24→25، 25→26، 26→27، 27→28).
 *
 * لا توجد لقطات مخطط للإصدارات 1–27 (كان exportSchema=false حينها)، لذلك تُبنى
 * الجداول بالشكل الذي كانت عليه قبل كل ترحيل يدويًا على قاعدة SQLite خام، ثم يُستدعى
 * migrate() مباشرة ويُتحقق من الأعمدة/الجداول الناتجة. أما 28 وما بعده فيمكن اختباره
 * عبر [MigrationTestHelper] بالاعتماد على app/schemas/…/28.json.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun rawDb(name: String): SupportSQLiteDatabase {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = File(context.cacheDir, name).also { it.delete() }
        val sqlite = SQLiteDatabase.openOrCreateDatabase(file, null)
        sqlite.close()
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(file.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {}
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        return FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase
    }

    private fun columns(db: SupportSQLiteDatabase, table: String): Set<String> {
        val out = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { c ->
            val idx = c.getColumnIndex("name")
            while (c.moveToNext()) out += c.getString(idx)
        }
        return out
    }

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='$table'").use {
            it.moveToFirst() && it.getInt(0) > 0
        }

    @Test
    fun migrate24To25AddsUpdatedAtColumns() {
        val db = rawDb("m24.db")
        db.execSQL("CREATE TABLE clients (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE cases (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, createdAt INTEGER NOT NULL)")
        db.execSQL("INSERT INTO clients(name, createdAt) VALUES ('a', 123)")
        AppDatabase.MIGRATION_24_25.migrate(db)
        assertTrue(columns(db, "clients").contains("updatedAt"))
        assertTrue(columns(db, "cases").contains("updatedAt"))
        db.query("SELECT updatedAt FROM clients").use { c -> c.moveToFirst(); assertEquals(123L, c.getLong(0)) }
        db.close()
    }

    @Test
    fun migrate25To26AddsSortOrder() {
        val db = rawDb("m25.db")
        db.execSQL("CREATE TABLE attachments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, addedAt INTEGER NOT NULL)")
        db.execSQL("INSERT INTO attachments(addedAt) VALUES (77)")
        AppDatabase.MIGRATION_25_26.migrate(db)
        assertTrue(columns(db, "attachments").contains("sortOrder"))
        db.query("SELECT sortOrder FROM attachments").use { c -> c.moveToFirst(); assertEquals(77L, c.getLong(0)) }
        db.close()
    }

    @Test
    fun migrate26To28CreatesOfficeFilesWithColor() {
        val db = rawDb("m26.db")
        db.execSQL("CREATE TABLE clients (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
        db.execSQL("CREATE TABLE cases (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
        AppDatabase.MIGRATION_26_27.migrate(db)
        assertTrue(tableExists(db, "office_files"))
        AppDatabase.MIGRATION_27_28.migrate(db)
        assertTrue(columns(db, "office_files").contains("color"))
        db.close()
    }

    @Test
    fun openLatestSchemaWithHelper() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        helper.createDatabase("m28.db", 28).close()
        val db = Room.databaseBuilder(context, AppDatabase::class.java, "m28.db").build()
        db.openHelper.writableDatabase
        db.close()
    }
}
