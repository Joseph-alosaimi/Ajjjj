package com.josephlawyer.app.core.data

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.josephlawyer.app.R

/**
 * إصلاح 2: فصل «المفتاح الداخلي الثابت» عن «التسمية المعروضة».
 *
 * القيم العربية (مثل "منظورة" أو "تاريخ الإضافة") كانت تُستخدم في آن واحد كنص معروض
 * وكمفتاح للمقارنة والحفظ في DataStore وكقيمة حقل status في قاعدة البيانات.
 * هذه الـ enums تثبّت تلك القيم كمفاتيح رسمية (`key` = القيمة المخزّنة فعليًا، فلا
 * حاجة لأي ترحيل بيانات) وتربط كل مفتاح بتسمية مترجمة من strings.xml. المنطق
 * (when/فرز/فلترة/DB) يبقى على المفتاح، والعرض يمرّ عبر [label] فقط.
 */
interface StableKey {
    val key: String
    @get:StringRes val labelRes: Int
}

/** حالات القضايا — المفاتيح مطابقة تمامًا للقيم المخزّنة في عمود `cases.status`. */
enum class CaseStatusKey(override val key: String, @StringRes override val labelRes: Int) : StableKey {
    PENDING("منظورة", R.string.case_status_pending),
    POSTPONED("مؤجلة", R.string.case_status_postponed),
    RESERVED("محجوزة", R.string.case_status_reserved),
    JUDGED("محكوم فيها", R.string.case_status_judged),
    EXECUTION("تنفيذ", R.string.case_status_execution),
    IN_PROGRESS("قيد المعاملة", R.string.case_status_in_progress);

    companion object {
        /** مفتاح فلتر «الكل» (ليس حالة مخزّنة، لكنه يُقارَن به في الفلترة). */
        const val ALL_KEY = "الكل"

        /** تسوية الفروق الإملائية الشائعة في العربية (التاء المربوطة والهمزات والياء). */
        fun normalize(text: String): String =
            text.trim()
                .lowercase()
                .replace('ة', 'ه')
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace('آ', 'ا')
                .replace('ى', 'ي')

        fun fromKey(key: String): CaseStatusKey? {
            val trimmed = key.trim()
            val exact = entries.firstOrNull { it.key == trimmed }
            if (exact != null) return exact
            val byName = entries.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
            if (byName != null) return byName
            val norm = normalize(trimmed)
            return entries.firstOrNull { normalize(it.key) == norm }
        }

        /**
         * إصلاح 4.3: مقارنة آمنة ضد الفروق الإملائية واللغوية في الحالة المخزّنة
         * (مثل منظورة/منظوره، مؤجلة/مؤجله، وأسماء الـ enum الإنجليزية).
         */
        fun matches(expected: CaseStatusKey, actual: String): Boolean {
            return fromKey(actual) == expected
        }
    }
}

/** مفاتيح فرز القضايا — مطابقة للقيم المحفوظة في DataStore (case_sort_by). */
enum class CaseSortKey(override val key: String, @StringRes override val labelRes: Int) : StableKey {
    CASE_NUMBER("رقم القضية", R.string.sort_key_case_number),
    CREATED_AT("تاريخ الإضافة", R.string.sort_key_created_at),
    CLIENT("الموكل", R.string.sort_key_client),
    TYPE("النوع", R.string.sort_key_type),
    STATUS("الحالة", R.string.sort_key_status);
}

/** مفاتيح فرز الموكلين — مطابقة للقيم المحفوظة في DataStore (client_sort_by). */
enum class ClientSortKey(override val key: String, @StringRes override val labelRes: Int) : StableKey {
    NAME("الاسم", R.string.sort_key_name),
    CREATED_AT("تاريخ الإضافة", R.string.sort_key_created_at);
}

/** مفاتيح فرز ملفات المكتب — مطابقة للقيم المحفوظة في DataStore (office_file_sort_by). */
enum class OfficeFileSortKey(override val key: String, @StringRes override val labelRes: Int) : StableKey {
    FILE_NUMBER("رقم الملف", R.string.sort_key_file_number),
    CREATED_AT("تاريخ الإضافة", R.string.sort_key_created_at),
    SUBJECT("الموضوع", R.string.sort_key_subject),
    COLOR("اللون", R.string.sort_key_color);
}

/** يعيد مورد التسمية لمفتاح ثابت، أو null إن لم يكن معروفًا. */
fun stableKeyLabelRes(key: String): Int? {
    if (key == CaseStatusKey.ALL_KEY) return R.string.case_filter_all
    val status = CaseStatusKey.fromKey(key)
    if (status != null) return status.labelRes
    val all: List<StableKey> = CaseSortKey.entries + ClientSortKey.entries + OfficeFileSortKey.entries
    val trimmed = key.trim()
    return all.firstOrNull { it.key == trimmed || (it as? Enum<*>)?.name.equals(trimmed, ignoreCase = true) }?.labelRes
}

/** التسمية المترجمة للمفتاح الثابت؛ تعود إلى المفتاح نفسه إن لم يكن معروفًا (توافق رجعي). */
@Composable
fun stableKeyLabel(key: String): String {
    val res = stableKeyLabelRes(key) ?: return key
    return stringResource(res)
}
