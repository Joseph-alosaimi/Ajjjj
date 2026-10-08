/**
 * OnlineRepository - طبقة الوصول للخدمات الأونلاين
 *
 * تقوم بجلب وتحليل صفحات الموقعين الرسميين وتحويلها إلى نماذج بيانات
 * تُعرض داخل التطبيق بواجهة عربية أصلية (بدل فتح الموقع في المتصفح).
 *
 * المصادر:
 * 1. دليل المحامين  — https://sanaaba.org/دليل-المحامين/?codename=اللقب&submit=البحث
 *    يُعيد جدولًا من 14 عمودًا: القيد، الاسم، الدرجة، الفرع، أرقام الهواتف، العنوان، الإيميل.
 *
 * 2. دليل النقض — https://ysc.org.ye/Search_Result.aspx?T1=الاسم&D1=النوع&D2=الفرع&T2=رقم الحكم
 *    يُعيد GridView من 4 أعمدة: الطاعن، المطعون ضده، رقم SMS، رابط التفاصيل.
 *    الترقيم يتم عبر __doPostBack فيُرسل POST مع __VIEWSTATE و__EVENTVALIDATION.
 *    التفاصيل عبر Details.aspx?Sms_c=xxxx وتتضمن حالة القضية.
 */
package com.josephlawyer.app.online.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

object OnlineRepository {

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Mobile Safari/537.36"

    const val BAR_URL = "https://sanaaba.org/%d8%af%d9%84%d9%8a%d9%84-%d8%a7%d9%84%d9%85%d8%ad%d8%a7%d9%85%d9%8a%d9%86/"
    const val NOTICES_URL = "https://sanaaba.org/%d8%a7%d9%84%d8%a8%d9%84%d8%a7%d8%ba%d8%a7%d8%aa-2/"
    const val YSC_SEARCH_URL = "https://ysc.org.ye/Search.aspx"
    private const val YSC_RESULT_URL = "https://ysc.org.ye/Search_Result.aspx"
    private const val YSC_DETAIL_URL = "https://ysc.org.ye/Details.aspx"

    /** صفحة الاستعلام في موقع المحكمة العليا - عدن */
    const val ADEN_SEARCH_URL = "https://sc-yemen.com/query"
    /** واجهة JSON الرسمية لخدمة الاستعلام (عدن) */
    private const val ADEN_API_ISSUES = "https://cp.sc-yemen.com/api/issues"

    private const val TIMEOUT = 30_000

    private val json = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    /** تنفيذ طلب HTTP وإرجاع النص بترميز UTF-8 */
    private fun http(
        url: String,
        postBody: String? = null,
        contentType: String = "application/x-www-form-urlencoded",
        accept: String = "text/html,application/xhtml+xml,*/*",
        extraHeaders: Map<String, String> = emptyMap(),
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT
            readTimeout = TIMEOUT
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", accept)
            setRequestProperty("Accept-Language", "ar,en;q=0.8")
            setRequestProperty("Accept-Encoding", "gzip")
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            if (postBody != null) {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", contentType)
            }
        }
        try {
            if (postBody != null) {
                conn.outputStream.use { it.write(postBody.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val raw = (if (code in 200..399) conn.inputStream else conn.errorStream) ?: return ""
            val stream = if (conn.contentEncoding?.contains("gzip", true) == true) {
                GZIPInputStream(raw)
            } else {
                BufferedInputStream(raw)
            }
            val bytes = ByteArrayOutputStream().use { out ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = stream.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
            stream.close()
            if (code !in 200..299) error("تعذر الاتصال بالخادم (رمز $code)")
            return String(bytes, Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }

    /** تحويل استثناء الشبكة إلى رسالة عربية مفهومة */
    fun errorMessage(e: Throwable): String = when (e) {
        is java.net.UnknownHostException -> "لا يوجد اتصال بالإنترنت"
        is java.net.SocketTimeoutException -> "انتهت مهلة الاتصال — الخادم بطيء، حاول مجددًا"
        is java.net.ConnectException -> "تعذر الوصول إلى الموقع"
        is javax.net.ssl.SSLException -> "فشل الاتصال الآمن بالموقع"
        else -> e.message?.takeIf { it.isNotBlank() } ?: "حدث خطأ غير متوقع"
    }

    // ==================== 1. دليل المحامين (نقابة المحامين اليمنيين) ====================

    /**
     * البحث في دليل المحامين باللقب.
     * الموقع يعرض 20 سجلًا في الصفحة الواحدة عبر المعامل cpage.
     *
     * @param codename لقب المحامي أو جزء من اسمه
     * @param page رقم الصفحة (يبدأ من 1)
     */
    suspend fun searchLawyers(codename: String, page: Int = 1): LawyerPage = withContext(Dispatchers.IO) {
        val url = buildString {
            append(BAR_URL)
            append("?codename=").append(enc(codename))
            append("&submit=").append(enc("البحث"))
            if (page > 1) append("&cpage=").append(page)
        }
        val html = http(url)
        LawyerPage(
            records = parseLawyers(html),
            totalCount = parseLawyerTotal(html),
            loadedPages = page,
            totalPages = parseLawyerTotalPages(html),
            query = codename,
        )
    }

    /** إجمالي عدد النتائج من النص "العدد: N" */
    internal fun parseLawyerTotal(html: String): Int =
        Regex("العدد:\\s*(\\d+)").find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    /** عدد الصفحات من النص "Page X of Y" */
    internal fun parseLawyerTotalPages(html: String): Int =
        Regex("Page\\s+\\d+\\s+of\\s+(\\d+)", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 1

    internal fun parseLawyers(html: String): List<LawyerRecord> {
        // نقتصر على الجزء الذي يلي عنوان الدليل لتجنب جداول القالب الأخرى
        val marker = html.indexOf("دليل المحامين", startIndex = html.indexOf("</form>").coerceAtLeast(0))
        val body = if (marker > 0) html.substring(marker) else html
        return HtmlUtil.tableRows(body)
            .filter { it.size >= 14 }
            .map { c ->
                LawyerRecord(
                    registryNo = c[0], name = c[1], degree = c[2], branch = c[3],
                    mobile = c[4], mobile2 = c[5], yo = c[6], sabafon = c[7], why = c[8],
                    office = c[9], home = c[10], fax = c[11], address = c[12], email = c[13],
                )
            }
            // الموقع يُعيد صفًا فارغًا عند عدم وجود نتائج — نستبعده
            .filter { it.name.isNotBlank() || it.registryNo.isNotBlank() }
    }

    // ==================== 2. دليل البلاغات الواردة (نقابة المحامين اليمنيين) ====================

    /**
     * البحث في دليل البلاغات الواردة باللقب أو الاسم.
     * الموقع يعرض 20 سجلًا في الصفحة الواحدة عبر المعامل cpage، مثل دليل المحامين.
     *
     * @param codename لقب الشاكي/المشكو به أو جزء من اسمه
     * @param page رقم الصفحة (يبدأ من 1)
     */
    suspend fun searchNotices(codename: String, page: Int = 1): NoticePage = withContext(Dispatchers.IO) {
        val url = buildString {
            append(NOTICES_URL)
            append("?codename=").append(enc(codename))
            append("&submit=").append(enc("بحث"))
            if (page > 1) append("&cpage=").append(page)
        }
        val html = http(url)
        val records = parseNotices(html)
        NoticePage(
            records = records,
            totalCount = parseNoticeTotal(html).takeIf { it > 0 } ?: records.size,
            query = codename,
            loadedPages = page,
            totalPages = parseNoticeTotalPages(html),
        )
    }

    /** إجمالي عدد البلاغات من النص "العدد: N" */
    internal fun parseNoticeTotal(html: String): Int =
        Regex("العدد:\\s*(\\d+)").find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    /** عدد صفحات البلاغات من النص "Page X of Y" */
    internal fun parseNoticeTotalPages(html: String): Int =
        Regex("Page\\s+\\d+\\s+of\\s+(\\d+)", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 1

    internal fun parseNotices(html: String): List<NoticeRecord> {
        return HtmlUtil.tableRows(html)
            .filter { it.size >= 5 }
            .filter { it[0] != "رقم البلاغ" }
            .map { c ->
                NoticeRecord(
                    reportNo = c[0],
                    decisionNo = c[1],
                    name = c[2],
                    date = c[3],
                    decision = c[4],
                )
            }
            .filter { it.name.isNotBlank() || it.reportNo.isNotBlank() }
    }

    // ==================== 2. دليل النقض (المحكمة العليا اليمنية) ====================

    /**
     * البحث عن قضية لدى المحكمة العليا باسم أحد الأطراف.
     * @param query اسم الطاعن أو المطعون ضده
     * @param typeCode نوع الطعن (0 = الكل، طعن، التماس)
     * @param branchCode رمز الفرع/المحكمة
     * @param appealNo رقم الحكم الاستئنافي (اختياري)
     */
    suspend fun searchCassation(
        query: String,
        typeCode: String = "0",
        branchCode: String = "0",
        appealNo: String = "",
    ): CassationPage = withContext(Dispatchers.IO) {
        val url = buildString {
            append(YSC_RESULT_URL)
            append("?T1=").append(enc(query))
            append("&D1=").append(enc(typeCode))
            append("&D2=").append(enc(branchCode))
            append("&T2=").append(enc(appealNo))
            append("&B1=").append(enc("بحث"))
        }
        parseCassationPage(http(url), 1).copy(
            query = query, typeCode = typeCode, branchCode = branchCode, appealNo = appealNo,
        )
    }

    /**
     * الانتقال إلى صفحة أخرى من النتائج.
     * موقع المحكمة يستخدم ASP.NET WebForms فيتطلب إرسال __VIEWSTATE و__EVENTVALIDATION
     * مع __EVENTTARGET=GridView1 و __EVENTARGUMENT=Page$N.
     */
    suspend fun cassationPage(prev: CassationPage, page: Int): CassationPage = withContext(Dispatchers.IO) {
        val url = buildString {
            append(YSC_RESULT_URL)
            append("?T1=").append(enc(prev.query))
            append("&D1=").append(enc(prev.typeCode))
            append("&D2=").append(enc(prev.branchCode))
            append("&T2=").append(enc(prev.appealNo))
            append("&B1=").append(enc("بحث"))
        }
        val body = buildString {
            append("__EVENTTARGET=GridView1")
            append("&__EVENTARGUMENT=").append(enc("Page$" + page))
            append("&__VIEWSTATE=").append(enc(prev.viewState))
            append("&__VIEWSTATEGENERATOR=").append(enc(prev.viewStateGenerator))
            append("&__EVENTVALIDATION=").append(enc(prev.eventValidation))
        }
        parseCassationPage(http(url, body), page).copy(
            query = prev.query, typeCode = prev.typeCode,
            branchCode = prev.branchCode, appealNo = prev.appealNo,
        )
    }

    internal fun parseCassationPage(html: String, page: Int): CassationPage {
        val codes = HtmlUtil.detailCodes(html)
        val results = HtmlUtil.tableRows(html)
            .filter { it.size == 4 && it[2].isNotBlank() && it[2].all { ch -> ch.isDigit() } }
            .map { CassationResult(appellant = it[0], respondent = it[1], smsCode = it[2]) }
            .ifEmpty {
                // احتياط: إن تغيرت البنية نعتمد على روابط التفاصيل فقط
                codes.map { CassationResult(smsCode = it) }
            }

        // عدد الصفحات — يُستخرج من روابط __doPostBack('GridView1','Page$N')
        val pages = Regex("Page\\\$(\\d+)").findAll(html)
            .mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        val total = ((pages.maxOrNull() ?: page).coerceAtLeast(page))

        return CassationPage(
            results = results,
            currentPage = page,
            totalPages = total,
            viewState = HtmlUtil.hiddenField(html, "__VIEWSTATE"),
            viewStateGenerator = HtmlUtil.hiddenField(html, "__VIEWSTATEGENERATOR"),
            eventValidation = HtmlUtil.hiddenField(html, "__EVENTVALIDATION"),
        )
    }

    /**
     * جلب تفاصيل قضية واحدة باستخدام رقم خدمة الـ SMS.
     * صفحة التفاصيل تتضمن حالة القضية (منظورة / تم الفصل فيها).
     */
    suspend fun cassationDetail(smsCode: String): CassationDetail = withContext(Dispatchers.IO) {
        val html = http("$YSC_DETAIL_URL?Sms_c=${enc(smsCode)}")
        parseCassationDetail(html, smsCode)
    }

    internal fun parseCassationDetail(html: String, smsCode: String): CassationDetail {
        val row = HtmlUtil.tableRows(html).firstOrNull { it.size == 6 && it[4].isNotBlank() }
            ?: return CassationDetail(smsCode = smsCode)
        return CassationDetail(
            appellant = row[0],
            respondent = row[1],
            caseType = row[2],
            receivedDate = row[3],
            smsCode = row[4].ifBlank { smsCode },
            status = row[5],
        )
    }

    // ==================== 3. دليل النقض - عدن (sc-yemen.com / cp.sc-yemen.com) ====================

    /**
     * البحث في قضايا المحكمة العليا - العاصمة المؤقتة عدن.
     * الواجهة الرسمية: POST JSON إلى https://cp.sc-yemen.com/api/issues
     * بالحقول appellantName و againstAppellantName (أحدهما يكفي).
     */
    suspend fun searchAdenCassation(
        appellantName: String = "",
        againstAppellantName: String = "",
    ): AdenCassationPage = withContext(Dispatchers.IO) {
        val a = appellantName.trim()
        val b = againstAppellantName.trim()
        if (a.isEmpty() && b.isEmpty()) error("الرجاء إدخال اسم الطاعن أو المطعون ضده")

        val body = buildString {
            append('{')
            append("\"appellantName\":").append(jsonString(a)).append(',')
            append("\"againstAppellantName\":").append(jsonString(b))
            append('}')
        }
        val raw = http(
            url = ADEN_API_ISSUES,
            postBody = body,
            contentType = "application/json; charset=utf-8",
            accept = "application/json, text/plain, */*",
            extraHeaders = mapOf(
                "Origin" to "https://sc-yemen.com",
                "Referer" to ADEN_SEARCH_URL,
            ),
        )
        val results = parseAdenIssues(raw)
        AdenCassationPage(
            results = results,
            appellantQuery = a,
            againstQuery = b,
        )
    }

    /** تحديث قضية محفوظة بإعادة البحث ومطابقة المعرّف/رقم القضية */
    suspend fun refreshAdenCassation(
        remoteId: Long,
        issueNumber: String,
        appellantName: String,
        againstAppellantName: String,
    ): AdenCassationIssue? = withContext(Dispatchers.IO) {
        val page = searchAdenCassation(
            appellantName = appellantName,
            againstAppellantName = againstAppellantName,
        )
        page.results.firstOrNull { it.id == remoteId }
            ?: page.results.firstOrNull { it.issueNumber == issueNumber && issueNumber.isNotBlank() }
            ?: page.results.firstOrNull {
                it.appellantName == appellantName && it.againstAppellantName == againstAppellantName
            }
    }

    internal fun parseAdenIssues(raw: String): List<AdenCassationIssue> {
        val text = raw.trim()
        if (text.isEmpty() || text == "[]" || text == "null") return emptyList()
        // بعض الاستجابات قد تلفّ المصفوفة داخل كائن
        val arrayText = when {
            text.startsWith("[") -> text
            else -> {
                val m = Regex("\"(?:data|issues|results)\"\\s*:\\s*(\\[[\\s\\S]*\\])").find(text)
                m?.groupValues?.get(1) ?: text
            }
        }
        return try {
            json.decodeFromString<List<AdenIssueDto>>(arrayText).map { it.toModel() }
        } catch (_: Exception) {
            // محاولة تحليل عنصر واحد
            try {
                listOf(json.decodeFromString<AdenIssueDto>(arrayText).toModel())
            } catch (e: Exception) {
                error("تعذر قراءة نتائج البحث من خادم عدن")
            }
        }
    }

    private fun jsonString(s: String): String =
        buildString {
            append('"')
            s.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
            append('"')
        }

    /** نموذج وسيط لقراءة JSON مع حقول اختيارية/null */
    @kotlinx.serialization.Serializable
    internal data class AdenIssueDto(
        val id: Long = 0,
        val issueNumber: String? = null,
        val issueType: String? = null,
        val arrivalDateM: String? = null,
        val arrivalDateH: String? = null,
        val arrivalSide: String? = null,
        val appellantName: String? = null,
        val againstAppellantName: String? = null,
        val releaseDateM: String? = null,
        val releaseDateH: String? = null,
        val sentTo: String? = null,
    ) {
        fun toModel() = AdenCassationIssue(
            id = id,
            issueNumber = issueNumber.orEmpty().trim(),
            issueType = issueType.orEmpty().trim(),
            arrivalDateM = arrivalDateM.orEmpty().trim(),
            arrivalDateH = arrivalDateH.orEmpty().trim(),
            arrivalSide = arrivalSide.orEmpty().trim(),
            appellantName = appellantName.orEmpty().trim(),
            againstAppellantName = againstAppellantName.orEmpty().trim(),
            releaseDateM = releaseDateM.orEmpty().trim(),
            releaseDateH = releaseDateH.orEmpty().trim(),
            sentTo = sentTo.orEmpty().trim(),
        )
    }
}
