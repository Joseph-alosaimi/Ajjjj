package com.josephlawyer.app.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.josephlawyer.app.library.encyclopedia.data.EncyclopediaImportState
import com.josephlawyer.app.library.encyclopedia.data.EncyclopediaLawArticleDao
import com.josephlawyer.app.library.encyclopedia.data.EncyclopediaLawArticleEntity
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.SavedCassation
import com.josephlawyer.app.online.data.SavedJudicialRule
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.SavedNotice

import com.josephlawyer.app.online.data.SavedAdenCassationDao
import com.josephlawyer.app.online.data.SavedCassationDao
import com.josephlawyer.app.online.data.SavedJudicialRuleDao
import com.josephlawyer.app.online.data.SavedLawArticleDao
import com.josephlawyer.app.online.data.SavedLawyerDao
import com.josephlawyer.app.online.data.SavedNoticeDao

/**
 * ===================== تجزئة AppDatabase =====================
 * يقتصر هذا الملف على تعريف مخطط Room وقائمة DAOs وبناء النسخة الوحيدة.
 * ما كان معه سابقًا نُقل إلى ملفات مجاورة بلا أي تغيير في السلوك:
 *   • AppDatabaseMigrations.kt — سلسلة الترحيلات 1→28 (كانت مفصولة مسبقًا).
 *   • AppDatabaseRecovery.kt   — شبكة أمان الفتح وإصلاح جداول الكاش.
 */

@Database(
    entities = [
        Client::class,
        CaseEntity::class,
        Session::class,
        Judgment::class,
        Execution::class,
        Attachment::class,
        Alert::class,
        AdminTask::class,
        OfficeFile::class,
        SavedLawyer::class,
        SavedCassation::class,
        SavedNotice::class,
        SavedAdenCassation::class,
        SavedJudicialRule::class,
        SavedLawArticle::class,
        EncyclopediaLawArticleEntity::class,
        EncyclopediaImportState::class,
        com.josephlawyer.app.library.alraaya.data.AlraayaArticleEntity::class,
        com.josephlawyer.app.library.alraaya.data.AlraayaImportState::class,
        com.josephlawyer.app.library.alraaya.data.SavedAlraayaArticleEntity::class,
    ],
    version = 28,
    // === تصدير المخطط مفعَّل (exportSchema = true) ===
    // Room يحفظ لقطة JSON لمخطط كل إصدار في app/schemas/ (المسار مضبوط عبر
    // ksp { arg("room.schemaLocation", ...) } في app/build.gradle.kts). اللقطة
    // المتوفّرة حاليًا هي 28.json فقط، لأن التصدير لم يكن مفعّلًا في الإصدارات 1‑27.
    // لذلك تختبر androidTest/MigrationTest.kt القفزات الأربع الأخيرة (24→25، 25→26،
    // 26→28) ببناء الجداول يدويًا على قاعدة SQLite خام، بينما تُفتح النسخة 28 نفسها
    // عبر MigrationTestHelper اعتمادًا على اللقطة. أي إصدار جديد (29 فما فوق) يصبح
    // قابلًا للاختبار الآلي الكامل لتوفّر لقطة الإصدار السابق له.
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clientDao(): ClientDao
    abstract fun caseDao(): CaseDao
    abstract fun sessionDao(): SessionDao
    abstract fun judgmentDao(): JudgmentDao
    abstract fun executionDao(): ExecutionDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun alertDao(): AlertDao
    abstract fun adminTaskDao(): AdminTaskDao
    abstract fun officeFileDao(): OfficeFileDao
    abstract fun savedLawyerDao(): SavedLawyerDao
    abstract fun savedCassationDao(): SavedCassationDao
    abstract fun savedNoticeDao(): SavedNoticeDao
    abstract fun savedAdenCassationDao(): SavedAdenCassationDao
    abstract fun savedJudicialRuleDao(): SavedJudicialRuleDao
    abstract fun savedLawArticleDao(): SavedLawArticleDao
    abstract fun encyclopediaLawArticleDao(): EncyclopediaLawArticleDao
    abstract fun alraayaArticleDao(): com.josephlawyer.app.library.alraaya.data.AlraayaArticleDao
    abstract fun savedAlraayaArticleDao(): com.josephlawyer.app.library.alraaya.data.SavedAlraayaArticleDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        // وكلاء للتوافق مع androidTest/MigrationTest.kt (إصلاح 1.1)
        internal val MIGRATION_23_24 get() = AppDatabaseMigrations.MIGRATION_23_24
        internal val MIGRATION_24_25 get() = AppDatabaseMigrations.MIGRATION_24_25
        internal val MIGRATION_25_26 get() = AppDatabaseMigrations.MIGRATION_25_26
        internal val MIGRATION_26_27 get() = AppDatabaseMigrations.MIGRATION_26_27
        internal val MIGRATION_27_28 get() = AppDatabaseMigrations.MIGRATION_27_28

        private const val DATABASE_NAME = "law_office.db"

        /**
         * إصلاح 8: الحد الأدنى المدعوم رسميًا للترقية المباشرة.
         * لا توجد لقطات مخطط للإصدارات 1–27 (لم يكن exportSchema مفعّلًا حينها)، لذا
         * الترقية من تلك الإصدارات تعتمد على سلسلة الترحيلات اليدوية في
         * [AppDatabaseMigrations] فقط. القفزات الأخيرة (24→28) مغطاة باختبارات
         * androidTest/MigrationTest.kt؛ أما الأقدم فتبقى مدعومة كأفضل جهد عبر
         * الترحيلات نفسها. لا يُستخدم fallbackToDestructiveMigration في الإنتاج مطلقًا —
         * الاستعادة الوحيدة ([AppDatabaseRecovery]) تقتصر على قاعدة فارغة تمامًا من
         * بيانات المستخدم، أو على إسقاط جداول الكاش القابلة لإعادة البناء وحدها.
         */
        const val MIN_TESTED_UPGRADE_VERSION = 24

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(*AppDatabaseMigrations.ALL)
                .build()

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppDatabaseRecovery
                    .openWithSafeEmptyRecovery(context.applicationContext, DATABASE_NAME, ::build)
                    .also { INSTANCE = it }
            }
    }
}
