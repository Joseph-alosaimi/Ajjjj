package com.josephlawyer.app.library.sanhoury.data

import kotlinx.serialization.Serializable

/**
 * وثيقة مجلد كامل من موسوعة السنهوري «الوسيط في شرح القانون المدني»، محوّلة من
 * ملف Word أصلي إلى بنية JSON منظمة (عناوين هرمية، فهرس تفاعلي، متن، حواشٍ).
 *
 * كل مجلد محفوظ كملف JSON مضغوط GZIP مستقل في assets/sanhoury/sanhoury_volN.jsongzip
 */
@Serializable
data class SanhouryDocument(
    val volume: Int,
    val title: String,
    val subtitle: String = "",
    val author: String = "",
    val blocks: List<SanhouryBlock> = emptyList(),
    val footnotes: Map<String, String> = emptyMap(),
)

/**
 * عنصر واحد من عناصر المستند بترتيب القراءة الطبيعي.
 *
 * @param type نوع العنصر: heading (عنوان هرمي) / toc (مدخل فهرس قابل للنقر) /
 *             body (متن) / preface (فقرة تمهيدية) / edition (بيانات إصدار/نشر)
 * @param level مستوى العنوان الهرمي (1-9) لعناصر heading وtoc فقط
 * @param text النص الظاهر (تتضمن فقرات body رموز حاشية مضمّنة بصيغة {{fn:ID}})
 * @param page رقم الصفحة الأصلية في الطبعة المطبوعة (لعناصر toc/preface فقط، مرجعي وليس قابلاً للتنقل)
 * @param targetIndex فهرس العنصر الهدف داخل قائمة blocks (لعناصر toc القابلة للنقر فقط)
 */
@Serializable
data class SanhouryBlock(
    val type: String,
    val level: Int? = null,
    val text: String = "",
    val page: String? = null,
    val targetIndex: Int? = null,
)

/** معلومات وصفية عن مجلد قبل تحميل محتواه الكامل — تُستخدم في شاشة اختيار المجلدات. */
data class SanhouryVolumeInfo(
    val volume: Int,
    val title: String,
    val available: Boolean,
)

/** القائمة الثابتة لمجلدات الموسوعة العشرة. الموسوعة كاملة ومتوفرة الآن بأجزائها العشرة. */
val SANHOURY_VOLUMES = listOf(
    SanhouryVolumeInfo(1, "نظرية الالتزام بوجه عام - مصادر الالتزام", available = true),
    SanhouryVolumeInfo(2, "نظرية الالتزام بوجه عام - الإثبات - آثار الالتزام", available = true),
    SanhouryVolumeInfo(3, "نظرية الالتزام بوجه عام - أوصاف الالتزام - الحوالة - الانقضاء", available = true),
    SanhouryVolumeInfo(4, "العقود التي تقع على الملكية - المجلد الأول: البيع والمقايضة", available = true),
    SanhouryVolumeInfo(5, "العقود التي تقع على الملكية - المجلد الثاني: الهبة والشركة والقرض والدخل الدائم والصلح", available = true),
    SanhouryVolumeInfo(6, "العقود الواردة على الانتفاع بالشيء - المجلدان الأول والثاني: الإيجار والعارية", available = true),
    SanhouryVolumeInfo(7, "العقود الواردة على العمل والغرر - المجلد الأول: المقاولة والوكالة والوديعة والحراسة - المجلد الثاني: المقامرة والرهان والمرتب مدى الحياة وعقد التأمين", available = true),
    SanhouryVolumeInfo(8, "حق الملكية: مع شرح مفصّل للأشياء والأموال", available = true),
    SanhouryVolumeInfo(9, "أسباب كسب الملكية مع الحقوق العينية الأصلية المتفرعة عنها: حق الانتفاع وحق الارتفاق", available = true),
    SanhouryVolumeInfo(10, "التأمينات الشخصية والعينية", available = true),
)

/**
 * مجلدات تبويب «التعاليق» — التعاليق على الأحكام القضائية، بنفس بنية مجلدات
 * السنهوري (تُقرأ عبر SanhouryReaderScreen من assets/التعاليق/taaliq_volN.jsongzip).
 */
val TAALIQ_VOLUMES = listOf(
    SanhouryVolumeInfo(1, "التعاليق على أحكام المرافعات والإثبات، ومتفرقة", available = true),
    SanhouryVolumeInfo(2, "التعاليق على أحكام التحكيم", available = true),
    SanhouryVolumeInfo(3, "التعاليق على الأحكام المدنية، وأحكام متفرقة", available = true),
    SanhouryVolumeInfo(4, "التعاليق على الأحكام الشخصية", available = true),
    SanhouryVolumeInfo(5, "التعاليق على الأحكام التجارية", available = true),
    SanhouryVolumeInfo(6, "التعاليق على الأحكام الجزائية", available = true),
    SanhouryVolumeInfo(7, "التعاليق على الأحكام العمالية، والإدارية", available = true),
)
