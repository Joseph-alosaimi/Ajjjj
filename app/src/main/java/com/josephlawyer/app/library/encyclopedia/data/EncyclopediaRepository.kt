package com.josephlawyer.app.library.encyclopedia.data

import android.content.Context
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.josephlawyer.app.core.data.AppDatabase
import com.josephlawyer.app.core.data.local.EmbeddedJsonAssets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

/**
 * مصدر البيانات الوحيد لشاشة القوانين. يفك JSON.GZ ويستورد كل مجموعة مرة واحدة،
 * وبعدها تذهب كل القوائم والمواد والبحوث إلى استعلامات DAO مباشرة (مطابقة
 * احتوائية عبر instr() على searchText) بدل فلترة JSON داخل الواجهة.
 */
class EncyclopediaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.get(appContext)
    private val dao = database.encyclopediaLawArticleDao()
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        // الإصدار 12: تعديل وصف مجموعات العقود إلى «صيغ عقود مصرية وسعودية».
        const val INDEX_SCHEMA_VERSION = 12
    }

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun ensureImported(sourceAsset: String) = withContext(Dispatchers.IO) {
        val state = dao.importState(sourceAsset)
        val currentCount = dao.countBySource(sourceAsset)
        if (state?.schemaVersion == INDEX_SCHEMA_VERSION && state.articleCount > 0 && state.articleCount == currentCount) {
            return@withContext
        }

        val parsed = EmbeddedJsonAssets.openDecoded(appContext, sourceAsset).use { stream ->
            json.decodeFromStream<List<LawArticle>>(stream)
        }
        // فصل التعديلات المدمجة داخل نص المادة (في القوانين الإدارية/القضائية/الدستورية)
        // إلى مواد تعديل مستقلة تحمل عنوان مستوى «تعديل …» فتنعزل في شريط طيّ موحّد.
        val normalized = splitEmbeddedAmendments(parsed)
        val entities = prepareEntities(sourceAsset, normalized)

        database.withTransaction {
            // تنظيف مفاتيح الكاش القديمة مثل file.json#index-v2 قبل بناء المصدر الجديد.
            dao.sourceKeysStartingWith(sourceAsset).forEach { staleSource ->
                if (staleSource != sourceAsset) {
                    dao.deleteBySource(staleSource)
                    dao.deleteImportState(staleSource)
                }
            }
            dao.replaceSource(sourceAsset, entities, INDEX_SCHEMA_VERSION)
        }
    }

    suspend fun documents(sourceAsset: String, query: String): List<LawDocumentSummary> = withContext(Dispatchers.IO) {
        val documents = dao.documentGroups(sourceAsset)
        val tokens = query.normalizedForLawSearch().split(' ').filter { it.isNotBlank() }
        val filtered = if (tokens.isEmpty()) {
            documents
        } else {
            // مربع القائمة مخصص لأسماء القوانين فعلًا؛ لا نبحث هنا في آلاف المتون
            // حتى لا تظهر وثيقة لا يحتوي عنوانها على العبارة التي كتبها المستخدم.
            documents.filter { document ->
                val normalizedTitle = document.name.normalizedForLawSearch()
                tokens.all(normalizedTitle::contains)
            }
        }
        // ترتيب فئات العقود ترتيبًا منطقيًا موحّدًا (كان ترتيبها بحسب رقم التسلسل
        // في المصدر مبعثرًا: تظهر «صيغ الوكالات» بعيدًا عن «عقود الوكالة» وتتفرّق
        // الفئات العامة). الآن: العقود المسمّاة أبجديًا أولًا، ثم الفئات العامة
        // (أخرى/إقرارات/نماذج/صيغ) في نهاية القائمة.
        if (sourceAsset.startsWith("Legal_contracts")) sortContractCategories(filtered) else filtered
    }

    /** ترتيب فئات العقود: المسمّاة أبجديًا، والعامة في الأخير بترتيب ثابت. */
    private fun sortContractCategories(docs: List<LawDocumentSummary>): List<LawDocumentSummary> {
        // الفئات العامة تُدفع لنهاية القائمة بأولوية محددة
        val generalOrder = listOf("عقود أخرى", "إقرارات", "نماذج وصيغ أعمال التوثيق", "صيغ الوكالات")
        fun rank(name: String): Int {
            val idx = generalOrder.indexOfFirst { name.trim().startsWith(it) }
            return if (idx >= 0) 1_000 + idx else 0
        }
        return docs.sortedWith(
            compareBy<LawDocumentSummary> { rank(it.name) }
                .thenBy(java.text.Collator.getInstance(java.util.Locale("ar")).apply {
                    strength = java.text.Collator.PRIMARY
                }) { it.name.normalizedForLawSearch() },
        )
    }

    suspend fun documentIndex(sourceAsset: String, documentKey: String): List<LawIndexOption> = withContext(Dispatchers.IO) {
        val seen = linkedSetOf<String>()
        buildList {
            add(LawIndexOption("الكل", "كل الفهرس", 0))
            dao.documentIndex(sourceAsset, documentKey).forEach { entry ->
                val titles = entry.pathTitles(json)
                titles.indices.forEach { index ->
                    val key = titles.take(index + 1).joinToString(" / ")
                    if (seen.add(key)) add(LawIndexOption(key, titles[index], index + 1))
                }
            }
        }
    }

    suspend fun articles(
        sourceAsset: String,
        documentKey: String,
        indexKey: String,
        query: String,
    ): List<LawArticle> = withContext(Dispatchers.IO) {
        val token = indexToken(indexKey)
        val terms = query.normalizedForLawSearch().split(' ').filter { it.isNotBlank() }

        // مطابقة احتوائية عبر instr() على searchText المطبّع والمجهز مسبقًا مباشرة
        // داخل SQLite (بدل تحميل آلاف المواد الكاملة إلى الذاكرة وفلترتها في
        // Kotlin) — تدعم أجزاء الكلمات (مثل «حيح» داخل «صحيحة»)، تعدد الكلمات،
        // التشكيل، الهمزات، ة/ه، ى/ي، والأرقام العربية/الفارسية، مع إسقاط خفيف
        // (بدون paragraphsJson/indexText/searchText في المخرجات) — نفس أسلوب
        // موسوعة الراية بالضبط.
        dao.articlesLite(buildArticlesQuery(sourceAsset, documentKey, token, terms, countOnly = false))
            .map { it.toLawArticle(json) }
    }

    suspend fun articleCount(
        sourceAsset: String,
        documentKey: String,
        indexKey: String,
        query: String,
    ): Int = withContext(Dispatchers.IO) {
        val token = indexToken(indexKey)
        val terms = query.normalizedForLawSearch().split(' ').filter { it.isNotBlank() }
        dao.articlesLiteCount(buildArticlesQuery(sourceAsset, documentKey, token, terms, countOnly = true))
    }

    /**
     * يبني استعلامًا خامًا يطبّق فلترة الفهرس (indexText) وكل مصطلحات البحث
     * (searchText) داخل SQLite مباشرة، مع إسقاط الأعمدة الثقيلة غير المستخدمة
     * عند العرض عندما لا يكون عدًّا فقط. تفادي `SELECT *` هنا هو ما يجعل فتح
     * الوثائق الكبيرة (آلاف المواد) سريعًا بنفس درجة سرعة موسوعة الراية.
     */
    private fun buildArticlesQuery(
        sourceAsset: String,
        documentKey: String,
        indexToken: String,
        terms: List<String>,
        countOnly: Boolean,
    ): SupportSQLiteQuery {
        val selectClause = if (countOnly) {
            "SELECT COUNT(*)"
        } else {
            """
            SELECT serial, law, info, book, section, chapter, part, subheading, amendment,
                   amendmentHeading, articleNumber, articleLabel, body, levelsJson, modified,
                   amended, hasRedText, isDeletedText, displayLabel, markedModified
            """.trimIndent()
        }
        val args = mutableListOf<Any?>(sourceAsset, documentKey)
        val where = StringBuilder("WHERE sourceAsset = ? AND documentKey = ?")
        if (indexToken.isNotEmpty()) {
            where.append(" AND instr(indexText, ?) > 0")
            args.add(indexToken)
        }
        terms.forEach { term ->
            where.append(" AND instr(searchText, ?) > 0")
            args.add(term)
        }
        val orderClause = if (countOnly) "" else " ORDER BY serialNumber ASC, id ASC"
        val sql = "$selectClause FROM encyclopedia_law_articles $where$orderClause"
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    // علامة بداية تعديل مدمج: سطر يبدأ بـ «تعديل قانون» أو «تعديل القانون».
    private val embeddedAmendmentMarker = Regex("(?m)^تعديل\\s+(?:ال)?قانون[^\\n]*")

    /**
     * يفصل التعديلات المدمجة داخل نص المادة إلى مواد تعديل مستقلة.
     *
     * في القوانين الإدارية/القضائية/الدستورية يأتي التعديل غالبًا ملتصقًا بخاتمة
     * القانون الأصلي داخل نفس المادة، على النحو: «… رئيس الجمهورية.\nتعديل قانون كذا.
     * \nالقانون رقم(..) …». وبقية مواد الوثيقة التالية له تكون كلها نص التعديل لكن
     * دون أي علامة، فتظل مدمجة في القائمة بدل شريط الطيّ.
     *
     * المعالجة لكل وثيقة (documentKey) مرتّبة بالتسلسل:
     * 1) عند أول مادة يظهر فيها ماركر التعديل وسط النص: تُقسَّم إلى مادتين — الأصلية
     *    (النص قبل الماركر) ثم مادة تعديل جديدة (النص من الماركر) بعنوان مستوى-2
     *    «تعديل قانون …».
     * 2) كل المواد التالية في نفس الوثيقة تُوسم بعنوان المستوى-2 نفسه فتُعزل جميعها.
     * المواد المقسومة تحمل نفس serialNumber فيُكسر التعادل في الاستعلام بـ id ASC.
     */
    private fun splitEmbeddedAmendments(parsed: List<LawArticle>): List<LawArticle> {
        // نعالج كل وثيقة على حدة مع الحفاظ على ترتيب ظهور الوثائق الأصلي.
        val byDoc = LinkedHashMap<String, MutableList<LawArticle>>()
        parsed.forEach { byDoc.getOrPut(it.documentKey) { mutableListOf() }.add(it) }

        val result = ArrayList<LawArticle>(parsed.size + 32)
        byDoc.values.forEach { group ->
            val ordered = group.sortedBy { it.serialNumber }
            var amendmentTitle: String? = null
            for (article in ordered) {
                if (amendmentTitle != null) {
                    // ضمن قسم التعديلات: نضمن وجود عنوان مستوى-2 «تعديل …»
                    result.add(article.withAmendmentLevel(amendmentTitle))
                    continue
                }
                val match = embeddedAmendmentMarker.find(article.body)
                if (match != null && article.body.take(match.range.first).isNotBlank()) {
                    val cut = match.range.first
                    val originalPart = article.body.substring(0, cut).trimEnd('\n', ' ', '\t')
                    val amendmentPart = article.body.substring(cut).trim('\n', ' ', '\t')
                    val title = match.value.trim().trimEnd('.', '،', ' ')
                    amendmentTitle = title
                    // المادة الأصلية (النص قبل الماركر)
                    result.add(article.copy(body = originalPart))
                    // مادة التعديل الجديدة (النص من الماركر) بعنوان مستوى-2
                    result.add(
                        article.copy(serial = article.serial + "~A", body = amendmentPart)
                            .withAmendmentLevel(title),
                    )
                } else {
                    result.add(article)
                }
            }
        }
        return result
    }

    private fun prepareEntities(sourceAsset: String, parsed: List<LawArticle>): List<EncyclopediaLawArticleEntity> {
        val displayLabels = mutableMapOf<String, String>()
        val modifiedStates = mutableMapOf<String, Boolean>()
        parsed.groupBy { it.documentKey }.values.forEach { group ->
            val ordered = group.sortedBy { it.serialNumber }
            displayLabels += prepareDisplayLabels(ordered)
            modifiedStates += prepareModifiedStates(ordered)
        }
        return parsed.map { article ->
            article.toEntity(
                sourceAsset = sourceAsset,
                preparedDisplayLabel = displayLabels[article.serial] ?: lawArticleDisplayLabel(article.articleLabel, article.articleNumber),
                preparedModified = modifiedStates[article.serial] ?: false,
                json = json,
            )
        }
    }
}
