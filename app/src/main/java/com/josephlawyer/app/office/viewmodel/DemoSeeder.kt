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
 * مولّد البيانات التجريبية الأساسية:
 * 10 موكلين، 20 قضية متنوعة مع الجلسات والأحكام والتنفيذ، 20 تنبيهًا، و10 أعمال إدارية.
 */
internal class DemoSeeder(private val repo: Repository, private val context: Context) {
    suspend fun seed(): String {
        if (repo.clientDao.allOnce().isNotEmpty()) {
            return "توجد بيانات بالفعل، لا يمكن تحميل البيانات التجريبية الأصلية إلا عند مسح البيانات"
        }

        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val rnd = kotlin.random.Random(20260729L)

        val maleFirst = listOf("محمد", "أحمد", "علي", "عبدالله", "خالد", "سالم", "ناصر", "عبدالكريم", "فيصل", "يوسف")
        val femaleFirst = listOf("فاطمة", "أروى", "سمية", "خديجة", "مريم")
        val family = listOf("الصالحي", "الشامي", "الحضرمي", "القدسي", "الحيمي", "المطري", "الشرعبي", "الآنسي", "الوصابي", "زبارة")
        val cities = listOf("صنعاء", "عدن", "تعز", "الحديدة", "إب", "ذمار")
        val companyNames = listOf("شركة سبأ للتجارة والمقاولات", "مؤسسة النور للاستيراد والتصدير", "شركة الأمانة للصرافة والتحويلات")
        val professions = listOf("تاجر", "مهندس", "طبيب", "معلم", "محاسب", "مقاول", "صاحب مطعم")

        fun pick(list: List<String>): String = list[rnd.nextInt(list.size)]
        fun phone(): String = pick(listOf("77", "73", "71", "70", "78")) + (1000000 + rnd.nextInt(9000000)).toString().substring(0, 7)

        // ===== 1. توليد 10 موكلين (7 أفراد + 3 شركات) =====
        val clientIds = mutableListOf<Long>()
        val clientIsCompany = mutableListOf<Boolean>()

        repeat(7) { i ->
            val name = "${pick(maleFirst)} ${pick(maleFirst)} ${pick(family)}"
            val id = repo.clientDao.insert(
                Client(
                    name = name,
                    phone = phone(),
                    email = "client${i + 1}@example.com",
                    nationalId = pick(professions),
                    address = "${pick(cities)} - المركز",
                    type = "فرد",
                    notes = "موكل فرد - بيانات تجريبية",
                )
            )
            clientIds.add(id)
            clientIsCompany.add(false)
        }

        repeat(3) { i ->
            val name = companyNames[i % companyNames.size]
            val id = repo.clientDao.insert(
                Client(
                    name = name,
                    phone = phone(),
                    email = "info@company${i + 1}.com",
                    nationalId = "سجل تجاري 4015$i",
                    address = "${pick(cities)} - الشارع الرئيسي",
                    type = "شركة",
                    notes = "عميل مؤسسي - بيانات تجريبية",
                )
            )
            clientIds.add(id)
            clientIsCompany.add(true)
        }

        // ===== 2. توليد 20 قضية متنوعة =====
        data class CaseDef(
            val type: String,
            val title: String,
            val court: String,
            val capacity: String,
            val opponent: String,
            val status: String,
            val purpose: String,
            val decision: String,
        )

        val caseDefs = listOf(
            CaseDef("مدنية", "دعوى ملكية أرض سكنية", "صنعاء الابتدائية", "مدعي", "صالح علي الشرفي", "منظورة", "سماع أقوال الشهود", "تأجيل لتقديم المستندات"),
            CaseDef("مدنية", "دعوى إخلاء عقار مؤجر", "عدن الابتدائية", "مدعي", "شركة الخليج العقارية", "منظورة", "تقديم عقد الإيجار", "تأجيل للرد على الدعوى"),
            CaseDef("مدنية", "دعوى صحة ونفاذ عقد بيع", "تعز الابتدائية", "مدعي", "عبدالرحمن الآنسي", "مؤجلة", "معاينة العقار محل النزاع", "ندب خبير معاينة"),
            CaseDef("مدنية", "دعوى تعويض عن أضرار", "إب الابتدائية", "مدعى عليه", "مؤسسة الوفاء للتوريدات", "محكوم فيها", "تقديم البينات والمستندات", "حجز الدعوى للحكم"),

            CaseDef("تجارية", "مطالبة مالية بعقد مقاولة", "التجارية بالأمانة", "مدعي", "شركة الإعمار للمقاولات", "منظورة", "مناقشة تقرير الخبير المحاسبي", "إلزام الطرفين بتقديم الحسابات"),
            CaseDef("تجارية", "دعوى تحصيل ديون تجارية", "التجارية - عدن", "مدعي", "مؤسسة البركة التجاريه", "محجوزة", "المرافعة الختامية", "حجز الدعوى للحكم"),
            CaseDef("تجارية", "دعوى مطالبة بقيمة شيكات", "التجارية - تعز", "مدعى عليه", "حسان قاسم الحداد", "تنفيذ", "استلام أصل الشيكات", "إحالة الملف للتنفيذ"),

            CaseDef("أحوال شخصية", "دعوى نفقة زوجية وأولاد", "صنعاء للأحوال الشخصية", "مدعي", "ياسر محمد العمراني", "منظورة", "محاولة الصلح بين الطرفين", "عرض الصلح وتأجيل للجلسة القادمة"),
            CaseDef("أحوال شخصية", "دعوى قسمة تركة وميراث", "ذمار للأحوال الشخصية", "مدعي", "ورثة المرحوم عبدالله الجرموزي", "مؤجلة", "حصر الورثة والتركة", "إحالة النزاع لقاسم التركة"),
            CaseDef("أحوال شخصية", "دعوى حضانة ورؤية", "عدن للأحوال الشخصية", "مدعي", "وفاء إبراهيم السامعي", "محكوم فيها", "سماع شهود الحضانة", "حجز الدعوى للحكم"),

            CaseDef("جنائية", "قضية احتيال ونصب تجاري", "جنايات صنعاء", "مجني عليه", "طارق زبارة", "منظورة", "سماع أقوال المتهم", "تأجيل لإحضار المتهم"),
            CaseDef("جنائية", "قضية شيك بدون رصيد", "جنايات عدن", "مجني عليه", "فؤاد بن يحيى", "منظورة", "مناقشة تقرير الأدلة الجنائية", "تمكين الدفاع من الاطلاع والرد"),
            CaseDef("جنائية", "قضية إتلاف ممتلكات عامة", "جنايات تعز", "متهم", "النيابة العامة", "مؤجلة", "سماع شاهدي الإثبات", "تأجيل لورود التقرير"),
            CaseDef("جنائية", "قضية اعتداء وإيذاء عمدي", "جنايات إب", "متهم", "النيابة العامة", "محكوم فيها", "سماع مرافعة النيابة والدفاع", "حجز القضية للنطق بالحكم"),

            CaseDef("عمالية", "دعوى فصل تعسفي من العمل", "العمل - صنعاء", "مدعي", "شركة سبأ للخدمات", "منظورة", "تقديم عقد العمل وكشوف الراتب", "عرض التسوية الودية"),
            CaseDef("عمالية", "مطالبة بمستحقات نهاية الخدمة", "العمل - عدن", "مدعي", "مؤسسة الأمل للتجارة", "محكوم فيها", "ندب خبير لحساب المستحقات", "حجز الدعوى للحكم"),
            CaseDef("عمالية", "مطالبة برواتب وتأطير وظيفي", "العمل - تعز", "مدعى عليه", "عادل مروان المخلافي", "تنفيذ", "فحص كشوف الحضور والغياب", "إصدار أمر التنفيذ"),

            CaseDef("إدارية", "طعن في قرار إداري بإنهاء خدمة", "الإدارية - صنعاء", "مدعي", "وزارة الخدمة المدنية", "منظورة", "تقديم مذكرة الطعن التفصيلية", "إلزام الجهة الإدارية بتقديم الملف"),
            CaseDef("إدارية", "دعوى إلغاء قرار مصادرة عقار", "الإدارية - عدن", "مدعي", "الهيئة العامة للأراضي", "محجوزة", "فحص مشروعية القرار الإداري", "حجز الطعن للحكم"),
            CaseDef("إدارية", "مطالبة بتسوية وضع وظيفي وترقية", "الإدارية - تعز", "مدعي", "السلطة المحلية بالمحافظة", "تنفيذ", "مراجعة رد الجهة الإدارية", "إحالة القرار للتنفيذ الجبري"),
        )

        val judges = listOf("أحمد محمد المطري", "عبدالله صالح", "يوسف أحمد", "سالم عوض باوزير", "فيصل عمر بن يحيى", "عبدالرحمن الآنسي")
        val hijriYears = listOf("1445", "1446", "1447")

        var sessionsTotal = 0
        var judgmentsTotal = 0
        var executionsTotal = 0

        data class CreatedCase(
            val id: Long,
            val caseNumber: String,
            val caseYear: String,
            val title: String,
            val type: String,
            val status: String,
            val createdAt: Long,
            val clientId: Long,
        )

        val createdCases = mutableListOf<CreatedCase>()

        caseDefs.forEachIndexed { index, cd ->
            val caseNum = (101 + index).toString()
            val year = pick(hijriYears)
            val cId = clientIds[index % clientIds.size]
            val createdAt = now - (30 + index * 10) * day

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
                    fees = (50000 + index * 5000).toDouble(),
                    paid = if (cd.status in listOf("محكوم فيها", "تنفيذ")) (30000 + index * 3000).toDouble() else (10000 + index * 2000).toDouble(),
                    description = "${cd.title} - قضية تجريبية رقم ${index + 1}",
                    createdAt = createdAt,
                )
            )

            createdCases.add(CreatedCase(id, caseNum, year, cd.title, cd.type, cd.status, createdAt, cId))

            // جلسات لكل قضية
            val prevDate = createdAt + 10 * day
            repo.sessionDao.insert(
                Session(
                    caseId = id,
                    date = prevDate,
                    court = cd.court,
                    judgeName = pick(judges),
                    purpose = cd.purpose,
                    decision = cd.decision,
                    nextDate = if (cd.status == "منظورة") now + (2 + index % 10) * day else 0L,
                    done = cd.status != "منظورة",
                )
            )
            sessionsTotal++

            if (cd.status == "منظورة") {
                repo.sessionDao.insert(
                    Session(
                        caseId = id,
                        date = now + (2 + index % 10) * day,
                        court = cd.court,
                        judgeName = pick(judges),
                        purpose = "متابعة " + cd.purpose,
                        decision = "",
                        nextDate = now + (15 + index % 10) * day,
                        done = false,
                    )
                )
                sessionsTotal++
            }

            // أحكام للقضايا المحكوم فيها والتنفيذ
            if (cd.status == "محكوم فيها" || cd.status == "تنفيذ") {
                val jDate = createdAt + 25 * day
                repo.judgmentDao.insert(
                    Judgment(
                        caseId = id,
                        judgmentNumber = (200 + index).toString(),
                        judgmentYear = year,
                        date = jDate,
                        court = cd.court,
                        judgeName = pick(judges),
                        summary = "الحكم بثبوت الحق المدعى به والتزام الخصم بالواجبات الشرعية والقانونية ومصاريف التقاضي.",
                        inFavor = true,
                        appealable = cd.status == "محكوم فيها",
                        appealDeadline = if (cd.status == "محكوم فيها") now + (10 + index) * day else 0L,
                    )
                )
                judgmentsTotal++
            }

            // إجراءات تنفيذ للقضايا التنفيذية
            if (cd.status == "تنفيذ") {
                repo.executionDao.insert(
                    Execution(
                        caseId = id,
                        fileNumber = (50 + index).toString(),
                        fileYear = year,
                        date = createdAt + 28 * day,
                        amount = (50000 + index * 5000).toDouble(),
                        collected = (20000 + index * 2000).toDouble(),
                        status = "قيد التنفيذ",
                    )
                )
                executionsTotal++
            }
        }

        // ===== 3. توليد 20 تنبيهًا (قادمة وسابقة ومنجزة، قبل وبعد تاريخ إضافة القضية، مواعيد قريبة وبعيدة) =====
        val alertTemplates = listOf(
            Triple("جلسة قادمة هامة", "تحضير المذكرات والأدلة القانونية", "جلسة"),
            Triple("م موعد مراجعة المحكمة", "استلام صورة منطوق الحكم من قلم الكتاب", "موعد"),
            Triple("متابعة ملف التنفيذ", "الاستعلام عن تسليم أمر التنفيذ للخصم", "تنفيذ"),
            Triple("اجتماع مع الموكل", "مناقشة دفوع الخصم وتقديم البيّنات الإضافية", "موعد"),
            Triple("ميعاد طعن بالاستئناف", "تجهيز صحيفة الاستئناف قبل فوات الميعاد", "حكم"),
            Triple("سداد رسوم قضائية", "توريد رسوم إعادة القيد بقلم التوريدات", "عام"),
            Triple("استلام تقرير الخبير", "الاطلاع على التقرير المحاسبي وإعداد الملاحظات", "جلسة"),
            Triple("تجديد وكالة", "تحديث وكالة الموكل المعتمدة", "عام"),
        )

        repeat(20) { i ->
            val (title, desc, type) = alertTemplates[i % alertTemplates.size]
            val linkedCase = createdCases[i % createdCases.size]

            // التنوع المطلوبة:
            // 8 تنبيهات قادمة (future, done=false)
            // 6 تنبيهات سابقة غير منجزة (past, done=false)
            // 6 تنبيهات منجزة (done=true)
            val isDone = i in 14..19
            val isFuture = i in 0..7
            val isPastUncompleted = i in 8..13

            // مواعيد قريبة وبعيدة من الآن
            // مواعيد قبل وبعد تاريخ إضافة القضية (createdAt)
            val offsetDays = when {
                isFuture && i % 2 == 0 -> (1..3).random(rnd) // قريبة قادمة (1 إلى 3 أيام)
                isFuture -> (14..35).random(rnd) // بعيدة قادمة (14 إلى 35 يوم)
                isPastUncompleted && i % 2 == 0 -> -(1..3).random(rnd) // قريبة سابقة (-1 إلى -3 أيام)
                isPastUncompleted -> -(15..40).random(rnd) // بعيدة سابقة (-15 إلى -40 يوم)
                i % 2 == 0 -> -(2..5).random(rnd) // منجزة قريبة
                else -> -(10..30).random(rnd) // منجزة بعيدة
            }

            // خلط التواريخ لتكون بعضها قبل تاريخ إضافة القضية وبعضها بعده
            val alertDate = if (i % 3 == 0) {
                // قبل تاريخ إضافة القضية بـ 2 إلى 5 أيام
                linkedCase.createdAt - (2..5).random(rnd) * day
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

        // ===== 4. توليد 10 أعمال إدارية (منجزة وغير منجزة) =====
        val adminTasksList = listOf(
            Triple("مراجعة وزارة العدل", "تسليم وثائق تحديث البيانات لعام 2026", "مراجعة"),
            Triple("تجديد ترخيص المكتب", "سداد الرسوم وتحديث ترخيص مزاولة المهنة", "تسليم"),
            Triple("سداد اشتراك النقابة", "سداد الاشتراكات السنوية لنقابة المحامين", "تسليم"),
            Triple("فهرسة أرشيف الملفات", "أرشفة ملفات القضايا المنتهية إلكترونيًا وورقيًا", "أخرى"),
            Triple("متابعة إعلان قضية", "التأكد من تسليم الإعلان القضائي للخصم عبر المحضر", "متابعة"),
            Triple("شراء أدوات مكتبية", "توفير ملفات حوافظ وأوراق طباعة للمكتب", "أخرى"),
            Triple("تحديث سجل الموكلين", "تحديث هواتف وعناوين الموكلين في النظام", "مراجعة"),
            Triple("مراجعة الحسابات الشهرية", "مطابقة الأتعاب والمتحصلات للشهر الحالي", "مراجعة"),
            Triple("إعداد تقرير القضايا", "تصدير تقرير القضايا المنظورة ومتابعتها", "متابعة"),
            Triple("صيانة أجهزة المكتب", "فحص أجهزة الحاسوب والطابعات في المكتب", "أخرى"),
        )

        val priorities = listOf("عالية", "متوسطة", "منخفضة")

        repeat(10) { i ->
            val (title, desc, cat) = adminTasksList[i]
            // 4 أعمال إدارية منجزة، و 6 غير منجزة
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

        LawyerSettings.setDemoLoaded(context, true)

        return "تم تحميل البيانات التجريبية بنجاح: ${10.toString().toArabicNumerals()} موكلين، ${20.toString().toArabicNumerals()} قضية، ${20.toString().toArabicNumerals()} تنبيهًا، و${10.toString().toArabicNumerals()} أعمال إدارية"
    }
}