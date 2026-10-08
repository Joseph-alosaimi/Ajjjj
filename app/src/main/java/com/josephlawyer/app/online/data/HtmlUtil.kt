/**
 * HtmlUtil - أدوات تحليل HTML خفيفة
 *
 * يستخدم التطبيق محلّلًا بسيطًا مبنيًا على التعبيرات النمطية بدلًا من إضافة
 * مكتبة تحليل HTML ثقيلة، لأن الصفحتين المستهدفتين تعتمدان جداول HTML
 * ثابتة البنية وبسيطة جدًا.
 */
package com.josephlawyer.app.online.data

object HtmlUtil {

    private val TAG_RE = Regex("<[^>]+>")
    private val WS_RE = Regex("\\s+")
    private val TR_RE = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TD_RE = Regex("<td[^>]*>(.*?)</td>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    /** فك ترميز كيانات HTML الشائعة (بما فيها الكيانات الرقمية العربية) */
    fun unescape(input: String): String {
        if (input.isEmpty()) return input
        var s = input
        // الكيانات الرقمية العشرية &#1575;
        s = Regex("&#(\\d+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value
        }
        // الكيانات الرقمية الست عشرية &#x627;
        s = Regex("&#[xX]([0-9a-fA-F]+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value
        }
        return s
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
    }

    /** إزالة الوسوم وتحويل النص إلى نص نظيف بمسافة واحدة */
    fun text(html: String): String =
        WS_RE.replace(unescape(TAG_RE.replace(html, " ")), " ").trim()

    /** استخراج كل صفوف <tr> كقوائم من خلايا <td> نصية */
    fun tableRows(html: String): List<List<String>> =
        TR_RE.findAll(html).map { tr ->
            TD_RE.findAll(tr.groupValues[1]).map { text(it.groupValues[1]) }.toList()
        }.filter { it.isNotEmpty() }.toList()

    /** استخراج قيمة حقل input مخفي عبر الـ id (خاص بـ ASP.NET WebForms) */
    fun hiddenField(html: String, id: String): String {
        val re = Regex(
            "<input[^>]*(?:id|name)=\"$id\"[^>]*value=\"([^\"]*)\"",
            RegexOption.IGNORE_CASE,
        )
        return re.find(html)?.groupValues?.get(1)?.let { unescape(it) } ?: ""
    }

    /** استخراج روابط تفاصيل القضايا Details.aspx?Sms_c=xxxx بالترتيب */
    fun detailCodes(html: String): List<String> =
        Regex("Details\\.aspx\\?Sms_c=(\\d+)", RegexOption.IGNORE_CASE)
            .findAll(html).map { it.groupValues[1] }.toList()
}
