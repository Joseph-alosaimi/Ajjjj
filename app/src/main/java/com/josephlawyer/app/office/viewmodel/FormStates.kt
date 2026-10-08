package com.josephlawyer.app.office.viewmodel

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import java.util.Calendar

/** تاريخ يوم غد عند منتصف الليل بالتوقيت المحلي */
internal fun tomorrowMillis(): Long = Calendar.getInstance().run {
    add(Calendar.DAY_OF_YEAR, 1)
    val y = get(Calendar.YEAR)
    val m = get(Calendar.MONTH)
    val d = get(Calendar.DAY_OF_MONTH)
    clear()
    set(y, m, d, 0, 0, 0)
    set(Calendar.MILLISECOND, 0)
    timeInMillis
}

/**
 * كائن حالة نموذج الموكل — يغلّف جميع حقول المسودة في مكان واحد
 */
class ClientFormState {
    var name = mutableStateOf("")
    var phone = mutableStateOf("")
    var email = mutableStateOf("")
    var nationalId = mutableStateOf("")
    var address = mutableStateOf("")
    var notes = mutableStateOf("")
    var type = mutableStateOf("فرد")

    fun clear() {
        name.value = ""
        phone.value = ""
        email.value = ""
        nationalId.value = ""
        address.value = ""
        notes.value = ""
        type.value = "فرد"
    }
}

/**
 * كائن حالة نموذج القضية
 */
class CaseFormState {
    var number = mutableStateOf("")
    var year = mutableStateOf("")
    var title = mutableStateOf("")
    var court = mutableStateOf("")
    var judgeName = mutableStateOf("")
    var opponent = mutableStateOf("")
    var description = mutableStateOf("")
    var fees = mutableStateOf("")
    var paid = mutableStateOf("")
    var caseType = mutableStateOf("مدنية")
    var criminalType = mutableStateOf("")
    var capacity = mutableStateOf("مدعي")
    var status = mutableStateOf("منظورة")
    var clientId = mutableStateOf(0L)

    fun clear() {
        number.value = ""
        year.value = ""
        title.value = ""
        court.value = ""
        judgeName.value = ""
        opponent.value = ""
        description.value = ""
        fees.value = ""
        paid.value = ""
        caseType.value = "مدنية"
        criminalType.value = ""
        capacity.value = "مدعي"
        status.value = "منظورة"
        clientId.value = 0L
    }
}

/**
 * كائن حالة نموذج الجلسة
 * تاريخ الجلسة الافتراضي هو تاريخ اليوم الحالي (وليس 1970) عند إضافة جلسة جديدة
 */
class SessionFormState {
    var date = mutableLongStateOf(System.currentTimeMillis())
    var nextDate = mutableLongStateOf(0L)
    var court = mutableStateOf("")
    var judgeName = mutableStateOf("")
    var purpose = mutableStateOf("")
    var decision = mutableStateOf("")
    var notes = mutableStateOf("")
    var done = mutableStateOf(false)

    fun clear() {
        date.value = System.currentTimeMillis()
        nextDate.value = 0L
        court.value = ""
        judgeName.value = ""
        purpose.value = ""
        decision.value = ""
        notes.value = ""
        done.value = false
    }
}

/**
 * كائن حالة نموذج الحكم
 */
class JudgmentFormState {
    var number = mutableStateOf("")
    var year = mutableStateOf("")
    var date = mutableLongStateOf(0L)
    var court = mutableStateOf("")
    var judgeName = mutableStateOf("")
    var summary = mutableStateOf("")
    var inFavor = mutableStateOf(true)
    var appealable = mutableStateOf(false)
    var appealDeadline = mutableLongStateOf(0L)
    var notes = mutableStateOf("")

    fun clear() {
        number.value = ""
        year.value = ""
        date.value = 0L
        court.value = ""
        judgeName.value = ""
        summary.value = ""
        inFavor.value = true
        appealable.value = false
        appealDeadline.value = 0L
        notes.value = ""
    }
}

/**
 * كائن حالة نموذج التنفيذ
 */
class ExecutionFormState {
    var fileNumber = mutableStateOf("")
    var fileYear = mutableStateOf("")
    var date = mutableLongStateOf(0L)
    var amount = mutableStateOf("")
    var collected = mutableStateOf("")
    var status = mutableStateOf("قيد التنفيذ")
    var notes = mutableStateOf("")

    fun clear() {
        fileNumber.value = ""
        fileYear.value = ""
        date.value = 0L
        amount.value = ""
        collected.value = ""
        status.value = "قيد التنفيذ"
        notes.value = ""
    }
}

/**
 * كائن حالة نموذج التنبيه
 */
class AlertFormState {
    var title = mutableStateOf("")
    var description = mutableStateOf("")
    var date = mutableLongStateOf(tomorrowMillis())
    var type = mutableStateOf("موعد")
    var caseId = mutableLongStateOf(0L)

    fun clear() {
        title.value = ""
        description.value = ""
        date.value = tomorrowMillis()
        type.value = "موعد"
        caseId.value = 0L
    }
}

/**
 * كائن حالة نموذج المهمة الإدارية — يحفظ المسودة مؤقتًا بحيث لا تضيع
 * البيانات المدخلة إذا أُغلق النموذج بالخطأ (رجوع/نقر خارج النافذة) قبل الحفظ.
 */
class AdminTaskFormState {
    var title = mutableStateOf("")
    var description = mutableStateOf("")
    // تاريخ يوم غد هو الخيار الافتراضي عند إضافة مهمة جديدة، مع بقاء إمكانية مسحه يدويًا.
    var dueDate = mutableLongStateOf(tomorrowMillis())
    var priority = mutableStateOf("متوسطة")
    var category = mutableStateOf("أخرى")
    var caseId = mutableLongStateOf(0L)

    fun clear() {
        title.value = ""
        description.value = ""
        dueDate.value = tomorrowMillis()
        priority.value = "متوسطة"
        category.value = "أخرى"
        caseId.value = 0L
    }
}

/**
 * كائن حالة نموذج ملف المكتب
 */
class OfficeFileFormState {
    var fileNumber = mutableStateOf("")
    var caseId = mutableLongStateOf(0L)
    var caseNumber = mutableStateOf("")
    var caseYear = mutableStateOf("")
    var title = mutableStateOf("")
    var caseType = mutableStateOf("مدنية")
    var court = mutableStateOf("")
    var clientId = mutableLongStateOf(0L)
    var clientName = mutableStateOf("")
    var clientPhone = mutableStateOf("")
    var capacity = mutableStateOf("مدعي")
    var opponent = mutableStateOf("")
    var details = mutableStateOf("")
    var color = mutableStateOf("general")

    fun clear() {
        fileNumber.value = ""
        caseId.longValue = 0L
        caseNumber.value = ""
        caseYear.value = ""
        title.value = ""
        caseType.value = "مدنية"
        court.value = ""
        clientId.longValue = 0L
        clientName.value = ""
        clientPhone.value = ""
        capacity.value = "مدعي"
        opponent.value = ""
        details.value = ""
        color.value = "general"
    }
}
