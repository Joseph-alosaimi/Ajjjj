package com.josephlawyer.app.library.alraaya.data

import android.content.Context
import com.josephlawyer.app.core.data.AppDatabase
import com.josephlawyer.app.core.data.local.EmbeddedJsonAssets
import com.josephlawyer.app.core.data.local.RemoteAssets
import com.josephlawyer.app.library.encyclopedia.data.normalizedForLawSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

enum class AlraayaCategory(val title: String) {
    CIVIL("شروح القوانين المدنية"),
    CRIMINAL("شروح القوانين الجنائية"),
    JUDICIAL_RULES("القواعد القضائية المصرية"),
}

private fun normalizedAlraayaLawName(rawName: String): String = when {
    rawName == "القانون المدني" || (rawName.contains("المدني") && !rawName.startsWith("شرح") && !rawName.startsWith("شروح") && !rawName.contains("قواعد")) -> "شرح القانون المدني"
    rawName == "قانون العمل" || (rawName.contains("العمل") && !rawName.startsWith("شرح")) -> "شرح قانون العمل"
    rawName.contains("تقنية المعلومات") || rawName.contains("جرائم المعلومات") -> "شرح قانون مكافحة جرائم تقنية المعلومات"
    else -> rawName
}

fun formatAlraayaLawName(rawName: String): String = when (normalizedAlraayaLawName(rawName)) {
    "شرح القانون المدني" -> "شرح القانون المدني"
    "شرح قانون العمل" -> "شرح قانون العمل"
    "شرح قانون مكافحة جرائم تقنية المعلومات" -> "شرح قانون مكافحة جرائم تقنية المعلومات"
    else -> rawName
}

/**
 * مصدر بيانات في موسوعة الراية.
 * @param orderBase إزاحة تُضاف إلى orderIndex لكل مادة في هذا الملف، لضمان تسلسل
 *   ترتيب صحيح عبر عدة ملفات تُدمج في قانون واحد (مثل أجزاء القانون المدني الأربعة).
 */
private data class AlraayaDataSource(
    val file: String,
    val category: AlraayaCategory,
    val orderBase: Int = 0,
)

class AlraayaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.get(appContext)
    private val dao = database.alraayaArticleDao()
    private val savedDao = database.savedAlraayaArticleDao()
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        // الإصدار الأساسي لبقية مصادر موسوعة الراية.
        const val SCHEMA_VERSION = 5

        // إصدار موجّه فقط للمصادر التي أزيلت منها الأسطر الفارغة. إبقاء إصدار
        // بقية المصادر كما هو يمنع إعادة استيراد عشرات الميغابايتات بلا داعٍ.
        private const val COMPACT_PARAGRAPH_SCHEMA_VERSION = 6
        // الإصدار 7 يعيد استيراد قانون العمل بعد فصل المواد 13 و139 و228 التي
        // كانت عناوينها في Word بلا رمز § فالتصقت خطأً بالمادة السابقة.
        private const val LABOR_LAW_SCHEMA_VERSION = 7
        private val COMPACT_PARAGRAPH_SOURCES = setOf(
            "alrayh/labor_law_data.json",
            "alrayh/judicial_rules_data.json",
            "alrayh/penal_judicial_rules_data.json",
        )
        private val COMPACT_PARAGRAPH_LAWS = setOf(
            "قانون العمل",
            "قواعد قانون المرافعات",
            "قواعد قانون الإثبات",
            "قواعد قانون التحكيم",
            "قواعد القانون المدني",
            "القواعد الشخصية",
            "القواعد التجارية",
            "القواعد العمالية",
            "قواعد الضرائب والجمارك",
            "القواعد الإدارية",
            "القواعد الجزائية",
        )

        private fun schemaVersionFor(sourceFile: String): Int = when {
            sourceFile == "alrayh/labor_law_data.json" -> LABOR_LAW_SCHEMA_VERSION
            sourceFile in COMPACT_PARAGRAPH_SOURCES -> COMPACT_PARAGRAPH_SCHEMA_VERSION
            else -> SCHEMA_VERSION
        }

        /** يحذف كل سطر فارغ مع إبقاء فاصل سطر واحد فقط بين الفقرات المتتالية. */
        private fun compactParagraphs(text: String): String = text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lineSequence()
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()

        /**
         * يزيل سطر التسمية «المادة رقم : N» من بداية نص المادة.
         * رقم المادة يظهر أصلًا أسفل بطاقة كل مادة وفي رأس النافذة المنبثقة،
         * فلا داعٍ لتكراره داخل النص. يُطابَق مع أو بدون مسافات حول النقطتين،
         * ومع صيغتَي «المادة رقم» و«المادة» فقط، ثم تُحذف الأسطر الفارغة المتبقية.
         */
        private val ARTICLE_NUMBER_PREFIX = Regex(
            "^\\s*الماد[ةه]\\s*(?:رقم)?\\s*[:：]?\\s*[0-9٠-٩]+\\s*(?:مكرر[اً]?)?\\s*(?:\\r?\\n)+",
        )

        fun stripArticleNumberPrefix(text: String): String =
            ARTICLE_NUMBER_PREFIX.replaceFirst(text, "").trimStart('\n', '\r', ' ')
    }

    private val dataSources = listOf(
        AlraayaDataSource("alrayh/morafaat_data.json", AlraayaCategory.CIVIL),
        AlraayaDataSource("alrayh/tanfeez_data.json", AlraayaCategory.CIVIL),
        AlraayaDataSource("alrayh/ethbat_data.json", AlraayaCategory.CIVIL),
        // أجزاء القانون المدني الأربعة تُدمج في قانون واحد باسم «القانون المدني».
        // orderBase متصاعد ليأتي ترتيب المواد عبر الأجزاء بشكل متسلسل صحيح.
        AlraayaDataSource("alrayh/madani_data.json", AlraayaCategory.CIVIL, orderBase = 0),
        AlraayaDataSource("alrayh/madani_data_part2.json", AlraayaCategory.CIVIL, orderBase = 100_000),
        AlraayaDataSource("alrayh/madani_data_part3.json", AlraayaCategory.CIVIL, orderBase = 200_000),
        AlraayaDataSource("alrayh/madani_data_part4.json", AlraayaCategory.CIVIL, orderBase = 300_000),
        // قانون العمل مدمج من جزأين في مصدر واحد؛ يبدأ كل سجل بالرمز §، وتُفصل
        // المذكرة والأحكام والشرح والفقه بالرمز ⁴ ثم تُعرض بأشرطة الأقسام المعتادة.
        AlraayaDataSource("alrayh/labor_law_data.json", AlraayaCategory.CIVIL),
        // ترتيب القوانين الجنائية: الإجراءات الجزائية ثم العقوبات ثم المخدرات ثم جرائم المعلومات
        AlraayaDataSource("alrayh/jaza_data.json", AlraayaCategory.CRIMINAL),
        AlraayaDataSource("alrayh/oqubat_data.json", AlraayaCategory.CRIMINAL),
        AlraayaDataSource("alrayh/mokhadarat_data.json", AlraayaCategory.CRIMINAL),
        AlraayaDataSource("alrayh/alrayh_data.json", AlraayaCategory.CRIMINAL),
        // تسعة أقسام مستقلة مستخرجة من ملف القواعد القضائية؛ تبدأ حدود كل قسم
        // في المستند الأصلي بالرمز §، وتبدأ كل بطاقة بنمط الفقرة «13عنوان4».
        AlraayaDataSource("alrayh/judicial_rules_data.json", AlraayaCategory.JUDICIAL_RULES),
        // قسم جزائي مستقل من موسوعة النقض الجنائي. كل بطاقة تبدأ حصراً من
        // فقرة Word ذات النمط «13عنوان4»، ويُعرض نصها نفسه عنواناً أعلى وأسفل البطاقة.
        AlraayaDataSource("alrayh/penal_judicial_rules_data.json", AlraayaCategory.JUDICIAL_RULES),
    )

    @OptIn(ExperimentalSerializationApi::class)
    private suspend fun ensureImported(source: AlraayaDataSource) = withContext(Dispatchers.IO) {
        val expectedSchemaVersion = schemaVersionFor(source.file)
        val state = dao.importState(source.file)
        val currentCount = dao.countBySource(source.file)
        if (state?.schemaVersion == expectedSchemaVersion && state.articleCount > 0 && state.articleCount == currentCount) return@withContext

        val parsed = EmbeddedJsonAssets.openDecoded(appContext, source.file).use { stream ->
            json.decodeFromStream<List<AlraayaLaw>>(stream)
        }
        val entities = parsed.flatMap { law ->
            // orderIndex يُحفظ ترتيب المستند الأصلي (ترتيب القراءة القانوني) لكل مادة
            // ضمن قانونها، فتظهر المواد المكررة («18 مكرر» ...) مباشرةً بعد أصلها بدل
            // تجمّعها المبعثر في نهاية القائمة.
            law.articles.mapIndexed { index, article ->
                val compactSource = source.file in COMPACT_PARAGRAPH_SOURCES
                val articleText = if (compactSource) compactParagraphs(article.articleText) else article.articleText
                val articleSections = if (compactSource) article.sections.mapValues { compactParagraphs(it.value) } else article.sections
                AlraayaArticleEntity(
                    sourceFile = source.file,
                    category = source.category.name,
                    lawName = law.lawName,
                    articleNumber = article.articleNumber,
                    articleNumberInt = article.articleNumber.toIntOrNull() ?: Int.MAX_VALUE,
                    orderIndex = source.orderBase + index,
                    articleText = articleText,
                    sectionsJson = json.encodeToString(kotlinx.serialization.serializer(), articleSections),
                    // أسماء الأقسام فقط (خفيفة) لعرضها في بطاقة القائمة
                    sectionNames = articleSections.keys.joinToString("|"),
                    searchText = buildString {
                        append(article.articleNumber); append(' '); append(articleText)
                    }.normalizedForLawSearch(),
                )
            }
        }
        dao.replaceSource(source.file, entities, expectedSchemaVersion)
    }

    /**
     * استيراد كل ملفات قسم معين، مع استدعاء [onFileImported] بعد كل ملف حتى يتمكن
     * ViewModel من عرض القوانين تدريجيًا (بدل انتظار اكتمال كل الملفات). يُمرَّر
     * لكل نداء عددُ الملفات المُنجزة وإجماليها لعرض تقدّم اختياري.
     */
    suspend fun ensureCategoryImported(
        category: AlraayaCategory,
        onFileImported: suspend (done: Int, total: Int) -> Unit = { _, _ -> },
    ) {
        val sources = dataSources.filter { it.category == category }
        prefetchSources(sources)
        sources.forEachIndexed { index, source ->
            ensureImported(source)
            onFileImported(index + 1, sources.size)
        }
    }

    /** تنزيل كل ملفات القسم دفعة واحدة قبل الاستيراد، بمؤشر حجم موحّد. */
    private suspend fun prefetchSources(sources: List<AlraayaDataSource>) = withContext(Dispatchers.IO) {
        val physicals = sources.map { source ->
            if (source.file.endsWith("gzip")) source.file else "${source.file}gzip"
        }.filter { RemoteAssets.isKnown(it) && !RemoteAssets.isCached(appContext, it) }
        if (physicals.isEmpty()) return@withContext
        RemoteAssets.beginTransfer(physicals.size)
        try {
            physicals.forEachIndexed { index, name ->
                RemoteAssets.setCurrentFile(index + 1, physicals.size)
                RemoteAssets.fetch(appContext, name)
            }
        } finally {
            RemoteAssets.endTransfer()
        }
    }

    /**
     * هل يحتاج القسم إلى استيراد فعلي الآن؟ (أي أنه لم يُستورد سابقًا بنفس نسخة
     * المخطط) — يُستخدم لعرض تلميح «يتم التجهيز مرة واحدة» عند أول فتح فقط.
     */
    suspend fun categoryNeedsImport(category: AlraayaCategory): Boolean = withContext(Dispatchers.IO) {
        dataSources.filter { it.category == category }.any { source ->
            val state = dao.importState(source.file)
            val currentCount = dao.countBySource(source.file)
            val expectedSchemaVersion = schemaVersionFor(source.file)
            !(state?.schemaVersion == expectedSchemaVersion && state.articleCount > 0 && state.articleCount == currentCount)
        }
    }

    private fun resolveLookupName(name: String): List<String> {
        val list = mutableListOf(name)
        when (name) {
            "شرح القانون المدني" -> list.add("القانون المدني")
            "القانون المدني" -> list.add("شرح القانون المدني")
            "شرح قانون العمل" -> list.add("قانون العمل")
            "قانون العمل" -> list.add("شرح قانون العمل")
            "شرح قانون مكافحة جرائم تقنية المعلومات" -> {
                list.add("قانون مكافحة جرائم تقنية المعلومات")
                list.add("جرائم تقنية المعلومات")
                list.add("تقنية المعلومات")
            }
        }
        return list.distinct()
    }

    /** استيراد كل الملفات */
    suspend fun ensureAllImported() {
        dataSources.forEach { ensureImported(it) }
    }

    /** قائمة القوانين في قسم */
    suspend fun lawsByCategory(category: AlraayaCategory): List<AlraayaLawSummary> = withContext(Dispatchers.IO) {
        dao.lawsByCategory(category.name).map {
            it.copy(lawName = normalizedAlraayaLawName(it.lawName))
        }
    }

    /** كل القوانين */
    suspend fun allLaws(): List<AlraayaLawSummary> = withContext(Dispatchers.IO) {
        dao.allLaws().map {
            it.copy(lawName = normalizedAlraayaLawName(it.lawName))
        }
    }

    /** مواد قانون مع بحث مطبّع */
    suspend fun articles(lawName: String, query: String): List<AlraayaArticleEntity> = withContext(Dispatchers.IO) {
        val names = resolveLookupName(lawName)
        var base: List<AlraayaArticleEntity> = emptyList()
        for (n in names) {
            val res = dao.articlesByLaw(n)
            if (res.isNotEmpty()) {
                base = res
                break
            }
        }
        if (query.isBlank()) {
            base
        } else {
            val terms = query.normalizedForLawSearch().split(' ').filter { it.isNotBlank() }
            // جلب كل المواد ثم تصفية بالمصطلحات (لدعم البحث في وسط الكلمة)
            base.filter { entity ->
                terms.all(entity.searchText::contains)
            }
        }
    }

    /** عدد مواد قانون */
    suspend fun articleCount(lawName: String): Int = withContext(Dispatchers.IO) {
        for (n in resolveLookupName(lawName)) {
            val c = dao.articleCount(n)
            if (c > 0) return@withContext c
        }
        0
    }

    /**
     * قائمة خفيفة بمواد قانون (بدون تحميل الأقسام الضخمة) لعرض القائمة بسرعة.
     * البحث يُطبَّق على نص المادة المطبّع (يدعم المطابقة في وسط الكلمة).
     */
    suspend fun articlesLite(lawName: String, query: String): List<AlraayaArticleLite> = withContext(Dispatchers.IO) {
        var all: List<AlraayaArticleLite> = emptyList()
        for (n in resolveLookupName(lawName)) {
            val res = dao.articlesLiteByLaw(n)
            if (res.isNotEmpty()) {
                all = res
                break
            }
        }
        if (query.isBlank()) {
            all
        } else {
            val terms = query.normalizedForLawSearch().split(' ').filter { it.isNotBlank() }
            all.filter { lite ->
                // القواعد القضائية تستخدم عنوان Word «13عنوان4» كاسم للبطاقة؛
                // لذلك يشمل البحث عنوان البطاقة ونصها معًا، دون تغيير سلوك القوانين.
                val hay = "${lite.articleNumber} ${lite.articleText}".normalizedForLawSearch()
                terms.all(hay::contains)
            }
        }
    }

    /** جلب مادة واحدة كاملة (مع أقسامها) عند فتح تفاصيلها فقط. */
    suspend fun articleFull(id: Long): AlraayaArticle? = withContext(Dispatchers.IO) {
        dao.articleById(id)?.let { entityToArticle(it) }
    }

    /** محفوظات الراية دائمة ومشتركة بين جميع شاشات/نماذج العرض. */
    val savedArticles: Flow<List<SavedAlraayaArticle>> = savedDao.all().map { rows ->
        rows.map(::savedEntityToModel)
    }

    suspend fun savedByKey(key: String): SavedAlraayaArticle? = withContext(Dispatchers.IO) {
        savedDao.byKey(key)?.let(::savedEntityToModel)
    }

    suspend fun saveArticle(saved: SavedAlraayaArticle) = withContext(Dispatchers.IO) {
        savedDao.upsert(
            SavedAlraayaArticleEntity(
                key = saved.key,
                lawName = saved.lawName,
                articleNumber = saved.article.articleNumber,
                articleText = saved.article.articleText,
                sectionsJson = json.encodeToString(
                    kotlinx.serialization.serializer<Map<String, String>>(),
                    saved.article.sections,
                ),
                note = saved.note,
                savedAt = saved.savedAt,
            ),
        )
    }

    suspend fun deleteSaved(key: String) = withContext(Dispatchers.IO) {
        savedDao.deleteByKey(key)
    }

    suspend fun updateSavedNote(key: String, note: String) = withContext(Dispatchers.IO) {
        savedDao.updateNote(key, note)
    }

    private fun savedEntityToModel(entity: SavedAlraayaArticleEntity): SavedAlraayaArticle {
        val sections = runCatching {
            json.decodeFromString<Map<String, String>>(entity.sectionsJson)
        }.getOrDefault(emptyMap())
        val compact = entity.lawName in COMPACT_PARAGRAPH_LAWS
        val displaySections = if (compact) sections.mapValues { compactParagraphs(it.value) } else sections
        val displayText = if (compact) compactParagraphs(entity.articleText) else entity.articleText
        return SavedAlraayaArticle(
            key = entity.key,
            lawName = entity.lawName,
            article = AlraayaArticle(
                articleNumber = entity.articleNumber,
                articleText = displayText,
                sections = displaySections,
            ),
            note = entity.note,
            savedAt = entity.savedAt,
        )
    }

    /** تحويل كيان Room إلى نموذج العرض */
    fun entityToArticle(entity: AlraayaArticleEntity): AlraayaArticle {
        val sections: Map<String, String> = try {
            json.decodeFromString(entity.sectionsJson)
        } catch (_: Exception) { emptyMap() }
        val compact = entity.sourceFile in COMPACT_PARAGRAPH_SOURCES
        val displaySections = if (compact) sections.mapValues { compactParagraphs(it.value) } else sections
        val strippedText = stripArticleNumberPrefix(entity.articleText)
        return AlraayaArticle(
            articleNumber = entity.articleNumber,
            articleText = if (compact) compactParagraphs(strippedText) else strippedText,
            sections = displaySections,
        )
    }
}
