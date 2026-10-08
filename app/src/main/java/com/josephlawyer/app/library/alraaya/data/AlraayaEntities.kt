package com.josephlawyer.app.library.alraaya.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * مادة قانونية من موسوعة الراية مخزّنة في Room.
 * الأقسام (المذكرة، الأحكام، شرح خبراء، الفقه) تُخزّن كنص JSON.
 */
@Entity(
    tableName = "alrayh_articles",
    indices = [
        Index(value = ["sourceFile", "lawName", "articleNumber"], unique = true),
        Index(value = ["sourceFile", "lawName"]),
    ],
)
data class AlraayaArticleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceFile: String = "",
    val category: String = "",
    val lawName: String = "",
    val articleNumber: String = "",
    val articleNumberInt: Int = Int.MAX_VALUE,
    /**
     * موضع المادة ضمن ترتيب المستند الأصلي (ترتيب القراءة القانوني الصحيح).
     * يُستخدم للفرز بدل articleNumberInt الذي كان يفشل مع المواد المكررة
     * («18 مكرر»، «8(مكرراً)» ...) فيدفعها جميعًا إلى نهاية القائمة بترتيب
     * مبعثر ويجعلها تبدو مفقودة. ترتيب المستند يضع كل مادة مكررة مباشرةً بعد
     * أصلها كما في القانون.
     */
    val orderIndex: Int = 0,
    val articleText: String = "",
    /** أقسام المادة مخزّنة كـ JSON: {"المذكرة الإيضاحية": "...", ...} */
    val sectionsJson: String = "{}",
    /**
     * أسماء أقسام المادة فقط (مفصولة بـ «|») — حقل خفيف يُعرض في بطاقة القائمة
     * لبيان الشروح المتوفّرة (المذكرة/الأحكام/الشرح/الفقه) دون تحميل نصوصها الضخمة.
     */
    val sectionNames: String = "",
    /** نص البحث المطبّع — نص المادة فقط بدون الأقسام */
    val searchText: String = "",
)

@Entity(tableName = "alrayh_import_state")
data class AlraayaImportState(
    @PrimaryKey val sourceFile: String,
    val articleCount: Int,
    val schemaVersion: Int,
    val importedAt: Long,
)

/**
 * مادة محفوظة من موسوعة الراية. نخزن نسخة مكتفية ذاتيًا من النص والشروح حتى تبقى
 * المحفوظات والملاحظة متاحة بعد مغادرة الشاشة، وبعد إعادة تشغيل التطبيق، وكذلك
 * داخل النسخة الاحتياطية حتى لو لم يكن كاش الموسوعة قد أُعيد استيراده بعد.
 */
@Serializable
@Entity(
    tableName = "saved_alrayh_articles",
    indices = [Index(value = ["lawName"])],
)
data class SavedAlraayaArticleEntity(
    @PrimaryKey val key: String,
    val lawName: String,
    val articleNumber: String,
    val articleText: String,
    val sectionsJson: String = "{}",
    val note: String = "",
    val savedAt: Long = 0L,
)

/** ملخص قانون لعرضه في قائمة القوانين */
data class AlraayaLawSummary(
    val lawName: String,
    val category: String,
    val count: Int,
)

/**
 * إسقاط خفيف لمادة عند عرض القائمة — يستبعد sectionsJson الضخم (قد يبلغ عشرات
 * الميغابايتات لكامل القانون المدني). تُحمَّل الأقسام الكاملة عند فتح المادة فقط،
 * فتُصبح القائمة سريعة الفتح والتصفح.
 */
data class AlraayaArticleLite(
    val id: Long,
    val articleNumber: String,
    val articleText: String,
    val hasSections: Boolean,
    /** أسماء الأقسام المتوفّرة مفصولة بـ «|» (للعرض في البطاقة). */
    val sectionNames: String = "",
)

@Dao
interface AlraayaArticleDao {
    @Query("SELECT * FROM alrayh_import_state WHERE sourceFile = :sourceFile LIMIT 1")
    suspend fun importState(sourceFile: String): AlraayaImportState?

    @Query("SELECT COUNT(*) FROM alrayh_articles WHERE sourceFile = :sourceFile")
    suspend fun countBySource(sourceFile: String): Int

    @Query("DELETE FROM alrayh_articles WHERE sourceFile = :sourceFile")
    suspend fun deleteBySource(sourceFile: String)

    @Query("DELETE FROM alrayh_import_state WHERE sourceFile = :sourceFile")
    suspend fun deleteImportState(sourceFile: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportState(state: AlraayaImportState)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArticles(articles: List<AlraayaArticleEntity>)

    @Transaction
    suspend fun replaceSource(sourceFile: String, articles: List<AlraayaArticleEntity>, schemaVersion: Int) {
        deleteImportState(sourceFile)
        deleteBySource(sourceFile)
        articles.chunked(300).forEach { insertArticles(it) }
        insertImportState(AlraayaImportState(sourceFile = sourceFile, articleCount = articles.size, schemaVersion = schemaVersion, importedAt = System.currentTimeMillis()))
    }

    /** قائمة القوانين في قسم معين */
    @Query("""
        SELECT lawName, category, COUNT(*) AS count
        FROM alrayh_articles
        WHERE category = :category
        GROUP BY lawName
        ORDER BY MIN(id) ASC
    """)
    suspend fun lawsByCategory(category: String): List<AlraayaLawSummary>

    /** كل القوانين المتاحة */
    @Query("""
        SELECT lawName, category, COUNT(*) AS count
        FROM alrayh_articles
        GROUP BY lawName, category
        ORDER BY MIN(id) ASC
    """)
    suspend fun allLaws(): List<AlraayaLawSummary>

    /** مواد قانون معين — بدون بحث (بترتيب المستند القانوني الصحيح) */
    @Query("""
        SELECT * FROM alrayh_articles
        WHERE lawName = :lawName
        ORDER BY orderIndex ASC
    """)
    suspend fun articlesByLaw(lawName: String): List<AlraayaArticleEntity>

    /** مواد قانون معين — مع بحث في نص المادة فقط (بترتيب المستند القانوني الصحيح) */
    @Query("""
        SELECT * FROM alrayh_articles
        WHERE lawName = :lawName AND searchText LIKE '%' || :query || '%'
        ORDER BY orderIndex ASC
    """)
    suspend fun searchArticles(lawName: String, query: String): List<AlraayaArticleEntity>

    /** عدد مواد قانون */
    @Query("SELECT COUNT(*) FROM alrayh_articles WHERE lawName = :lawName")
    suspend fun articleCount(lawName: String): Int

    /**
     * إسقاط خفيف لمواد قانون (بدون sectionsJson) لعرض القائمة بسرعة.
     * `hasSections` = هل توجد أقسام؟ يُشتقّ من `sectionNames` الخفيف (يُملأ بأسماء
     * الأقسام عند الاستيراد) بدل `LENGTH(sectionsJson)` الذي كان يجبر SQLite على
     * قراءة نص الشروح الضخم (عشرات الميجابايتات) لمجرد معرفة وجود أقسام.
     */
    @Query("""
        SELECT id, articleNumber, articleText,
               (sectionNames != '') AS hasSections, sectionNames
        FROM alrayh_articles
        WHERE lawName = :lawName
        ORDER BY orderIndex ASC
    """)
    suspend fun articlesLiteByLaw(lawName: String): List<AlraayaArticleLite>

    /** إسقاط خفيف مع بحث في نص المادة فقط */
    @Query("""
        SELECT id, articleNumber, articleText,
               (sectionNames != '') AS hasSections, sectionNames
        FROM alrayh_articles
        WHERE lawName = :lawName AND searchText LIKE '%' || :query || '%'
        ORDER BY orderIndex ASC
    """)
    suspend fun searchArticlesLite(lawName: String, query: String): List<AlraayaArticleLite>

    /** جلب مادة واحدة كاملة (مع أقسامها) عند فتح تفاصيلها */
    @Query("SELECT * FROM alrayh_articles WHERE id = :id LIMIT 1")
    suspend fun articleById(id: Long): AlraayaArticleEntity?
}

@Dao
interface SavedAlraayaArticleDao {
    @Query("SELECT * FROM saved_alrayh_articles ORDER BY savedAt DESC")
    fun all(): Flow<List<SavedAlraayaArticleEntity>>

    @Query("SELECT * FROM saved_alrayh_articles ORDER BY savedAt DESC")
    suspend fun allOnce(): List<SavedAlraayaArticleEntity>

    @Query("SELECT * FROM saved_alrayh_articles WHERE `key` = :key LIMIT 1")
    suspend fun byKey(key: String): SavedAlraayaArticleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(article: SavedAlraayaArticleEntity)

    @Query("DELETE FROM saved_alrayh_articles WHERE `key` = :key")
    suspend fun deleteByKey(key: String)

    @Query("UPDATE saved_alrayh_articles SET note = :note WHERE `key` = :key")
    suspend fun updateNote(key: String, note: String)

    @Query("DELETE FROM saved_alrayh_articles")
    suspend fun clear()
}
