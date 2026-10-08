package com.josephlawyer.app.library.encyclopedia.data

import com.josephlawyer.app.online.data.SavedLawArticle
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.Normalizer
import java.util.Locale

const val LAW_INDEX_SEPARATOR: Char = '\u001F'

@Serializable
data class LawParagraph(
    val order: Int = 0,
    val level: Int = 0,
    val text: String = "",
    val styleId: String = "",
    val styleName: String = "",
    val isRed: Boolean = false,
    val isDeleted: Boolean = false,
)

@Serializable
data class LawLevel(
    val level: Int = 0,
    val title: String = "",
    val styleId: String = "",
    val styleName: String = "",
)

@Serializable
data class LawArticle(
    val serial: String = "",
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
    val articleLabel: String = "",
    val articleStyleName: String = "",
    val body: String = "",
    val paragraphs: List<LawParagraph> = emptyList(),
    val levels: List<LawLevel> = emptyList(),
    val modified: Boolean = false,
    val amended: Boolean = false,
    val hasRedText: Boolean = false,
    val isDeletedText: Boolean = false,
    // حقول مجهزة في Room؛ لا توجد في JSON ولذلك لها قيم افتراضية.
    val displayLabel: String = "",
    val markedModified: Boolean = false,
) {
    val serialNumber: Int get() = serial.extractFirstNumber()
    val articleNumberInt: Int get() = articleNumber.extractFirstNumber()
    val isModified: Boolean
        get() = markedModified || modified || amended || hasRedText || isDeletedText ||
            amendment.isNotBlank() || amendmentHeading.isNotBlank()
    val pathLabel: String
        get() = listOf(book, section, chapter, part, subheading.ifBlank { amendment.ifBlank { amendmentHeading } })
            .map { it.withoutLawSymbols() }
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    val hierarchyLabel: String
        get() = levels.filter { it.title.isNotBlank() }.joinToString(" • ") { it.title.withoutLawSymbols() }
    private val level1Title: String
        get() = levels.firstOrNull { it.level == 1 }?.title.orEmpty()
    private val level2Title: String
        get() = levels.firstOrNull { it.level == 2 }?.title.orEmpty()
    val documentTitle: String
        get() = level1Title.ifBlank { law }.ifBlank { "قانون غير محدد" }.withoutLawSymbols()
    val documentKey: String
        get() = "${lawCollectionKey(serial)}|$documentTitle"
    val documentInfo: String
        get() = listOf(info, level2Title)
            .map { it.trim().withoutLawSymbols() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" | ")

    fun copyText(): String = "${resolvedDisplayLabel()}\n\n${body.ifBlank { "—" }}"
}

/**
 * هل تحمل هذه المادة علامة «تعديل» في أحد عناوين مستوياتها؟
 *
 * علامة التعديل عنوان مستوى يبدأ بكلمة «تعديل» (مثل «تعديل القانون التجاري»).
 * توضَع في المستوى 2 في القوانين المدنية والتجارية والجنائية، وفي المستوى 1 في
 * بعض القوانين الإدارية. نفحص أي مستوى لتوحيد الكشف؛ ويتولّى ViewModel قرار عزلها
 * في شريط طيّ مستقل فقط عندما تشترك مع مواد أصلية في نفس الوثيقة.
 */
fun LawArticle.isLaterAmendmentText(): Boolean = levels
    .any { it.title.trim().startsWith("تعديل") }

/**
 * يعيد نسخة من المادة موسومةً بأنها ضمن «تعديلات لاحقة»، بحقن عنوان مستوى-2 يبدأ
 * بـ «تعديل» إن لم يكن موجودًا. يُستخدم لعزل التعديلات المدمجة في القوانين الإدارية
 * والقضائية والدستورية ضمن شريط الطيّ الموحّد، دون تغيير المستوى-1 (فتبقى في نفس
 * الوثيقة/القانون). يُحدَّث كذلك الحقلان amendment/amendmentHeading للاتساق.
 */
fun LawArticle.withAmendmentLevel(title: String): LawArticle {
    if (levels.any { it.title.trim().startsWith("تعديل") }) return this
    val level1 = levels.firstOrNull { it.level == 1 }
    val newLevels = buildList {
        if (level1 != null) add(level1)
        add(LawLevel(level = 2, title = title))
        addAll(levels.filter { it.level != 1 })
    }
    return copy(
        levels = newLevels,
        amendment = amendment.ifBlank { title },
        amendmentHeading = amendmentHeading.ifBlank { title },
    )
}

private fun LawArticle.hasDeletionStyleName(): Boolean =
    articleStyleName.contains("حذف") ||
        paragraphs.any { it.styleName.contains("حذف") } ||
        levels.any { it.styleName.contains("حذف") }

data class LawDocumentSummary(
    val documentKey: String,
    val name: String,
    val info: String,
    val openingText: String,
    val count: Int,
    val firstSerial: Int,
)

data class LawDocumentInfo(
    val name: String,
    val number: String,
    val year: String,
    val hijriIssueDate: String,
    val gregorianIssueDate: String,
    val gazetteIssueNumber: String,
    val gazetteIssueYear: String,
)

fun buildLawDocumentInfo(document: LawDocumentSummary, articles: List<LawArticle>): LawDocumentInfo {
    // قد ترد بيانات الإصدار في info أو في عنوان المستوى الثاني أو في تمهيد الوثيقة؛
    // document.info يجمع أول مصدرين عند الاستيراد، وهنا نضم التمهيد أيضًا دون إسقاط أي مصدر.
    val primaryText = listOf(document.info, document.openingText, document.name)
        .filter { it.isNotBlank() }
        .joinToString("\n")
    val allBodies = articles.joinToString("\n") { it.body }
    val digits = "0-9٠-٩۰-۹"
    val number = Regex("(?:رقم|برقم)\\s*[\\(（]?\\s*([$digits]+(?:\\s*[/\\-]\\s*[$digits]+)?(?:\\s*مكرر)?)")
        .find(primaryText)?.groupValues?.getOrNull(1)?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
    val yearMatch = Regex("(?:لسنة|لعام|سنة)\\s*([$digits]{3,4})\\s*([مههـﻫ]?)")
        .find(primaryText)
    val year = yearMatch?.let { match ->
        val suffix = match.groupValues.getOrNull(2).orEmpty()
        match.groupValues[1] + when (suffix) {
            "ه", "هـ", "ﻫ" -> "هـ"
            "م" -> "م"
            else -> ""
        }
    }.orEmpty()

    fun firstDate(pattern: Regex): String = pattern.find(allBodies)
        ?.groupValues?.getOrNull(1)
        ?.replace("\u200D", "")
        ?.trim()
        ?.trimEnd('.', '،', ' ')
        .orEmpty()

    val hijriDate = firstDate(
        Regex("(?m)^\\s*بتاريخ\\s*:?\\s*([^\\n|]{1,70}?[$digits]{3,4}\\s*(?:هـ|ه|ﻫ))"),
    )
    val gregorianDate = firstDate(
        Regex("(?m)^\\s*الموافق\\s*:?\\s*([^\\n|]{1,70}?[$digits]{4}\\s*م?)"),
    )
    val gazetteMatch = Regex(
        "(?:الجريدة\\s+(?:الرسمية\\s*)?)?العدد\\s*(?:رقم\\s*)?[\\(（]?\\s*([^\\)）|،.]{1,32}?)\\s*[\\)）]?\\s*(?:لسنة|لعام)\\s*([$digits]{3,4})",
    ).find(document.info)
    val gazetteIssueNumber = gazetteMatch?.groupValues?.getOrNull(1)
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        .orEmpty()
    val gazetteIssueYear = gazetteMatch?.groupValues?.getOrNull(2)?.trim().orEmpty()
    return LawDocumentInfo(
        name = document.name,
        number = number,
        year = year,
        hijriIssueDate = hijriDate,
        gregorianIssueDate = gregorianDate,
        gazetteIssueNumber = gazetteIssueNumber,
        gazetteIssueYear = gazetteIssueYear,
    )
}

fun LawDocumentSummary.issueReferenceLabel(): String {
    val details = buildLawDocumentInfo(this, emptyList())
    if (details.number.isBlank() && details.year.isBlank()) return "بيانات رقم وسنة الإصدار غير متاحة"
    val instrument = when {
        name.contains("لائحة") -> "اللائحة"
        name.contains("قرار") -> "القرار"
        name.contains("تعميم") -> "التعميم"
        name.contains("حكم") -> "الحكم"
        name.contains("إعلان") -> "الإعلان"
        name.contains("دستور") || name.contains("مسودة") -> "الدستور"
        else -> "القانون"
    }
    return buildString {
        append(instrument)
        if (details.number.isNotBlank()) append(" رقم (${details.number})")
        if (details.year.isNotBlank()) append(" لسنة ${details.year}")
    }
}

data class LawIndexEntry(
    val levelsJson: String,
    val book: String,
    val section: String,
    val chapter: String,
    val part: String,
    val subheading: String,
    val amendment: String,
    val amendmentHeading: String,
)

data class LawIndexOption(
    /** المسار الكامل الداخلي الذي يزيل التباس العناوين المتكررة. */
    val key: String,
    /** العنوان الحالي فقط كما يظهر للمستخدم. */
    val title: String,
    val depth: Int,
)

fun LawIndexEntry.pathTitles(json: Json): List<String> {
    val levelTitles = runCatching { json.decodeFromString<List<LawLevel>>(levelsJson) }
        .getOrDefault(emptyList())
        .filter { it.level >= 3 && it.title.isNotBlank() }
        .map { it.title.trim().withoutLawSymbols() }
    return levelTitles.ifEmpty {
        listOf(book, section, chapter, part, subheading.ifBlank { amendment.ifBlank { amendmentHeading } })
            .map { it.trim().withoutLawSymbols() }
            .filter { it.isNotBlank() }
    }.distinct()
}

fun List<String>.cumulativeIndexPaths(): List<String> = indices.map { index ->
    take(index + 1).joinToString(" / ")
}

fun indexToken(indexKey: String): String = if (indexKey == "الكل" || indexKey.isBlank()) {
    ""
} else {
    "$LAW_INDEX_SEPARATOR$indexKey$LAW_INDEX_SEPARATOR"
}

fun LawArticle.indexPaths(): List<String> {
    val titles = levels
        .filter { it.level >= 3 && it.title.isNotBlank() }
        .map { it.title.trim().withoutLawSymbols() }
        .ifEmpty {
            listOf(book, section, chapter, part, subheading.ifBlank { amendment.ifBlank { amendmentHeading } })
                .map { it.trim().withoutLawSymbols() }
                .filter { it.isNotBlank() }
        }
        .distinct()
    return titles.cumulativeIndexPaths()
}

fun LawArticle.buildSearchText(): String = buildString {
    append(law).append(' ')
    append(documentTitle).append(' ')
    append(documentInfo).append(' ')
    append(info).append(' ')
    append(book).append(' ')
    append(section).append(' ')
    append(chapter).append(' ')
    append(part).append(' ')
    append(subheading).append(' ')
    append(amendment).append(' ')
    append(amendmentHeading).append(' ')
    append(hierarchyLabel).append(' ')
    append(articleLabel).append(' ')
    append(articleNumber).append(' ')
    append(body)
}.normalizedForLawSearch()

fun LawArticle.toEntity(
    sourceAsset: String,
    preparedDisplayLabel: String,
    preparedModified: Boolean,
    json: Json,
): EncyclopediaLawArticleEntity {
    val paths = indexPaths()
    val indexedPaths = buildString {
        append(LAW_INDEX_SEPARATOR)
        paths.forEach { append(it).append(LAW_INDEX_SEPARATOR) }
    }
    return EncyclopediaLawArticleEntity(
        sourceAsset = sourceAsset,
        serial = serial,
        serialNumber = serialNumber,
        law = law,
        info = info,
        book = book,
        section = section,
        chapter = chapter,
        part = part,
        subheading = subheading,
        amendment = amendment,
        amendmentHeading = amendmentHeading,
        articleNumber = articleNumber,
        articleNumberInt = articleNumberInt,
        articleLabel = articleLabel,
        displayLabel = preparedDisplayLabel,
        body = body,
        paragraphsJson = json.encodeToString(paragraphs),
        levelsJson = json.encodeToString(levels),
        modified = modified,
        amended = amended,
        hasRedText = hasRedText,
        isDeletedText = isDeletedText,
        markedModified = preparedModified,
        documentKey = documentKey,
        documentTitle = documentTitle,
        documentInfo = documentInfo,
        hierarchyLabel = hierarchyLabel,
        pathLabel = pathLabel,
        indexText = indexedPaths,
        searchText = buildSearchText(),
    )
}

fun EncyclopediaLawArticleEntity.toLawArticle(json: Json): LawArticle = LawArticle(
    serial = serial,
    law = law,
    info = info,
    book = book,
    section = section,
    chapter = chapter,
    part = part,
    subheading = subheading,
    amendment = amendment,
    amendmentHeading = amendmentHeading,
    articleNumber = articleNumber,
    articleLabel = articleLabel,
    body = body,
    // الفقرات غير مطلوبة في البطاقات أو التفاصيل؛ عدم تحليلها يخفض كلفة فتح الوثيقة.
    levels = runCatching { json.decodeFromString<List<LawLevel>>(levelsJson) }.getOrDefault(emptyList()),
    modified = modified,
    amended = amended,
    hasRedText = hasRedText,
    isDeletedText = isDeletedText,
    displayLabel = displayLabel,
    markedModified = markedModified,
)

/**
 * تحويل الإسقاط الخفيف [EncyclopediaLawArticleLite] إلى نموذج العرض — نفس مخرجات
 * [EncyclopediaLawArticleEntity.toLawArticle] تمامًا، لأن الأعمدة المُستبعدة
 * (paragraphsJson/indexText/searchText) لم تكن تُستخدم أصلًا في بناء [LawArticle].
 */
fun EncyclopediaLawArticleLite.toLawArticle(json: Json): LawArticle = LawArticle(
    serial = serial,
    law = law,
    info = info,
    book = book,
    section = section,
    chapter = chapter,
    part = part,
    subheading = subheading,
    amendment = amendment,
    amendmentHeading = amendmentHeading,
    articleNumber = articleNumber,
    articleLabel = articleLabel,
    body = body,
    levels = runCatching { json.decodeFromString<List<LawLevel>>(levelsJson) }.getOrDefault(emptyList()),
    modified = modified,
    amended = amended,
    hasRedText = hasRedText,
    isDeletedText = isDeletedText,
    displayLabel = displayLabel,
    markedModified = markedModified,
)

fun LawArticle.toSavedLawArticle(): SavedLawArticle = SavedLawArticle(
    serial = serial,
    law = documentTitle,
    info = info,
    book = book,
    section = section,
    chapter = chapter,
    part = part,
    subheading = subheading,
    amendment = amendment,
    articleNumber = articleNumber,
    articleLabel = resolvedDisplayLabel(),
    body = body,
)

fun SavedLawArticle.toLawArticle(): LawArticle = LawArticle(
    serial = serial,
    law = law,
    info = info,
    book = book,
    section = section,
    chapter = chapter,
    part = part,
    subheading = subheading,
    amendment = amendment,
    articleNumber = articleNumber,
    articleLabel = articleLabel,
    body = body,
    displayLabel = articleLabel,
)

fun SavedLawArticle.documentKey(): String = "${lawCollectionKey(serial)}|$law"

fun LawArticle.resolvedDisplayLabel(): String = displayLabel.ifBlank {
    lawArticleDisplayLabel(articleLabel, articleNumber)
}

fun lawArticleDisplayLabel(articleLabel: String, articleNumber: String): String {
    val label = articleLabel.trim()
    val number = articleNumber.trim()
    if (number.isBlank()) {
        return when {
            label.contains("خاتمة") -> "خاتمة"
            label.contains("تمهيد") -> "تمهيد"
            label.isNotBlank() && label != "المادة" -> label
            else -> "نص غير مرقم"
        }
    }
    return if (label.contains("مادة") || label.contains("الماده")) label else "المادة($number)"
}

fun prepareDisplayLabels(articles: List<LawArticle>): Map<String, String> {
    if (articles.isEmpty()) return emptyMap()
    val firstNumbered = articles.indexOfFirst { it.articleNumber.isNotBlank() }
    val lastNumbered = articles.indexOfLast { it.articleNumber.isNotBlank() }
    // وثائق بلا مواد مرقّمة (مثل صيغ العقود): اعتمد اسم الصيغة كما هو دون وسم تمهيد/خاتمة.
    val unnumberedDocument = firstNumbered < 0
    return articles.mapIndexed { index, article ->
        val rawLabel = article.articleLabel.trim()
        val hasNamedTitle = rawLabel.isNotBlank() &&
            rawLabel != "المادة" &&
            rawLabel != "تمهيد" &&
            rawLabel != "خاتمة" &&
            !rawLabel.equals("ملحق", ignoreCase = true)

        val label = if (article.articleNumber.isNotBlank()) {
            lawArticleDisplayLabel(article.articleLabel, article.articleNumber)
        } else if (unnumberedDocument && hasNamedTitle) {
            // عقود/نماذج: articleLabel هو اسم العقد ويجب أن يظهر على البطاقة كما هو.
            rawLabel
        } else {
            val body = article.body.trim()
            val conclusion = (lastNumbered >= 0 && index > lastNumbered) || body.startsWith("صدر ") || body.contains("بتاريخ:")
            val intro = (!unnumberedDocument && index < firstNumbered) ||
                body.startsWith("باسم الشعب") ||
                body.startsWith("رئيس الجمهورية") ||
                body.startsWith("رئيس مجلس") ||
                body.startsWith("رئيس المجلس") ||
                body.startsWith("النائب العام")
            when {
                hasNamedTitle -> rawLabel
                conclusion -> "خاتمة"
                intro -> "تمهيد"
                else -> "ملحق"
            }
        }
        article.serial to label
    }.toMap()
}

private val LAW_AMENDMENT_MARKERS = charArrayOf('←', '⦃', '⦄', '→')

private fun LawArticle.isRepeatedArticleVariant(): Boolean {
    val numberLabel = "$articleNumber $articleLabel".normalizedForLawSearch()
    val bodyStart = body.take(40).normalizedForLawSearch()
    return "مكرر" in numberLabel || bodyStart.startsWith("مكرر")
}

/**
 * يمسح أي حالات تمييز قديمة، ثم يوسم حصراً النصوص السابقة المتجاورة التي تحمل
 * الرقم نفسه عندما يأتي بعدها نص بالرقم نفسه، غير مكرر، ويحمل رمز تعديل.
 * النص البديل الأخير الحامل للرموز لا يوسم بوصفه معدلاً.
 */
fun prepareModifiedStates(articles: List<LawArticle>): Map<String, Boolean> {
    val states = articles.associate { it.serial to it.hasDeletionStyleName() }.toMutableMap()
    var runStart = 0
    while (runStart < articles.size) {
        val number = articles[runStart].articleNumber.trim()
        if (number.isBlank()) {
            runStart++
            continue
        }

        var runEnd = runStart + 1
        while (runEnd < articles.size && articles[runEnd].articleNumber.trim() == number) {
            runEnd++
        }

        for (currentIndex in (runStart + 1) until runEnd) {
            val current = articles[currentIndex]
            val carriesAmendmentSymbols = LAW_AMENDMENT_MARKERS.any { marker -> marker in current.body }
            if (carriesAmendmentSymbols && !current.isRepeatedArticleVariant()) {
                for (previousIndex in runStart until currentIndex) {
                    states[articles[previousIndex].serial] = true
                }
            }
        }
        runStart = runEnd
    }
    return states
}

fun String.toFtsQuery(): String = normalizedForLawSearch()
    .split(' ')
    .filter { it.isNotBlank() }
    .joinToString(" AND ") { "\"${it.replace("\"", "\"\"")}\"*" }

/**
 * تطبيع موحّد للبحث العربي قبل التخزين والمقارنة.
 * يزيل التشكيل والتطويل، ويوحّد صور الهمزات والألف المقصورة والتاء المربوطة
 * والواو/الياء المهموزتين، ويحوّل الأرقام العربية والفارسية إلى أرقام لاتينية.
 */
fun String.normalizedForLawSearch(): String {
    val normalized = Normalizer.normalize(this, Normalizer.Form.NFKD)
        .lowercase(Locale.ROOT)
    return buildString(normalized.length) {
        normalized.forEach { character ->
            when {
                character == '\u0640' || // التطويل
                    character in '\u064B'..'\u065F' ||
                    character == '\u0670' ||
                    character in '\u06D6'..'\u06ED' -> Unit
                character == 'أ' || character == 'إ' || character == 'آ' || character == 'ٱ' -> append('ا')
                character == 'ى' || character == 'ئ' -> append('ي')
                character == 'ة' || character == 'ۀ' -> append('ه')
                character == 'ؤ' -> append('و')
                character in '\u0660'..'\u0669' -> append('0' + (character - '\u0660'))
                character in '\u06F0'..'\u06F9' -> append('0' + (character - '\u06F0'))
                character.isLetterOrDigit() -> append(character)
                else -> append(' ')
            }
        }
    }.replace(Regex("\\s+"), " ").trim()
}

/** مطابقة احتوائية: كل جزء كتبه المستخدم يجب أن يوجد داخل النص، ولو كان وسط كلمة. */
fun String.containsNormalizedLawQuery(query: String): Boolean {
    val terms = query.normalizedForLawSearch().split(' ').filter { it.isNotBlank() }
    if (terms.isEmpty()) return true
    val searchable = normalizedForLawSearch()
    return terms.all(searchable::contains)
}

fun String.extractFirstNumber(): Int = Regex("\\d+").find(this)?.value?.toIntOrNull() ?: Int.MAX_VALUE

fun String.previewForCard(maxChars: Int = 360): String {
    val value = trim()
    return if (value.length <= maxChars) value else value.take(maxChars).trimEnd() + "…"
}

fun String.withoutLawSymbols(): String = replace("📜", "")
    .replace("📘", "")
    .replace("🏛️", "")
    .replace("🏛", "")
    .replace(Regex("\\s+"), " ")
    .trim()

fun String.shortLawTitle(maxLength: Int = 42): String {
    val clean = withoutLawSymbols().removeSuffix(".").trim()
    if (clean.length <= maxLength) return clean

    // لا نخمّن نوع القانون بكلمة عامة مثل «المدني»، لأن ذلك كان يحوّل
    // «قانون الطيران المدني» خطأً إلى «القانون المدني». الاختصار يحافظ دائمًا
    // على الاسم الأصلي، ويفضّل القطع عند آخر مسافة حتى لا يقص كلمة من وسطها.
    val candidate = clean.take(maxLength - 1).trimEnd()
    val wordBoundary = candidate.lastIndexOf(' ')
    val shortened = if (wordBoundary >= maxLength / 2) candidate.take(wordBoundary) else candidate
    return shortened.trimEnd('،', '-', ' ') + "…"
}

fun lawCollectionKey(serial: String): String = when {
    serial.startsWith("C") -> "criminal"
    serial.startsWith("T") -> "commercial"
    serial.startsWith("L") -> "labor"
    serial.startsWith("D") -> "administrative-constitutional"
    serial.startsWith("M") -> "administrative-security"
    serial.startsWith("J") -> "administrative-judicial"
    serial.startsWith("F") -> "administrative-financial"
    serial.startsWith("X") -> "administrative-customs-tax"
    serial.startsWith("P") -> "administrative-service-media"
    serial.startsWith("H") -> "administrative-health-education"
    // عقود قانونية — بادئة K حتى لا تتعارض أرقامها مع القوانين المدنية
    serial.startsWith("K") -> "contracts"
    else -> "civil"
}
