/**
 * OnlineExporter - تصدير بيانات الخدمات الأونلاين إلى PDF
 *
 * يعيد استخدام مولّد PDF نفسه المستخدم في تقارير القضايا (Exporter.buildPdf)
 * بحيث تخرج الملفات بنفس الهوية البصرية للمكتب: الترويسة، الشعار، خط Amiri،
 * والألوان الرسمية — بدل بناء مولّد منفصل.
 */
package com.josephlawyer.app.online

import android.content.Context
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.SavedCassation
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.AdenCassationIssue
import com.josephlawyer.app.online.data.CassationDetail
import com.josephlawyer.app.online.data.LawyerRecord
import java.io.File
import com.josephlawyer.app.core.util.Exporter
import com.josephlawyer.app.online.data.SavedNotice

object OnlineExporter {

    /** تنظيف النص ليصلح اسمًا لملف على نظام الملفات */
    private fun safeName(raw: String, fallback: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "")
            .replace(Regex("\\s+"), "_")
            .take(60)
        return cleaned.ifBlank { fallback }
    }

    // ==================== دليل المحامين ====================

    /** بناء أقسام تقرير المحامي (تُستخدم للتصدير والنسخ معًا) */
    private fun lawyerSections(
        name: String,
        registryNo: String,
        degree: String,
        branch: String,
        phones: List<Pair<String, String>>,
        address: String,
        emails: List<String>,
        note: String,
    ): List<Pair<String, List<String>>> {
        val sections = mutableListOf<Pair<String, List<String>>>()

        sections.add(
            "بيانات المحامي" to listOfNotNull(
                "الاسم: ${name.ifBlank { "—" }}",
                "رقم القيد: ${registryNo.ifBlank { "—" }}",
                "الدرجة: ${degree.ifBlank { "—" }}",
                "الفرع: ${branch.ifBlank { "—" }}",
            ),
        )

        if (phones.isNotEmpty()) {
            sections.add("أرقام التواصل" to phones.map { "${it.first}: ${it.second}" })
        }

        val contact = mutableListOf<String>()
        if (address.isNotBlank()) contact.add("العنوان: $address")
        emails.forEach { contact.add("البريد الإلكتروني: $it") }
        if (contact.isNotEmpty()) sections.add("العنوان والبريد" to contact)

        if (note.isNotBlank()) sections.add("ملاحظات" to listOf(note))

        sections.add(
            "المصدر" to listOf(
                "نقابة المحامين اليمنيين — دليل المحامين",
                "sanaaba.org",
                "البيانات كما وردت في سجل النقابة وقت الاطلاع.",
            ),
        )
        return sections
    }

    /** تصدير ملف محامٍ من نتائج البحث المباشر إلى PDF */
    fun buildLawyerPdf(
        context: Context,
        lawyer: LawyerRecord,
        note: String = "",
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = lawyerSections(
            name = lawyer.name,
            registryNo = lawyer.registryNo,
            degree = lawyer.degree,
            branch = lawyer.branch,
            phones = lawyer.phones,
            address = lawyer.address,
            emails = lawyer.emails,
            note = note,
        )
        val fileName = "محامي_" + safeName(lawyer.name, lawyer.registryNo.ifBlank { "سجل" })
        return Exporter.buildPdf(
            context = context,
            fileName = "$fileName.pdf",
            title = "بيانات محامٍ — دليل النقابة",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** تصدير ملف محامٍ محفوظ محليًا إلى PDF */
    fun buildSavedLawyerPdf(
        context: Context,
        lawyer: SavedLawyer,
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val phones = listOf(
            "موبايل" to lawyer.mobile,
            "موبايل 2" to lawyer.mobile2,
            "يو" to lawyer.yo,
            "سبأفون" to lawyer.sabafon,
            "واي" to lawyer.why,
            "المكتب" to lawyer.office,
            "المنزل" to lawyer.home,
            "فاكس" to lawyer.fax,
        ).filter { it.second.isNotBlank() }

        val emails = lawyer.email.split('-', ',', ' ', ';')
            .map { it.trim() }.filter { it.contains('@') && it.length > 4 }

        val sections = lawyerSections(
            name = lawyer.name,
            registryNo = lawyer.registryNo,
            degree = lawyer.degree,
            branch = lawyer.branch,
            phones = phones,
            address = lawyer.address,
            emails = emails,
            note = lawyer.note,
        )
        val fileName = "محامي_" + safeName(lawyer.name, lawyer.registryNo.ifBlank { "سجل" })
        return Exporter.buildPdf(
            context = context,
            fileName = "$fileName.pdf",
            title = "بيانات محامٍ — دليل النقابة",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** نص جاهز لنسخ بيانات المحامي إلى الحافظة */
    fun lawyerClipboardText(lawyer: LawyerRecord, note: String = ""): String = buildString {
        appendLine("بيانات المحامي — دليل نقابة المحامين اليمنيين")
        appendLine("————————————————")
        appendLine("الاسم: ${lawyer.name.ifBlank { "—" }}")
        appendLine("رقم القيد: ${lawyer.registryNo.ifBlank { "—" }}")
        appendLine("الدرجة: ${lawyer.degree.ifBlank { "—" }}")
        appendLine("الفرع: ${lawyer.branch.ifBlank { "—" }}")
        if (lawyer.phones.isNotEmpty()) {
            appendLine("————————————————")
            lawyer.phones.forEach { appendLine("${it.first}: ${it.second}") }
        }
        if (lawyer.address.isNotBlank() || lawyer.emails.isNotEmpty()) {
            appendLine("————————————————")
            if (lawyer.address.isNotBlank()) appendLine("العنوان: ${lawyer.address}")
            lawyer.emails.forEach { appendLine("البريد: $it") }
        }
        if (note.isNotBlank()) {
            appendLine("————————————————")
            appendLine("ملاحظات: $note")
        }
        append("المصدر: sanaaba.org")
    }

    /**
     * تصدير قائمة المحامين المحفوظين كاملة إلى ملف PDF واحد —
     * قسم لكل محامٍ يتضمن بياناته وأرقامه وملاحظاته.
     */
    fun buildSavedLawyersListPdf(
        context: Context,
        lawyers: List<SavedLawyer>,
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = lawyers.map { l ->
            val phones = listOf(
                "موبايل" to l.mobile,
                "موبايل 2" to l.mobile2,
                "يو" to l.yo,
                "سبأفون" to l.sabafon,
                "واي" to l.why,
                "المكتب" to l.office,
                "المنزل" to l.home,
                "فاكس" to l.fax,
            ).filter { it.second.isNotBlank() }
            val emails = l.email.split('-', ',', ' ', ';')
                .map { it.trim() }.filter { it.contains('@') && it.length > 4 }

            l.name.ifBlank { "محامٍ بدون اسم" } to listOfNotNull(
                "رقم القيد: ${l.registryNo.ifBlank { "—" }}",
                "الدرجة: ${l.degree.ifBlank { "—" }}",
                "الفرع: ${l.branch.ifBlank { "—" }}",
                *phones.map { "${it.first}: ${it.second}" }.toTypedArray(),
                if (l.address.isNotBlank()) "العنوان: ${l.address}" else null,
                *emails.map { "البريد الإلكتروني: $it" }.toTypedArray(),
                if (l.note.isNotBlank()) "ملاحظات: ${l.note}" else null,
            )
        } + listOf(
            "المصدر" to listOf(
                "نقابة المحامين اليمنيين — دليل المحامين",
                "sanaaba.org",
                "عدد المحامين المحفوظين: ${lawyers.size}",
            ),
        )
        return Exporter.buildPdf(
            context = context,
            fileName = "المحامون_المحفوظون.pdf",
            title = "المحامون المحفوظون — دليل النقابة",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** نص جاهز لنسخ بيانات محامٍ محفوظ */
    fun savedLawyerClipboardText(l: SavedLawyer): String = lawyerClipboardText(
        LawyerRecord(
            registryNo = l.registryNo, name = l.name, degree = l.degree, branch = l.branch,
            mobile = l.mobile, mobile2 = l.mobile2, yo = l.yo, sabafon = l.sabafon,
            why = l.why, office = l.office, home = l.home, fax = l.fax,
            address = l.address, email = l.email,
        ),
        note = l.note,
    )

    // ==================== دليل النقض ====================

    private fun cassationSections(
        appellant: String,
        respondent: String,
        caseType: String,
        receivedDate: String,
        smsCode: String,
        status: String,
        statusLabel: String,
        note: String,
    ): List<Pair<String, List<String>>> {
        val sections = mutableListOf<Pair<String, List<String>>>()

        sections.add(
            "أطراف القضية" to listOf(
                "الطاعن / الملتمس: ${appellant.ifBlank { "—" }}",
                "المطعون / الملتمس ضده: ${respondent.ifBlank { "—" }}",
            ),
        )

        sections.add(
            "بيانات القيد" to listOf(
                "نوع القضية: ${caseType.ifBlank { "—" }}",
                "تاريخ الاستلام: ${receivedDate.ifBlank { "—" }}",
                "الرقم الخاص بخدمة SMS: ${smsCode.ifBlank { "—" }}",
            ),
        )

        sections.add(
            "حالة القضية" to listOfNotNull(
                "الحالة: $statusLabel",
                status.takeIf { it.isNotBlank() }?.let { "تاريخ الإرسال: $it" },
            ),
        )

        if (note.isNotBlank()) sections.add("ملاحظات" to listOf(note))

        sections.add(
            "المصدر" to listOf(
                "المحكمة العليا اليمنية — البحث عن القضايا",
                "ysc.org.ye",
                "البيانات كما وردت في سجل المحكمة وقت الاطلاع.",
            ),
        )
        return sections
    }

    /** تصدير تفاصيل قضية نقض من نتائج البحث المباشر إلى PDF */
    fun buildCassationPdf(
        context: Context,
        detail: CassationDetail,
        note: String = "",
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = cassationSections(
            appellant = detail.appellant,
            respondent = detail.respondent,
            caseType = detail.caseType,
            receivedDate = detail.receivedDate,
            smsCode = detail.smsCode,
            status = detail.status,
            statusLabel = detail.statusLabel,
            note = note,
        )
        val fileName = "نقض_" + safeName(detail.smsCode, "قضية") +
            "_" + safeName(detail.appellant, "طاعن")
        return Exporter.buildPdf(
            context = context,
            fileName = "$fileName.pdf",
            title = "قضية نقض — المحكمة العليا",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** تصدير قضية نقض محفوظة محليًا إلى PDF */
    fun buildSavedCassationPdf(
        context: Context,
        c: SavedCassation,
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = cassationSections(
            appellant = c.appellant,
            respondent = c.respondent,
            caseType = c.caseType,
            receivedDate = c.receivedDate,
            smsCode = c.smsCode,
            status = c.status,
            statusLabel = c.statusLabel,
            note = c.note,
        )
        val fileName = "نقض_" + safeName(c.smsCode, "قضية") + "_" + safeName(c.appellant, "طاعن")
        return Exporter.buildPdf(
            context = context,
            fileName = "$fileName.pdf",
            title = "قضية نقض — المحكمة العليا",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** نص جاهز لنسخ بيانات قضية النقض */
    fun cassationClipboardText(d: CassationDetail, note: String = ""): String = buildString {
        appendLine("قضية نقض — المحكمة العليا اليمنية")
        appendLine("————————————————")
        appendLine("الطاعن / الملتمس: ${d.appellant.ifBlank { "—" }}")
        appendLine("المطعون ضده: ${d.respondent.ifBlank { "—" }}")
        appendLine("————————————————")
        appendLine("نوع القضية: ${d.caseType.ifBlank { "—" }}")
        appendLine("تاريخ الاستلام: ${d.receivedDate.ifBlank { "—" }}")
        appendLine("رقم خدمة SMS: ${d.smsCode.ifBlank { "—" }}")
        appendLine("الحالة: ${d.statusLabel}")
        if (d.status.isNotBlank()) appendLine("تاريخ الإرسال: ${d.status}")
        if (note.isNotBlank()) {
            appendLine("————————————————")
            appendLine("ملاحظات: $note")
        }
        append("المصدر: ysc.org.ye")
    }

    /**
     * تصدير قائمة قضايا النقض المحفوظة كاملة إلى ملف PDF واحد —
     * قسم لكل قضية يتضمن أطرافها وبيانات قيدها وحالتها وملاحظاتها.
     */
    fun buildSavedCassationsListPdf(
        context: Context,
        cassations: List<SavedCassation>,
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = cassations.map { c ->
            val heading = c.appellant.ifBlank { "قضية ${c.smsCode}" }
            heading to listOfNotNull(
                "الطاعن / الملتمس: ${c.appellant.ifBlank { "—" }}",
                "المطعون / الملتمس ضده: ${c.respondent.ifBlank { "—" }}",
                "نوع القضية: ${c.caseType.ifBlank { "—" }}",
                "تاريخ الاستلام: ${c.receivedDate.ifBlank { "—" }}",
                "الرقم الخاص بخدمة SMS: ${c.smsCode.ifBlank { "—" }}",
                "الحالة: ${c.statusLabel}",
                c.status.takeIf { it.isNotBlank() }?.let { "تاريخ الإرسال: $it" },
                if (c.note.isNotBlank()) "ملاحظات: ${c.note}" else null,
            )
        } + listOf(
            "المصدر" to listOf(
                "المحكمة العليا اليمنية — البحث عن القضايا",
                "ysc.org.ye",
                "عدد القضايا المحفوظة: ${cassations.size}",
            ),
        )
        return Exporter.buildPdf(
            context = context,
            fileName = "قضايا_النقض_المحفوظة.pdf",
            title = "قضايا النقض المحفوظة — المحكمة العليا",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** نص جاهز لنسخ قضية نقض محفوظة */
    fun savedCassationClipboardText(c: SavedCassation): String = cassationClipboardText(
        CassationDetail(
            appellant = c.appellant, respondent = c.respondent, caseType = c.caseType,
            receivedDate = c.receivedDate, smsCode = c.smsCode, status = c.status,
        ),
        note = c.note,
    )

    // ==================== دليل النقض - عدن ====================

    private fun adenCassationSections(
        issueNumber: String,
        issueType: String,
        appellantName: String,
        againstAppellantName: String,
        arrivalDateM: String,
        arrivalSide: String,
        releaseDateM: String,
        sentTo: String,
        statusLabel: String,
        status: String,
        note: String,
    ): List<Pair<String, List<String>>> {
        val sections = mutableListOf<Pair<String, List<String>>>()

        sections.add(
            "أطراف القضية" to listOf(
                "الطاعن: ${appellantName.ifBlank { "—" }}",
                "المطعون ضده: ${againstAppellantName.ifBlank { "—" }}",
            ),
        )

        sections.add(
            "بيانات القيد" to listOf(
                "رقم القضية: ${issueNumber.ifBlank { "—" }}",
                "نوع القضية: ${issueType.ifBlank { "—" }}",
                "تاريخ الورود: ${arrivalDateM.ifBlank { "—" }}",
                "جهة الورود: ${arrivalSide.ifBlank { "—" }}",
            ),
        )

        sections.add(
            "حالة القضية" to listOfNotNull(
                "الحالة: $statusLabel",
                status.takeIf { it.isNotBlank() }?.let { "التفاصيل: $it" },
                releaseDateM.takeIf { it.isNotBlank() }?.let { "تاريخ الإصدار: $it" },
                sentTo.takeIf { it.isNotBlank() }?.let { "أُرسلت إلى: $it" },
            ),
        )

        if (note.isNotBlank()) sections.add("ملاحظات" to listOf(note))

        sections.add(
            "المصدر" to listOf(
                "المحكمة العليا — عدن",
                "sc-yemen.com/query",
                "البيانات كما وردت في سجل المحكمة وقت الاطلاع.",
            ),
        )
        return sections
    }

    fun buildAdenCassationPdf(
        context: Context,
        issue: AdenCassationIssue,
        note: String = "",
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = adenCassationSections(
            issueNumber = issue.issueNumber,
            issueType = issue.issueType,
            appellantName = issue.appellantName,
            againstAppellantName = issue.againstAppellantName,
            arrivalDateM = issue.arrivalDateM,
            arrivalSide = issue.arrivalSide,
            releaseDateM = issue.releaseDateM,
            sentTo = issue.sentTo,
            statusLabel = issue.statusLabel,
            status = issue.status,
            note = note,
        )
        val fileName = "نقض_عدن_" + safeName(issue.issueNumber, "قضية") +
            "_" + safeName(issue.appellantName, "طاعن")
        return Exporter.buildPdf(
            context = context,
            fileName = "$fileName.pdf",
            title = "قضية نقض — المحكمة العليا (عدن)",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    fun buildSavedAdenCassationPdf(
        context: Context,
        c: SavedAdenCassation,
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = adenCassationSections(
            issueNumber = c.issueNumber,
            issueType = c.issueType,
            appellantName = c.appellantName,
            againstAppellantName = c.againstAppellantName,
            arrivalDateM = c.arrivalDateM,
            arrivalSide = c.arrivalSide,
            releaseDateM = c.releaseDateM,
            sentTo = c.sentTo,
            statusLabel = c.statusLabel,
            status = c.status,
            note = c.note,
        )
        val fileName = "نقض_عدن_" + safeName(c.issueNumber, "قضية") +
            "_" + safeName(c.appellantName, "طاعن")
        return Exporter.buildPdf(
            context = context,
            fileName = "$fileName.pdf",
            title = "قضية نقض — المحكمة العليا (عدن)",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    fun buildSavedAdenCassationsListPdf(
        context: Context,
        cassations: List<SavedAdenCassation>,
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = cassations.map { c ->
            val heading = c.appellantName.ifBlank { "قضية ${c.issueNumber.ifBlank { c.remoteId.toString() }}" }
            heading to listOfNotNull(
                "الطاعن: ${c.appellantName.ifBlank { "—" }}",
                "المطعون ضده: ${c.againstAppellantName.ifBlank { "—" }}",
                "رقم القضية: ${c.issueNumber.ifBlank { "—" }}",
                "نوع القضية: ${c.issueType.ifBlank { "—" }}",
                "تاريخ الورود: ${c.arrivalDateM.ifBlank { "—" }}",
                "جهة الورود: ${c.arrivalSide.ifBlank { "—" }}",
                "الحالة: ${c.statusLabel}",
                c.releaseDateM.takeIf { it.isNotBlank() }?.let { "تاريخ الإصدار: $it" },
                c.sentTo.takeIf { it.isNotBlank() }?.let { "أُرسلت إلى: $it" },
                if (c.note.isNotBlank()) "ملاحظات: ${c.note}" else null,
            )
        } + listOf(
            "المصدر" to listOf(
                "المحكمة العليا — عدن",
                "sc-yemen.com/query",
                "عدد القضايا المحفوظة: ${cassations.size}",
            ),
        )
        return Exporter.buildPdf(
            context = context,
            fileName = "قضايا_النقض_عدن_المحفوظة.pdf",
            title = "قضايا النقض المحفوظة — المحكمة العليا (عدن)",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    fun adenCassationClipboardText(issue: AdenCassationIssue, note: String = ""): String = buildString {
        appendLine("قضية نقض — المحكمة العليا (عدن)")
        appendLine("————————————————")
        appendLine("الطاعن: ${issue.appellantName.ifBlank { "—" }}")
        appendLine("المطعون ضده: ${issue.againstAppellantName.ifBlank { "—" }}")
        appendLine("————————————————")
        appendLine("رقم القضية: ${issue.issueNumber.ifBlank { "—" }}")
        appendLine("نوع القضية: ${issue.issueType.ifBlank { "—" }}")
        appendLine("تاريخ الورود: ${issue.arrivalDateM.ifBlank { "—" }}")
        appendLine("جهة الورود: ${issue.arrivalSide.ifBlank { "—" }}")
        appendLine("الحالة: ${issue.statusLabel}")
        if (issue.releaseDateM.isNotBlank()) appendLine("تاريخ الإصدار: ${issue.releaseDateM}")
        if (issue.sentTo.isNotBlank()) appendLine("أُرسلت إلى: ${issue.sentTo}")
        if (note.isNotBlank()) {
            appendLine("————————————————")
            appendLine("ملاحظات: $note")
        }
        append("المصدر: sc-yemen.com/query")
    }

    fun savedAdenCassationClipboardText(c: SavedAdenCassation): String = adenCassationClipboardText(
        AdenCassationIssue(
            id = c.remoteId,
            issueNumber = c.issueNumber,
            issueType = c.issueType,
            arrivalDateM = c.arrivalDateM,
            arrivalDateH = c.arrivalDateH,
            arrivalSide = c.arrivalSide,
            appellantName = c.appellantName,
            againstAppellantName = c.againstAppellantName,
            releaseDateM = c.releaseDateM,
            releaseDateH = c.releaseDateH,
            sentTo = c.sentTo,
        ),
        note = c.note,
    )

    // ==================== دليل البلاغات الواردة ====================

    private fun noticeSections(
        reportNo: String,
        decisionNo: String,
        name: String,
        date: String,
        decision: String,
        note: String = "",
    ): List<Pair<String, List<String>>> {
        val sections = mutableListOf<Pair<String, List<String>>>()

        sections.add(
            "بيانات البلاغ الوارد" to listOfNotNull(
                "رقم البلاغ: ${reportNo.ifBlank { "—" }}",
                "رقم القرار: ${decisionNo.ifBlank { "—" }}",
                "الاسم: ${name.ifBlank { "—" }}",
                "التاريخ: ${date.ifBlank { "—" }}",
            ),
        )

        sections.add(
            "قرار اللجنة" to listOf(
                "القرار: ${decision.ifBlank { "—" }}",
            ),
        )

        if (note.isNotBlank()) {
            sections.add("ملاحظات" to listOf(note))
        }

        sections.add(
            "المصدر" to listOf(
                "نقابة المحامين اليمنيين — دليل البلاغات الواردة",
                "sanaaba.org",
                "البيانات كما وردت في موقع النقابة وقت الاطلاع.",
            ),
        )
        return sections
    }

    /** تصدير بلاغ وارد من نتائج البحث المباشر إلى PDF */
    fun buildNoticePdf(
        context: Context,
        notice: com.josephlawyer.app.online.data.NoticeRecord,
        note: String = "",
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = noticeSections(
            reportNo = notice.reportNo,
            decisionNo = notice.decisionNo,
            name = notice.name,
            date = notice.date,
            decision = notice.decision,
            note = note,
        )
        val fileName = "بلاغ_" + safeName(notice.reportNo, "سجل") + "_" + safeName(notice.name, "شخص")
        return Exporter.buildPdf(
            context = context,
            fileName = "$fileName.pdf",
            title = "بيانات بلاغ وارد — نقابة المحامين",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** تصدير بلاغ وارد محفوظ محليًا إلى PDF */
    fun buildSavedNoticePdf(
        context: Context,
        n: com.josephlawyer.app.online.data.SavedNotice,
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = noticeSections(
            reportNo = n.reportNo,
            decisionNo = n.decisionNo,
            name = n.name,
            date = n.date,
            decision = n.decision,
            note = n.note,
        )
        val fileName = "بلاغ_" + safeName(n.reportNo, "سجل") + "_" + safeName(n.name, "شخص")
        return Exporter.buildPdf(
            context = context,
            fileName = "$fileName.pdf",
            title = "بيانات بلاغ وارد — نقابة المحامين",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** نص جاهز لنسخ بيانات البلاغ الوارد */
    fun noticeClipboardText(n: com.josephlawyer.app.online.data.NoticeRecord, note: String = ""): String = buildString {
        appendLine("بلاغ وارد — نقابة المحامين اليمنيين")
        appendLine("————————————————")
        appendLine("رقم البلاغ: ${n.reportNo.ifBlank { "—" }}")
        appendLine("رقم القرار: ${n.decisionNo.ifBlank { "—" }}")
        appendLine("الاسم: ${n.name.ifBlank { "—" }}")
        appendLine("التاريخ: ${n.date.ifBlank { "—" }}")
        appendLine("قرار اللجنة: ${n.decision.ifBlank { "—" }}")
        if (note.isNotBlank()) {
            appendLine("————————————————")
            appendLine("ملاحظات: $note")
        }
        append("المصدر: sanaaba.org")
    }

    /**
     * تصدير قائمة البلاغات الواردة المحفوظة كاملة إلى ملف PDF واحد —
     * قسم لكل بلاغ يتضمن بياناته وقرار اللجنة وملاحظاته.
     */
    fun buildSavedNoticesListPdf(
        context: Context,
        notices: List<com.josephlawyer.app.online.data.SavedNotice>,
        officeName: String = "",
        officePhone: String = "",
    ): File {
        val sections = notices.map { n ->
            val heading = n.name.ifBlank { "بلاغ ${n.reportNo}" }
            heading to listOfNotNull(
                "رقم البلاغ: ${n.reportNo.ifBlank { "—" }}",
                "رقم القرار: ${n.decisionNo.ifBlank { "—" }}",
                "التاريخ: ${n.date.ifBlank { "—" }}",
                "القرار: ${n.decision.ifBlank { "—" }}",
                if (n.note.isNotBlank()) "ملاحظات: ${n.note}" else null,
            )
        } + listOf(
            "المصدر" to listOf(
                "نقابة المحامين اليمنيين — دليل البلاغات الواردة",
                "sanaaba.org",
                "عدد البلاغات المحفوظة: ${notices.size}",
            ),
        )
        return Exporter.buildPdf(
            context = context,
            fileName = "البلاغات_المحفوظة.pdf",
            title = "البلاغات الواردة المحفوظة — نقابة المحامين",
            sections = sections,
            lawyerName = officeName,
            lawyerPhone = officePhone,
        )
    }

    /** نص جاهز لنسخ بيانات البلاغ الوارد المحفوظ */
    fun savedNoticeClipboardText(n: com.josephlawyer.app.online.data.SavedNotice): String =
        noticeClipboardText(
            n = com.josephlawyer.app.online.data.NoticeRecord(
                reportNo = n.reportNo,
                decisionNo = n.decisionNo,
                name = n.name,
                date = n.date,
                decision = n.decision,
            ),
            note = n.note,
        )

}
