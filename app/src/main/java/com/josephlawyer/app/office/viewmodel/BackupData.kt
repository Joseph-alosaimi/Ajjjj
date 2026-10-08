package com.josephlawyer.app.office.viewmodel

import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.Attachment
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.Execution
import com.josephlawyer.app.core.data.Judgment
import com.josephlawyer.app.core.data.OfficeFile
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.library.alraaya.data.SavedAlraayaArticleEntity
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.SavedCassation
import com.josephlawyer.app.online.data.SavedJudicialRule
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.SavedNotice
import kotlinx.serialization.Serializable

/**
 * بنية بيانات النسخة الاحتياطية الموحدة (JSON/ZIP).
 * كانت معرّفة داخل [AppViewModel]، نُقلت إلى ملف مستقل لأن كلا من
 * [AppViewModelRestore] و [AutomaticBackupManager] يستخدمها مباشرة دون حاجة
 * لإنشاء ViewModel.
 */
@Serializable
data class Backup(
    val clients: List<Client>,
    val cases: List<CaseEntity>,
    val sessions: List<Session>,
    val judgments: List<Judgment>,
    val executions: List<Execution>,
    val attachments: List<Attachment>,
    val alerts: List<Alert>,
    val adminTasks: List<AdminTask>,
    /** أرشيف ملفات المكتب */
    val officeFiles: List<OfficeFile> = emptyList(),
    /** محفوظات الخدمات الأونلاين: دليل المحامين */
    val savedLawyers: List<SavedLawyer> = emptyList(),
    /** محفوظات الخدمات الأونلاين: دليل النقض - صنعاء */
    val savedCassations: List<SavedCassation> = emptyList(),
    /** محفوظات الخدمات الأونلاين: دليل البلاغات */
    val savedNotices: List<SavedNotice> = emptyList(),
    /** محفوظات الخدمات الأونلاين: دليل النقض - عدن */
    val savedAdenCassations: List<SavedAdenCassation> = emptyList(),
    /** محفوظات الموسوعة: القواعد القضائية */
    val savedJudicialRules: List<SavedJudicialRule> = emptyList(),
    /** محفوظات الموسوعة: مواد القوانين */
    val savedLawArticles: List<SavedLawArticle> = emptyList(),
    /** محفوظات وملاحظات موسوعة الراية */
    val savedAlraayaArticles: List<SavedAlraayaArticleEntity> = emptyList(),
    /**
     * محتوى ملفات المرفقات مُضمَّنًا داخل النسخة الاحتياطية (Base64)، مفتاحه معرّف
     * المرفق (attachment.id). يجعل النسخة مكتفية ذاتيًا.
     */
    val attachmentFiles: Map<String, String> = emptyMap(),
    /**
     * أسماء نسخ المرفقات المحفوظة في مجلد Download/Lawyer/Attachments، مفتاحها
     * معرّف المرفق.
     */
    val attachmentDownloadNames: Map<String, String> = emptyMap(),
    val lawyerName: String = "",
    val lawyerPhone: String = "",
    val savedDateTools: List<com.josephlawyer.app.core.data.SavedDateToolItem> = emptyList(),
    /** محفوظات حاسبة الزكاة */
    val zakatHistory: List<com.josephlawyer.app.tools.zakat.data.ZakatHistoryEntry> = emptyList(),
    val zakatPrices: com.josephlawyer.app.tools.zakat.data.ZakatPrices = com.josephlawyer.app.tools.zakat.data.ZakatPrices(),
    val encyclopediaSourceUrl: String = "",
    /** ساعة التذكير بالجلسات والتنبيهات (0–23) */
    val reminderHour: Int = 8,
    /** دقيقة التذكير بالجلسات والتنبيهات (0–59) */
    val reminderMinute: Int = 0,
    /** محفوظات القرآن الكريم */
    val quranBookmarks: List<com.josephlawyer.app.library.quran.data.Bookmark> = emptyList(),
    /** الأحاديث المحفوظة */
    val hadithFavorites: List<com.josephlawyer.app.library.hadith.data.FavoriteRef> = emptyList(),
    /** سجل مشاهدات الحديث */
    val hadithHistory: List<com.josephlawyer.app.library.hadith.data.HistoryRef> = emptyList(),
    /** ملاحظات المكتب */
    val notes: List<com.josephlawyer.app.office.notes.data.model.Note> = emptyList(),
    val feeCurrency: String = "ر.ي",
)