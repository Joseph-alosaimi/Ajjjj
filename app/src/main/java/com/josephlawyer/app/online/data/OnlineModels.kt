/**
 * OnlineModels - نماذج بيانات الخدمات الأونلاين
 *
 * تحتوي على نماذج نتائج البحث في:
 * 1. دليل المحامين — نقابة المحامين اليمنيين (sanaaba.org)
 * 2. دليل النقض — المحكمة العليا اليمنية (ysc.org.ye)
 */
package com.josephlawyer.app.online.data

/** حالة عامة لأي عملية شبكة */
sealed interface NetState<out T> {
    data object Idle : NetState<Nothing>
    data object Loading : NetState<Nothing>
    data class Success<T>(val data: T) : NetState<T>
    data class Error(val message: String) : NetState<Nothing>
}

/**
 * سجل محامٍ في دليل نقابة المحامين اليمنيين
 */
data class LawyerRecord(
    val registryNo: String = "",
    val name: String = "",
    val degree: String = "",
    val branch: String = "",
    val mobile: String = "",
    val mobile2: String = "",
    val yo: String = "",
    val sabafon: String = "",
    val why: String = "",
    val office: String = "",
    val home: String = "",
    val fax: String = "",
    val address: String = "",
    val email: String = "",
) {
    /** كل أرقام الهواتف المتاحة مع تسمياتها (تُستبعد الفارغة) */
    val phones: List<Pair<String, String>>
        get() = listOf(
            "موبايل" to mobile,
            "موبايل 2" to mobile2,
            "يو" to yo,
            "سبأفون" to sabafon,
            "واي" to why,
            "المكتب" to office,
            "المنزل" to home,
            "فاكس" to fax,
        ).filter { it.second.isNotBlank() }

    /** أول رقم قابل للاتصال */
    val primaryPhone: String
        get() = phones.firstOrNull()?.second ?: ""

    /** قائمة الإيميلات (الحقل قد يحتوي أكثر من إيميل مفصولة بـ - أو مسافة) */
    val emails: List<String>
        get() = email.split('-', ',', ' ', ';')
            .map { it.trim() }
            .filter { it.contains('@') && it.length > 4 }
}

/**
 * صفحة نتائج دليل المحامين.
 * موقع النقابة يعرض 20 سجلًا في كل صفحة (المعامل cpage)،
 * لذا نحتفظ بالسجلات المُحمّلة تراكميًا مع معرفة المتبقي.
 */
data class LawyerPage(
    val records: List<LawyerRecord> = emptyList(),
    /** إجمالي عدد النتائج كما يعلنه الموقع (حقل "العدد") */
    val totalCount: Int = 0,
    val loadedPages: Int = 1,
    val totalPages: Int = 1,
    val query: String = "",
) {
    val hasMore: Boolean get() = loadedPages < totalPages
}

/**
 * سجل بلاغ وارد في نقابة المحامين اليمنيين
 */
data class NoticeRecord(
    val reportNo: String = "",
    val decisionNo: String = "",
    val name: String = "",
    val date: String = "",
    val decision: String = "",
)

/**
 * صفحة نتائج دليل البلاغات الواردة
 */
data class NoticePage(
    val records: List<NoticeRecord> = emptyList(),
    val totalCount: Int = 0,
    val query: String = "",
    val loadedPages: Int = 1,
    val totalPages: Int = 1,
) {
    val hasMore: Boolean get() = loadedPages < totalPages
}

/**
 * نتيجة بحث في المحكمة العليا (صف واحد في جدول النتائج)
 */
data class CassationResult(
    val appellant: String = "",
    val respondent: String = "",
    val smsCode: String = "",
)

/**
 * تفاصيل قضية في المحكمة العليا (صفحة Details.aspx)
 */
data class CassationDetail(
    val appellant: String = "",
    val respondent: String = "",
    val caseType: String = "",
    val receivedDate: String = "",
    val smsCode: String = "",
    val status: String = "",
) {
    /** هل ما زالت القضية منظورة لدى المحكمة العليا؟ */
    val isPending: Boolean
        get() = status.contains("مازالت") || status.contains("ما زالت") ||
            status.contains("في المحكمة") || status.contains("منظور")

    /** تصنيف مبسّط للحالة يُعرض كشارة */
    val statusLabel: String
        get() = when {
            status.isBlank() -> "غير محدد"
            isPending -> "منظورة"
            else -> "تم الفصل فيها"
        }
}

/**
 * صفحة نتائج بحث النقض.
 * موقع المحكمة العليا يعرض دفعة ثابتة في كل صفحة عبر ترقيم ASP.NET، لكن الواجهة
 * تُراكم النتائج تراكميًا (مثل دليل المحامين): تظهر الدفعة الأولى ثم تُلحق كل دفعة
 * جديدة بالنتائج السابقة عند الضغط على «عرض المزيد».
 *
 * - [results] كل النتائج المحمّلة تراكميًا حتى الآن.
 * - [currentPage] أعلى صفحة تم تحميلها فعليًا (تُستخدم لطلب الصفحة التالية).
 * - [viewState]/[viewStateGenerator]/[eventValidation] حقول آخر استجابة، لازمة
 *   لطلب الصفحة التالية عبر __doPostBack.
 */
data class CassationPage(
    val results: List<CassationResult> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    /** حقول ASP.NET المخفية اللازمة لطلب الصفحات التالية */
    val viewState: String = "",
    val viewStateGenerator: String = "",
    val eventValidation: String = "",
    /** معايير البحث الأصلية — تُعاد استخدامها عند تغيير الصفحة */
    val query: String = "",
    val typeCode: String = "0",
    val branchCode: String = "0",
    val appealNo: String = "",
) {
    /** هل تبقّت صفحات لم تُحمّل بعد؟ */
    val hasMore: Boolean get() = currentPage < totalPages
}

/** فرع/محكمة في قائمة البحث لدى المحكمة العليا */
data class YscBranch(val code: String, val name: String)

/** نوع الطعن */
data class YscType(val code: String, val name: String)

object YscOptions {
    val branches = listOf(
        YscBranch("0", "الكل"),
        YscBranch("1", "الأمانة"),
        YscBranch("2", "عدن"),
        YscBranch("3", "صنعاء والجوف"),
        YscBranch("4", "تعز"),
        YscBranch("5", "حضرموت"),
        YscBranch("6", "الحديدة"),
        YscBranch("7", "إب"),
        YscBranch("8", "لحج"),
        YscBranch("9", "حجة"),
        YscBranch("10", "الضالع"),
        YscBranch("11", "ذمار"),
        YscBranch("12", "البيضاء"),
        YscBranch("13", "أبين"),
        YscBranch("14", "عمران"),
        YscBranch("15", "صعدة"),
        YscBranch("16", "شبوة"),
        YscBranch("17", "المهرة"),
        YscBranch("18", "المحويت"),
        YscBranch("19", "مأرب"),
        YscBranch("20", "ريمة"),
        YscBranch("21", "النائب العام"),
        YscBranch("22", "المحكمة الاستئنافية المتخصصة"),
        YscBranch("23", "المحكمة الاستئنافية العسكرية"),
    )

    val types = listOf(
        YscType("0", "الكل"),
        YscType("طعن", "طعن"),
        YscType("التماس", "التماس"),
    )
}



// ==================== دليل النقض - عدن (sc-yemen.com) ====================

/**
 * قضية من خدمة الاستعلام لدى المحكمة العليا - العاصمة المؤقتة عدن.
 * المصدر: POST https://cp.sc-yemen.com/api/issues
 */
@kotlinx.serialization.Serializable
data class AdenCassationIssue(
    val id: Long = 0,
    val issueNumber: String = "",
    val issueType: String = "",
    val arrivalDateM: String = "",
    val arrivalDateH: String = "",
    val arrivalSide: String = "",
    val appellantName: String = "",
    val againstAppellantName: String = "",
    val releaseDateM: String = "",
    val releaseDateH: String = "",
    val sentTo: String = "",
) {
    /** هل ما زالت القضية قيد النظر (لم يُسجَّل تاريخ إصدار)؟ */
    val isPending: Boolean get() = releaseDateM.isBlank()

    val statusLabel: String
        get() = when {
            isPending -> "منظورة"
            else -> "تم الفصل فيها"
        }

    /** نص وصفي للحالة يُعرض تحت الشارة */
    val status: String
        get() = when {
            releaseDateM.isNotBlank() -> buildString {
                append("صدرت بتاريخ $releaseDateM")
                if (sentTo.isNotBlank()) append(" — أُرسلت إلى: $sentTo")
            }
            else -> "ما زالت قيد النظر لدى المحكمة العليا (عدن)"
        }
}

/** صفحة نتائج بحث النقض - عدن (الموقع يُرجع القائمة كاملة دفعة واحدة بلا ترقيم) */
data class AdenCassationPage(
    val results: List<AdenCassationIssue> = emptyList(),
    val appellantQuery: String = "",
    val againstQuery: String = "",
)
