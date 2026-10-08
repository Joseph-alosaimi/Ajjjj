package com.josephlawyer.app.office.viewmodel

import android.content.Context
import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.Execution
import com.josephlawyer.app.core.data.Judgment
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.util.formatCaseNumber
import com.josephlawyer.app.core.util.toArabicNumerals

/**
 * يضيف بيانات تجريبية إضافية مساوية للبيانات الأصلية (10 موكلين، 20 قضية، 20 تنبيهًا، 10 أعمال إدارية)
 * بشرط أن تكون البيانات الأصلية قد حُملت سابقاً ولم يتم حذف جميع البيانات.
 */
internal class ExtraDemoSeeder(private val repo: Repository, private val context: Context) {
    suspend fun append(): String {
        val isLoaded = LawyerSettings.isDemoLoadedOnce(context)
        val hasData = repo.clientDao.allOnce().isNotEmpty()

        if (!isLoaded || !hasData) {
            return "عفوًا، لا يمكن إضافة البيانات التجريبية الإضافية إلا بعد تحميل البيانات التجريبية الأصلية وعدم حذف البيانات"
        }

        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val rnd = kotlin.random.Random(now xor 20260729L)

        val maleFirst = listOf("عادل", "ماجد", "نبيل", "جمال", "بشير", "سامي", "وضاح", "عصام")
        val femaleFirst = listOf("نجلاء", "هدى", "أسماء", "رنا", "ابتسام")
        val family = listOf("الحداد", "العولقي", "السامعي", "الريمي", "الكثيري", "المخلافي", "باوزير", "السنباني")
        val cities = listOf("صنعاء", "عدن", "تعز", "المكلا", "سيئون", "حجة")
        val companyNames = listOf("شركة المستقبل للخدمات العقارية", "مؤسسة الرائد للتوريدات العمومية", "شركة الفجر للنقل والتجارة")
        val professions = listOf("رجل أعمال", "مهندس ديكور", "مستشار اقتصادي", "مدير تسويق", "صيدلي")

        fun pick(list: List<String>): String = list[rnd.nextInt(list.size)]
        fun phone(): String = pick(listOf("77", "73", "71", "70", "78")) + (1000000 + rnd.nextInt(9000000)).toString().substring(0, 7)

        // ===== 1. إضافة 10 موكلين إضافيين =====
        val newClientIds = mutableListOf<Long>()
        repeat(7) { i ->
            val name = "${pick(maleFirst)} ${pick(maleFirst)} ${pick(family)}"
            val id = repo.clientDao.insert(
                Client(
                    name = name,
                    phone = phone(),
                    email = "extra_client${i + 1}@example.com",
                    nationalId = pick(professions),
                    address = "${pick(cities)} - الحي التجاري",
                    type = "فرد",
                    notes = "دفعة إضافية - فرد",
                )
            )
            newClientIds.add(id)
        }

        repeat(3) { i ->
            val name = companyNames[i % companyNames.size]
            val id = repo.clientDao.insert(
                Client(
                    name = name,
                    phone = phone(),
                    email = "extra_info${i + 1}@company.com",
                    nationalId = "سجل تجاري 7099$i",
                    address = "${pick(cities)} - شارع المطار",
                    type = "شركة",
                    notes = "دفعة إضافية - شركة",
                )
            )
            newClientIds.add(id)
        }

        // ===== 2. إضافة 20 قضية إضافية متنوعة =====
        data class ExtraCaseDef(
            val type: String,
            val title: String,
            val court: String,
            val capacity: String,
            val opponent: String,
            val status: String,
            val purpose: String,
            val decision: String,
        )

        val extraCaseDefs = listOf(
            ExtraCaseDef("مدنية", "دعوى إزالة تعدٍّ على عقار", "صنعاء الابتدائية", "مدعي", "هاشم عبدالملك زبارة", "منظورة", "سماع أقوال الشهود", "تأجيل لاستكمال البينة"),
            ExtraCaseDef("مدنية", "دعوى فسخ عقد مقاولة", "عدن الابتدائية", "مدعى عليه", "مؤسسة الأفق للإنشاءات", "منظورة", "تقديم المستندات والرد", "ندب خبير معاينة"),
            ExtraCaseDef("مدنية", "دعوى استرداد حيازة محل", "تعز الابتدائية", "مدعي", "شرف الدين المطري", "مؤجلة", "معاينة محل المحل التجاري", "حجز الدعوى للحكم"),
            ExtraCaseDef("مدنية", "دعوى مطالبة بثمن مبيع", "الحديدة الابتدائية", "مدعي", "شركة النصر التجارية", "محكوم فيها", "المرافعة الختامية", "حجز الدعوى للحكم"),

            ExtraCaseDef("تجارية", "نزاع شراكة تجارية وتصفية", "التجارية بالأمانة", "مدعي", "حسام توفيق القدسي", "منظورة", "فحص الدفاتر التجارية", "تأجيل لمناقشة التقرير"),
            ExtraCaseDef("تجارية", "دعوى تعويض ضرر عقدي", "التجارية - عدن", "مدعى عليه", "شركة المشرق للتجارة", "محجوزة", "تقديم المذكرات الختامية", "حجز الدعوى للحكم"),
            ExtraCaseDef("تجارية", "دعوى مطالبة بقيمة شيكات", "التجارية - تعز", "مدعي", "مؤسسة الرؤية للصرافة", "تنفيذ", "استلام أصل الشيكات", "إحالة الملف للتنفيذ"),

            ExtraCaseDef("أحوال شخصية", "دعوى تطليق للضرر وحضانة", "صنعاء للأحوال الشخصية", "مدعي", "هاني عمر الحضرمي", "منظورة", "عرض الصلح الشرعي", "تأجيل للصلح"),
            ExtraCaseDef("أحوال شخصية", "دعوى إثبات نسب وحصر وراثة", "إب للأحوال الشخصية", "مدعي", "أسرة المرحوم الآنسي", "مؤجلة", "سماع الشهود والوثائق", "إحالة لإستخراج الحصر"),
            ExtraCaseDef("أحوال شخصية", "دعوى نفقة تعليمية وصحية", "عدن للأحوال الشخصية", "مدعي", "سهام ناصر الكهالي", "محكوم فيها", "تقدير قيمة النفقة", "حجز الدعوى للحكم"),

            ExtraCaseDef("جنائية", "قضية سرقة موصوفة محلات", "جنايات صنعاء", "مجني عليه", "كمال سعيد الصالحي", "منظورة", "سماع أقوال الشهود", "تأجيل لإحالة الملف"),
            ExtraCaseDef("جنائية", "قضية إتلاف عمداً ومطالبة مدنية", "جنايات عدن", "متهم", "النيابة العامة", "منظورة", "مناقشة أدلة الإثبات", "تمكين الدفاع من الرد"),
            ExtraCaseDef("جنائية", "قضية خيانة أمانة تجارية", "جنايات تعز", "متهم", "النيابة العامة", "مؤجلة", "سماع الشاهد المدني", "تأجيل للجلسة القادمة"),
            ExtraCaseDef("جنائية", "قضية التهديد عبر الوسائل", "جنايات إب", "مجني عليه", "وليد خالد الأهدل", "محكوم فيها", "سماع مرافعة الدفاع", "حجز القضية للنطق بالحكم"),

            ExtraCaseDef("عمالية", "دعوى إصابة عمل وتأمين", "العمل - صنعاء", "مدعي", "شركة سبأ للتصنيع", "منظورة", "ندب الخبير الطبي", "تأجيل لورود التقرير"),
            ExtraCaseDef("عمالية", "دعوى احتساب ساعات إضافية", "العمل - عدن", "مدعي", "مؤسسة الاتحاد", "محكوم فيها", "فحص سجل الحضور", "حجز الدعوى للحكم"),
            ExtraCaseDef("عمالية", "مطالبة بمستحقات نهاية الخدمة", "العمل - تعز", "مدعى عليه", "نبيل حسن المخلافي", "تنفيذ", "حساب المستحقات", "إصدار أمر التنفيذ"),

            ExtraCaseDef("إدارية", "طعن في قرار ترقية ووظيفي", "الإدارية - صنعاء", "مدعي", "المؤسسة العامة للكهرباء", "منظورة", "تقديم مذكرة الطعن", "إلزام الجهة بتقديم الملف"),
            ExtraCaseDef("إدارية", "دعوى إلغاء غرامة إدارية", "الإدارية - عدن", "مدعي", "مصلحة الضرائب", "محجوزة", "فحص القرار الإداري", "حجز الطعن للحكم"),
            ExtraCaseDef("إدارية", "مطالبة بتنفيذ قرار إداري", "الإدارية - تعز", "مدعي", "مكتب التربية والتعليم", "تنفيذ", "مراجعة تنفيذ القرار", "إحالة القرار للتنفيذ الجبري"),
        )

        val judges = listOf("أحمد محمد المطري", "عبدالله صالح", "يوسف أحمد", "سالم عوض باوزير", "فيصل عمر بن يحيى", "عبدالرحمن الآنسي")
        val hijriYears = listOf("1445", "1446", "1447")

        var extraSessionsTotal = 0
        var extraJudgmentsTotal = 0
        var extraExecutionsTotal = 0

        data class CreatedExtraCase(
            val id: Long,
            val caseNumber: String,
            val caseYear: String,
            val title: String,
            val createdAt: Long,
        )

        val createdExtraCases = mutableListOf<CreatedExtraCase>()

        extraCaseDefs.forEachIndexed { index, cd ->
            val caseNum = (301 + index).toString()
            val year = pick(hijriYears)
            val cId = newClientIds[index % newClientIds.size]
            val createdAt = now - (20 + index * 8) * day

            val id = repo.caseDao.insert(
                CaseEntity(
                    caseNumber = caseNum,
                    caseYear = year,
                    title = cd.title,
                    clientId = cId,
                    court = cd.court,
                    judgeName = pick(judges),
                    caseType = cd.type,
                    criminalType = if (cd.type == "جنائية") pick(listOf("جسيمة", "غير جسيمة")) else "",
                    opponent = cd.opponent,
                    capacity = cd.capacity,
                    status = cd.status,
                    fees = (60000 + index * 4000).toDouble(),
                    paid = if (cd.status in listOf("محكوم فيها", "تنفيذ")) (35000 + index * 3000).toDouble() else (15000 + index * 2000).toDouble(),
                    description = "${cd.title} - دفعة بيانات إضافية رقم ${index + 1}",
                    createdAt = createdAt,
                )
            )

            createdExtraCases.add(CreatedExtraCase(id, caseNum, year, cd.title, createdAt))

            // جلسات
            repo.sessionDao.insert(
                Session(
                    caseId = id,
                    date = createdAt + 8 * day,
                    court = cd.court,
                    judgeName = pick(judges),
                    purpose = cd.purpose,
                    decision = cd.decision,
                    nextDate = if (cd.status == "منظورة") now + (3 + index % 8) * day else 0L,
                    done = cd.status != "منظورة",
                )
            )
            extraSessionsTotal++

            if (cd.status == "منظورة") {
                repo.sessionDao.insert(
                    Session(
                        caseId = id,
                        date = now + (3 + index % 8) * day,
                        court = cd.court,
                        judgeName = pick(judges),
                        purpose = "متابعة " + cd.purpose,
                        decision = "",
                        nextDate = now + (18 + index % 8) * day,
                        done = false,
                    )
                )
                extraSessionsTotal++
            }

            // أحكام
            if (cd.status == "محكوم فيها" || cd.status == "تنفيذ") {
                repo.judgmentDao.insert(
                    Judgment(
                        caseId = id,
                        judgmentNumber = (400 + index).toString(),
                        judgmentYear = year,
                        date = createdAt + 20 * day,
                        court = cd.court,
                        judgeName = pick(judges),
                        summary = "الحكم بصحة الادعاء وإلزام الخصم بالأداء والمصاريف.",
                        inFavor = true,
                        appealable = cd.status == "محكوم فيها",
                        appealDeadline = if (cd.status == "محكوم فيها") now + (12 + index) * day else 0L,
                    )
                )
                extraJudgmentsTotal++
            }

            // تنفيذ
            if (cd.status == "تنفيذ") {
                repo.executionDao.insert(
                    Execution(
                        caseId = id,
                        fileNumber = (80 + index).toString(),
                        fileYear = year,
                        date = createdAt + 22 * day,
                        amount = (60000 + index * 4000).toDouble(),
                        collected = (25000 + index * 2000).toDouble(),
                        status = "قيد التنفيذ",
                    )
                )
                extraExecutionsTotal++
            }
        }

        // ===== 3. إضافة 20 تنبيهًا إضافيًا (قادمة، سابقة، منجزة، قبل وبعد الإضافة، مواعيد قريبة وبعيدة) =====
        val alertTemplates = listOf(
            Triple("جلسة استئناف قادمة", "إعداد صحيفة الاستئناف والمستندات المؤيدة", "جلسة"),
            Triple("موعد استلام نسخة الحكم", "مراجعة قلم الكتاب لاستلام منطوق الحكم", "حكم"),
            Triple("متابعة إجراءات التنفيذ الجبري", "متابعة المنفذ ضد بالصيغة التنفيذية", "تنفيذ"),
            Triple("جلسة صلح مع الموكل والخصم", "حضور جلسة الصلح الودية قبل المرافعة", "موعد"),
            Triple("مراجعة قلم التوريدات", "سداد التأمين القضائي والأمانات", "عام"),
            Triple("إعداد مذكرة رد ختامية", "صياغة المذكرة وتسليمها للمحكمة", "جلسة"),
        )

        repeat(20) { i ->
            val (title, desc, type) = alertTemplates[i % alertTemplates.size]
            val linkedCase = createdExtraCases[i % createdExtraCases.size]

            val isDone = i in 14..19
            val isFuture = i in 0..7
            val isPastUncompleted = i in 8..13

            val offsetDays = when {
                isFuture && i % 2 == 0 -> (1..3).random(rnd)
                isFuture -> (15..30).random(rnd)
                isPastUncompleted && i % 2 == 0 -> -(1..3).random(rnd)
                isPastUncompleted -> -(15..35).random(rnd)
                i % 2 == 0 -> -(2..4).random(rnd)
                else -> -(12..28).random(rnd)
            }

            val alertDate = if (i % 3 == 0) {
                linkedCase.createdAt - (2..4).random(rnd) * day
            } else {
                now + offsetDays * day
            }

            val caseLabel = "${formatCaseNumber(linkedCase.caseNumber, linkedCase.caseYear)} - ${linkedCase.title}"

            repo.alertDao.insert(
                Alert(
                    title = title,
                    description = "$desc - ($caseLabel)",
                    date = alertDate,
                    caseId = linkedCase.id,
                    type = type,
                    done = isDone,
                )
            )
        }

        // ===== 4. إضافة 10 أعمال إدارية إضافية =====
        val extraAdminTasks = listOf(
            Triple("تجديد الاشتراك الإلكتروني", "تجديد باقة الاتصالات والإنترنت للمكتب", "أخرى"),
            Triple("مراجعة السجل التجاري للموكلين", "التحقق من صلاحية السجلات التجارية للعملاء", "مراجعة"),
            Triple("طباعة وتجليد المذكرات", "تجهيز حوافظ المذكرات القانونية للجلسات", "تسليم"),
            Triple("ترتيب وحفظ الأحكام", "فهرسة الأحكام الصادرة واستخراج صورها", "أخرى"),
            Triple("متابعة إعلان الأحكام", "التأكد من إعلان الأحكام القضائية للخصوم", "متابعة"),
            Triple("شراء أختام وأدوات توثيق", "توفير الأختام والمستلزمات لمكتب المحاماة", "أخرى"),
            Triple("تحديث دليل هاتف المحامين", "إضافة الأرقام والعناوين الجديدة للمحامين", "مراجعة"),
            Triple("جرد المصروفات والأتعاب", "إعداد كشف الحساب الدوري لأتعاب القضايا", "مراجعة"),
            Triple("متابعة طلبات التوثيق", "التواصل مع قلم التوثيق لاستلام العقود", "متابعة"),
            Triple("صيانة أرشفة السحابة", "رفع النسخ الاحتياطية وتأمين الملفات", "أخرى"),
        )

        val priorities = listOf("عالية", "متوسطة", "منخفضة")

        repeat(10) { i ->
            val (title, desc, cat) = extraAdminTasks[i]
            val isDone = i < 4
            val dueDate = if (isDone) now - (1 + i * 2) * day else now + (1 + i * 3) * day

            repo.adminTaskDao.insert(
                AdminTask(
                    title = title,
                    description = desc,
                    dueDate = dueDate,
                    priority = priorities[i % priorities.size],
                    category = cat,
                    done = isDone,
                    completedAt = if (isDone) now - (i + 1) * day else 0L,
                )
            )
        }

        return "تمت إضافة البيانات التجريبية الإضافية بنجاح: ${10.toString().toArabicNumerals()} موكلين، ${20.toString().toArabicNumerals()} قضية، ${20.toString().toArabicNumerals()} تنبيهًا، و${10.toString().toArabicNumerals()} أعمال إدارية إضافية"
    }
}