package com.josephlawyer.app.library.encyclopedia.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.sqlite.db.SupportSQLiteQuery
import com.josephlawyer.app.library.encyclopedia.data.LawDocumentSummary
import com.josephlawyer.app.library.encyclopedia.data.LawIndexEntry

/**
 * النسخة المفهرسة من مادة قانونية. تحفظ الحقول اللازمة للعرض فقط. البحث النصي
 * يعتمد على مطابقة احتوائية مباشرة (instr) على searchText المطبّع والمجهز
 * مسبقًا — الطريقة المتعارف عليها والمطابقة لأسلوب موسوعة الراية، دون فهرس
 * FTS4 منفصل يتطلب مزامنة يدوية عند كل استيراد.
 */
@Entity(
    tableName = "encyclopedia_law_articles",
    indices = [
        Index(value = ["sourceAsset", "serial"], unique = true),
        Index(value = ["sourceAsset", "documentKey", "serialNumber"]),
        Index(value = ["sourceAsset", "articleNumberInt"]),
        Index(value = ["sourceAsset", "documentTitle"]),
    ],
)
data class EncyclopediaLawArticleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceAsset: String = "",
    val serial: String = "",
    val serialNumber: Int = Int.MAX_VALUE,
    val law: String = "",
    val info: String = "",
    val book: String = "",
    val section: String = "",
    val chapter: String = "",
    val part: String = "",
    val subheading: String = "",
    val amendment: String = "",
    val amendmentHeading: String = "",
    val articleNumber: String = "",
    val articleNumberInt: Int = Int.MAX_VALUE,
    val articleLabel: String = "",
    val displayLabel: String = "",
    val body: String = "",
    val paragraphsJson: String = "[]",
    val levelsJson: String = "[]",
    val modified: Boolean = false,
    val amended: Boolean = false,
    val hasRedText: Boolean = false,
    val isDeletedText: Boolean = false,
    val markedModified: Boolean = false,
    val documentKey: String = "",
    val documentTitle: String = "",
    val documentInfo: String = "",
    val hierarchyLabel: String = "",
    val pathLabel: String = "",
    /** عناوين الفهرس مفصولة بمحرف تحكم لا يظهر للمستخدم. */
    val indexText: String = "",
    /** نص البحث المطبّع — يُطابَق مباشرة عبر instr() بدل فهرس FTS منفصل. */
    val searchText: String = "",
)

@Entity(tableName = "encyclopedia_import_state")
data class EncyclopediaImportState(
    @PrimaryKey val sourceAsset: String,
    val articleCount: Int,
    val schemaVersion: Int,
    val importedAt: Long,
)

/**
 * إسقاط خفيف لمادة قانونية — يستبعد الأعمدة الثقيلة غير المستخدمة عند بناء
 * `LawArticle` (`paragraphsJson` غير مقروء إطلاقًا، و`indexText`/`searchText`
 * تُستخدمان فقط في شرط WHERE ولا تظهران في نتيجة العرض). نفس فكرة
 * `AlraayaArticleLite` في موسوعة الراية: تحميل أخف بكثير لكل مادة يسرّع فتح
 * الوثائق الكبيرة (آلاف المواد) بشكل ملحوظ دون أي تغيير في الشكل المعروض.
 */
data class EncyclopediaLawArticleLite(
    val serial: String,
    val law: String,
    val info: String,
    val book: String,
    val section: String,
    val chapter: String,
    val part: String,
    val subheading: String,
    val amendment: String,
    val amendmentHeading: String,
    val articleNumber: String,
    val articleLabel: String,
    val body: String,
    val levelsJson: String,
    val modified: Boolean,
    val amended: Boolean,
    val hasRedText: Boolean,
    val isDeletedText: Boolean,
    val displayLabel: String,
    val markedModified: Boolean,
)

@Dao
interface EncyclopediaLawArticleDao {
    @Query("SELECT * FROM encyclopedia_import_state WHERE sourceAsset = :sourceAsset LIMIT 1")
    suspend fun importState(sourceAsset: String): EncyclopediaImportState?

    @Query("SELECT COUNT(*) FROM encyclopedia_law_articles WHERE sourceAsset = :sourceAsset")
    suspend fun countBySource(sourceAsset: String): Int

    @Query("SELECT DISTINCT sourceAsset FROM encyclopedia_law_articles WHERE sourceAsset LIKE :assetPrefix || '%'")
    suspend fun sourceKeysStartingWith(assetPrefix: String): List<String>

    @Query("DELETE FROM encyclopedia_law_articles WHERE sourceAsset = :sourceAsset")
    suspend fun deleteBySource(sourceAsset: String)

    @Query("DELETE FROM encyclopedia_import_state WHERE sourceAsset = :sourceAsset")
    suspend fun deleteImportState(sourceAsset: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportState(state: EncyclopediaImportState)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArticles(articles: List<EncyclopediaLawArticleEntity>): List<Long>

    @Transaction
    suspend fun replaceSource(
        sourceAsset: String,
        articles: List<EncyclopediaLawArticleEntity>,
        schemaVersion: Int,
    ) {
        deleteImportState(sourceAsset)
        deleteBySource(sourceAsset)
        articles.chunked(300).forEach { chunk -> insertArticles(chunk) }
        insertImportState(
            EncyclopediaImportState(
                sourceAsset = sourceAsset,
                articleCount = articles.size,
                schemaVersion = schemaVersion,
                importedAt = System.currentTimeMillis(),
            ),
        )
    }

    @Query(
        """
        SELECT documentKey, MIN(documentTitle) AS name,
               COALESCE((SELECT documentInfo FROM encyclopedia_law_articles firstArticle
                         WHERE firstArticle.sourceAsset = :sourceAsset
                           AND firstArticle.documentKey = encyclopedia_law_articles.documentKey
                         ORDER BY firstArticle.serialNumber ASC LIMIT 1), '') AS info,
               COALESCE((SELECT body FROM encyclopedia_law_articles firstArticle
                         WHERE firstArticle.sourceAsset = :sourceAsset
                           AND firstArticle.documentKey = encyclopedia_law_articles.documentKey
                         ORDER BY firstArticle.serialNumber ASC LIMIT 1), '') AS openingText,
               COUNT(*) AS count, MIN(serialNumber) AS firstSerial
        FROM encyclopedia_law_articles
        WHERE sourceAsset = :sourceAsset
        GROUP BY documentKey
        ORDER BY firstSerial ASC
        """,
    )
    suspend fun documentGroups(sourceAsset: String): List<LawDocumentSummary>

    @Query(
        """
        SELECT levelsJson, book, section, chapter, part, subheading, amendment, amendmentHeading
        FROM encyclopedia_law_articles
        WHERE sourceAsset = :sourceAsset AND documentKey = :documentKey
        ORDER BY serialNumber ASC
        """,
    )
    suspend fun documentIndex(sourceAsset: String, documentKey: String): List<LawIndexEntry>

    /**
     * جلب مواد وثيقة بإسقاط خفيف (بدون paragraphsJson/indexText/searchText) مع
     * تطبيق فلترة الفهرس والبحث النصي كاملة داخل SQLite عبر استعلام مبني ديناميكيًا
     * (انظر [com.josephlawyer.app.library.encyclopedia.data.EncyclopediaRepository]). هذا يطابق
     * أسلوب موسوعة الراية تمامًا: القائمة تُحمَّل خفيفة من قاعدة البيانات مباشرة
     * دون تحميل آلاف المواد الكاملة إلى الذاكرة ثم فلترتها في Kotlin.
     */
    @RawQuery
    suspend fun articlesLite(query: SupportSQLiteQuery): List<EncyclopediaLawArticleLite>

    /** عدّاد مطابق لنفس شروط [articlesLite] دون تحميل أي صفوف فعلية. */
    @RawQuery
    suspend fun articlesLiteCount(query: SupportSQLiteQuery): Int
}
