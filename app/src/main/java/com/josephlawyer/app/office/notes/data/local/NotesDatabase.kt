package com.josephlawyer.app.office.notes.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.josephlawyer.app.BuildConfig
import com.josephlawyer.app.office.notes.data.model.Note

/**
 * قاعدة الملاحظات المنفصلة.
 *
 * إصلاح 9: أُزيل `fallbackToDestructiveMigration()` من مسار الإنتاج — كان أي رفع
 * لرقم الإصدار يمسح ملاحظات المستخدم بصمت. الترحيلات الآن صريحة عبر [MIGRATIONS]
 * (كل رفع للإصدار يجب أن يضيف Migration مقابلًا هنا، وإلا يفشل الفتح بوضوح بدل
 * حذف البيانات). يُسمح بالمسار المدمّر في بناء debug فقط لتسريع التطوير.
 * تصدير المخطط مفعّل لتمكين اختبار الترحيلات المستقبلية عبر MigrationTestHelper.
 */
@Database(entities = [Note::class], version = 2, exportSchema = true)
abstract class NotesDatabase : RoomDatabase() {

    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: NotesDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN isCompleted INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** الترحيلات الصريحة لقاعدة الملاحظات. */
        internal val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        fun getDatabase(context: Context): NotesDatabase {
            return INSTANCE ?: synchronized(this) {
                val builder = Room.databaseBuilder(
                    context.applicationContext,
                    NotesDatabase::class.java,
                    "notes_database"
                )
                    .addMigrations(*MIGRATIONS)
                // إصلاح 4.2: عدم استخدام fallbackToDestructiveMigration مطلقًا (حتى في debug)
                // لحماية ملاحظات المستخدمين من الحذف العرضي عند الاختبار.
                val instance = builder.build()
                INSTANCE = instance
                instance
            }
        }
    }
}
