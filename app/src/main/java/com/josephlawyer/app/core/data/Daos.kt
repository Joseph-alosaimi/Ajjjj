/**
 * Daos - كائنات الوصول للبيانات (Data Access Objects)
 */
package com.josephlawyer.app.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

import com.josephlawyer.app.library.encyclopedia.data.EncyclopediaImportState
import com.josephlawyer.app.library.encyclopedia.data.EncyclopediaLawArticleEntity
import com.josephlawyer.app.library.encyclopedia.data.EncyclopediaLawArticleLite
import com.josephlawyer.app.online.data.SavedAdenCassation
import com.josephlawyer.app.online.data.SavedCassation
import com.josephlawyer.app.online.data.SavedJudicialRule
import com.josephlawyer.app.online.data.SavedLawArticle
import com.josephlawyer.app.online.data.SavedLawyer
import com.josephlawyer.app.online.data.SavedNotice

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY name ASC")
    fun all(): Flow<List<Client>>

    @Query("SELECT * FROM clients ORDER BY name ASC LIMIT :limit")
    fun allPaged(limit: Int): Flow<List<Client>>

    /** بحث الموكلين (بالاسم أو الهاتف أو البريد أو العنوان) مع تقسيم صفحات على مستوى قاعدة البيانات */
    @Query("""
        SELECT * FROM clients
        WHERE (:query = '' OR name LIKE '%' || :query || '%'
            OR phone LIKE '%' || :query || '%'
            OR email LIKE '%' || :query || '%'
            OR address LIKE '%' || :query || '%')
        ORDER BY name ASC
        LIMIT :limit
    """)
    fun searchPaged(query: String, limit: Int): Flow<List<Client>>

    @Query("SELECT * FROM clients WHERE id = :id")
    fun byId(id: Long): Flow<Client?>

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun byIdOnce(id: Long): Client?

    @Query("SELECT * FROM clients")
    suspend fun allOnce(): List<Client>

    @Query("SELECT * FROM clients WHERE name = :name AND id != :excludeId")
    suspend fun findByName(name: String, excludeId: Long): List<Client>

    // === استعلامات عمود واحد فقط (لا تحميل كامل الكيانات) ===
    @Query("SELECT DISTINCT name FROM clients WHERE name != '' ORDER BY name")
    suspend fun distinctNames(): List<String>

    @Query("SELECT DISTINCT address FROM clients WHERE address != '' ORDER BY address")
    suspend fun distinctAddresses(): List<String>

    // === استعلامات ذكية بالبادئة (LIKE 'prefix%') ===
    @Query("SELECT DISTINCT name FROM clients WHERE name != '' AND name LIKE :prefix || '%' ORDER BY name")
    suspend fun searchNames(prefix: String): List<String>

    @Query("SELECT DISTINCT address FROM clients WHERE address != '' AND address LIKE :prefix || '%' ORDER BY address")
    suspend fun searchAddresses(prefix: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: Client): Long

    /**
     * حفظ آمن: إدراج إذا كان السجل جديدًا (id = 0)، وتحديث في المكان إذا كان موجودًا.
     *
     * === لماذا لا يُستخدم insert (REPLACE) للتعديل؟ ===
     * REPLACE في SQLite يعني حذف السطر القديم ثم إدراج سطر جديد، والحذف يُشغّل
     * قيود المفاتيح الأجنبية: تعديل موكل بـ REPLACE كان يفصل جميع قضاياه عنه
     * (SET_NULL) فتصبح "بدون موكل". @Update يعدّل السطر في مكانه دون أي حذف،
     * فلا تتأثر السجلات المرتبطة إطلاقًا.
     */
    @Transaction
    suspend fun upsert(c: Client): Long =
        if (c.id == 0L) insert(c) else { update(c); c.id }

    @Update suspend fun update(c: Client)

    @Delete suspend fun delete(c: Client)

    @Query("DELETE FROM clients") suspend fun clear()
}

@Dao
interface CaseDao {
    @Query("SELECT * FROM cases ORDER BY createdAt DESC")
    fun all(): Flow<List<CaseEntity>>

    @Query("""
        SELECT cases.* FROM cases
        LEFT JOIN clients ON cases.clientId = clients.id
        WHERE (:status = 'الكل' OR cases.status = :status)
        AND (:query = '' OR cases.title LIKE '%' || :query || '%'
            OR cases.caseNumber LIKE '%' || :query || '%'
            OR cases.opponent LIKE '%' || :query || '%'
            OR clients.name LIKE '%' || :query || '%')
        ORDER BY cases.createdAt DESC
    """)
    fun searchAndFilter(query: String, status: String): Flow<List<CaseEntity>>

    @Query("""
        SELECT cases.* FROM cases
        LEFT JOIN clients ON cases.clientId = clients.id
        WHERE (:status = 'الكل' OR cases.status = :status)
        AND (:query = '' OR cases.title LIKE '%' || :query || '%'
            OR cases.caseNumber LIKE '%' || :query || '%'
            OR cases.opponent LIKE '%' || :query || '%'
            OR clients.name LIKE '%' || :query || '%')
        ORDER BY cases.createdAt DESC
        LIMIT :limit
    """)
    fun searchAndFilterPaged(query: String, status: String, limit: Int): Flow<List<CaseEntity>>

    /**
     * نفس فلترة القضايا لكن كقائمة كاملة لمرة واحدة (بدون تقسيم صفحات).
     * تُستخدم عند تصدير PDF بحيث يشمل الملف كل القضايا المطابقة للفلتر لا الصفحة المحمّلة فقط.
     */
    @Query("""
        SELECT cases.* FROM cases
        LEFT JOIN clients ON cases.clientId = clients.id
        WHERE (:status = 'الكل' OR cases.status = :status)
        AND (:query = '' OR cases.title LIKE '%' || :query || '%'
            OR cases.caseNumber LIKE '%' || :query || '%'
            OR cases.opponent LIKE '%' || :query || '%'
            OR clients.name LIKE '%' || :query || '%')
        ORDER BY cases.createdAt DESC
    """)
    suspend fun searchAndFilterOnce(query: String, status: String): List<CaseEntity>

    @Query("SELECT COUNT(*) FROM cases WHERE status = :status")
    fun countByStatus(status: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM cases")
    fun countAll(): Flow<Int>

    @Query("SELECT * FROM cases WHERE id = :id")
    fun byId(id: Long): Flow<CaseEntity?>

    @Query("SELECT * FROM cases WHERE clientId = :clientId ORDER BY createdAt DESC")
    fun byClient(clientId: Long): Flow<List<CaseEntity>>

    @Query("SELECT * FROM cases")
    suspend fun allOnce(): List<CaseEntity>

    @Query("SELECT * FROM cases WHERE id = :id")
    suspend fun byIdOnce(id: Long): CaseEntity?

    @Query("SELECT * FROM cases WHERE caseNumber = :caseNumber AND (:caseYear = '' OR caseYear = :caseYear) AND id != :excludeId")
    suspend fun findByNumber(caseNumber: String, caseYear: String, excludeId: Long): List<CaseEntity>

    /**
     * تصحيح صفات قديمة أُنشئت بواسطة البيانات التجريبية لكنها ليست ضمن خيارات
     * نموذج القضية الحالي. الاستعلام آمن ومتكرر التنفيذ ولا يمس الصفات الصحيحة.
     */
    @Query("""
        UPDATE cases SET capacity = CASE
            WHEN capacity IN ('طالب', 'عامل', 'طاعن') THEN 'مدعي'
            WHEN capacity = 'صاحب عمل' THEN 'مدعى عليه'
            ELSE capacity
        END
        WHERE capacity IN ('طالب', 'عامل', 'طاعن', 'صاحب عمل')
    """)
    suspend fun normalizeUnsupportedCapacities()

    // === استعلامات عمود واحد فقط (لا تحميل كامل الكيانات) ===
    @Query("SELECT DISTINCT court FROM cases WHERE court != '' ORDER BY court")
    suspend fun distinctCourts(): List<String>

    @Query("SELECT DISTINCT opponent FROM cases WHERE opponent != '' ORDER BY opponent")
    suspend fun distinctOpponents(): List<String>

    @Query("SELECT DISTINCT judgeName FROM cases WHERE judgeName != '' ORDER BY judgeName")
    suspend fun distinctJudgeNames(): List<String>

    @Query("SELECT DISTINCT title FROM cases WHERE title != '' ORDER BY title")
    suspend fun distinctTitles(): List<String>

    // === استعلامات ذكية بالبادئة (LIKE 'prefix%') ===
    @Query("SELECT DISTINCT court FROM cases WHERE court != '' AND court LIKE :prefix || '%' ORDER BY court")
    suspend fun searchCourts(prefix: String): List<String>

    @Query("SELECT DISTINCT opponent FROM cases WHERE opponent != '' AND opponent LIKE :prefix || '%' ORDER BY opponent")
    suspend fun searchOpponents(prefix: String): List<String>

    @Query("SELECT DISTINCT judgeName FROM cases WHERE judgeName != '' AND judgeName LIKE :prefix || '%' ORDER BY judgeName")
    suspend fun searchJudgeNames(prefix: String): List<String>

    @Query("SELECT DISTINCT title FROM cases WHERE title != '' AND title LIKE :prefix || '%' ORDER BY title")
    suspend fun searchTitles(prefix: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: CaseEntity): Long

    /**
     * حفظ آمن: إدراج إذا كانت القضية جديدة (id = 0)، وتحديث في المكان إذا كانت موجودة.
     *
     * === لماذا لا يُستخدم insert (REPLACE) للتعديل؟ ===
     * REPLACE = حذف ثم إدراج، والحذف يُشغّل CASCADE على الجداول الأبناء:
     * تعديل قضية بـ REPLACE كان يحذف جميع جلساتها وأحكامها وتنفيذاتها ومرفقاتها
     * ويفصل تنبيهاتها (SET_NULL). @Update يعدّل السطر في مكانه دون أي حذف.
     */
    @Transaction
    suspend fun upsert(c: CaseEntity): Long =
        if (c.id == 0L) insert(c) else { update(c); c.id }

    @Update suspend fun update(c: CaseEntity)

    @Delete suspend fun delete(c: CaseEntity)

    @Query("DELETE FROM cases") suspend fun clear()
    
    @Query("UPDATE cases SET status = 'منظورة' WHERE status = 'جارية'")
    suspend fun migrateStatusJariaToManzora()
    
    @Query("UPDATE cases SET status = 'محكوم فيها' WHERE status = 'محكوم بها'")
    suspend fun migrateStatusMahkoomToMahkoomFiha()
    
    @Query("UPDATE cases SET status = 'محجوزة' WHERE status = 'مغلقة'")
    suspend fun migrateStatusMaghlolaToMahjoza()
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY date DESC")
    fun all(): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE caseId = :caseId ORDER BY date DESC")
    fun byCase(caseId: Long): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE caseId = :caseId")
    suspend fun byCaseOnce(caseId: Long): List<Session>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun byIdOnce(id: Long): Session?

    @Query("SELECT * FROM sessions WHERE date >= :from AND date <= :to AND done = 0 ORDER BY date ASC")
    fun upcoming(from: Long, to: Long): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE done = 0 AND date >= :from AND date <= :to ORDER BY date ASC")
    fun upcomingBetween(from: Long, to: Long): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE nextDate > 0 AND nextDate >= :from AND nextDate <= :to ORDER BY nextDate ASC")
    fun upcomingNextDates(from: Long, to: Long): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE (done = 0 AND date >= :from) OR (nextDate > 0 AND nextDate >= :from) ORDER BY date ASC")
    fun upcomingWithNext(from: Long): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE (done = 0 AND date >= :from) OR (nextDate > 0 AND nextDate >= :from) ORDER BY date ASC LIMIT :limit")
    fun upcomingWithNextPaged(from: Long, limit: Int): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE done = 1 OR date < :now OR (nextDate > 0 AND nextDate < :now) ORDER BY date DESC LIMIT :limit")
    fun pastSessionsPaged(now: Long, limit: Int): Flow<List<Session>>

    @Query("SELECT * FROM sessions ORDER BY date DESC LIMIT :limit")
    fun allPaged(limit: Int): Flow<List<Session>>

    // === استعلامات كاملة لمرة واحدة (لتصدير PDF شاملًا كل الجلسات المطابقة للفلتر) ===
    @Query("SELECT * FROM sessions WHERE (done = 0 AND date >= :from) OR (nextDate > 0 AND nextDate >= :from) ORDER BY date ASC")
    suspend fun upcomingWithNextAllOnce(from: Long): List<Session>

    @Query("SELECT * FROM sessions WHERE done = 1 OR date < :now OR (nextDate > 0 AND nextDate < :now) ORDER BY date DESC")
    suspend fun pastSessionsAllOnce(now: Long): List<Session>

    @Query("SELECT * FROM sessions ORDER BY date DESC")
    suspend fun allSortedOnce(): List<Session>

    @Query("SELECT * FROM sessions WHERE done = 1 OR date < :now OR (nextDate > 0 AND nextDate < :now) ORDER BY date DESC")
    fun pastSessions(now: Long): Flow<List<Session>>

    // === استعلامات عمود واحد فقط (لا تحميل كامل الكيانات) ===
    @Query("SELECT DISTINCT court FROM sessions WHERE court != '' ORDER BY court")
    suspend fun distinctCourts(): List<String>

    @Query("SELECT DISTINCT judgeName FROM sessions WHERE judgeName != '' ORDER BY judgeName")
    suspend fun distinctJudgeNames(): List<String>

    @Query("SELECT DISTINCT purpose FROM sessions WHERE purpose != '' ORDER BY purpose")
    suspend fun distinctPurposes(): List<String>

    @Query("SELECT DISTINCT decision FROM sessions WHERE decision != '' ORDER BY decision")
    suspend fun distinctDecisions(): List<String>

    // === استعلامات ذكية بالبادئة (LIKE 'prefix%') ===
    @Query("SELECT DISTINCT court FROM sessions WHERE court != '' AND court LIKE :prefix || '%' ORDER BY court")
    suspend fun searchCourts(prefix: String): List<String>

    @Query("SELECT DISTINCT judgeName FROM sessions WHERE judgeName != '' AND judgeName LIKE :prefix || '%' ORDER BY judgeName")
    suspend fun searchJudgeNames(prefix: String): List<String>

    @Query("SELECT DISTINCT purpose FROM sessions WHERE purpose != '' AND purpose LIKE :prefix || '%' ORDER BY purpose")
    suspend fun searchPurposes(prefix: String): List<String>

    @Query("SELECT DISTINCT decision FROM sessions WHERE decision != '' AND decision LIKE :prefix || '%' ORDER BY decision")
    suspend fun searchDecisions(prefix: String): List<String>

    @Query("SELECT * FROM sessions")
    suspend fun allOnce(): List<Session>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(s: Session): Long

    /** حفظ آمن: إدراج إذا كانت الجلسة جديدة، وتحديث في المكان إذا كانت موجودة (بدون REPLACE المدمّر) */
    @Transaction
    suspend fun upsert(s: Session): Long =
        if (s.id == 0L) insert(s) else { update(s); s.id }

    @Update suspend fun update(s: Session)

    @Delete suspend fun delete(s: Session)

    @Query("DELETE FROM sessions") suspend fun clear()
}

@Dao
interface JudgmentDao {
    @Query("SELECT * FROM judgments ORDER BY date DESC")
    fun all(): Flow<List<Judgment>>

    @Query("SELECT * FROM judgments WHERE caseId = :caseId ORDER BY date DESC")
    fun byCase(caseId: Long): Flow<List<Judgment>>

    @Query("SELECT * FROM judgments WHERE caseId = :caseId")
    suspend fun byCaseOnce(caseId: Long): List<Judgment>

    @Query("SELECT * FROM judgments")
    suspend fun allOnce(): List<Judgment>

    // === استعلام عمود واحد فقط (لا تحميل كامل الكيانات) ===
    @Query("SELECT DISTINCT court FROM judgments WHERE court != '' ORDER BY court")
    suspend fun distinctCourts(): List<String>

    // === استعلام ذكي بالبادئة (LIKE 'prefix%') ===
    @Query("SELECT DISTINCT court FROM judgments WHERE court != '' AND court LIKE :prefix || '%' ORDER BY court")
    suspend fun searchCourts(prefix: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(j: Judgment): Long

    /** حفظ آمن: إدراج إذا كان الحكم جديدًا، وتحديث في المكان إذا كان موجودًا (بدون REPLACE المدمّر) */
    @Transaction
    suspend fun upsert(j: Judgment): Long =
        if (j.id == 0L) insert(j) else { update(j); j.id }

    @Update suspend fun update(j: Judgment)

    @Delete suspend fun delete(j: Judgment)

    @Query("DELETE FROM judgments") suspend fun clear()
}

@Dao
interface ExecutionDao {
    @Query("SELECT * FROM executions ORDER BY date DESC")
    fun all(): Flow<List<Execution>>

    @Query("SELECT * FROM executions WHERE caseId = :caseId ORDER BY date DESC")
    fun byCase(caseId: Long): Flow<List<Execution>>

    @Query("SELECT * FROM executions WHERE caseId = :caseId")
    suspend fun byCaseOnce(caseId: Long): List<Execution>

    @Query("SELECT * FROM executions")
    suspend fun allOnce(): List<Execution>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(e: Execution): Long

    /** حفظ آمن: إدراج إذا كان الإجراء جديدًا، وتحديث في المكان إذا كان موجودًا (بدون REPLACE المدمّر) */
    @Transaction
    suspend fun upsert(e: Execution): Long =
        if (e.id == 0L) insert(e) else { update(e); e.id }

    @Update suspend fun update(e: Execution)

    @Delete suspend fun delete(e: Execution)

    @Query("DELETE FROM executions") suspend fun clear()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE caseId = :caseId ORDER BY sortOrder DESC, addedAt DESC")
    fun byCase(caseId: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachments WHERE sessionId = :sessionId ORDER BY sortOrder DESC, addedAt DESC")
    fun bySession(sessionId: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachments WHERE caseId = :caseId ORDER BY sortOrder DESC, addedAt DESC")
    suspend fun byCaseOnce(caseId: Long): List<Attachment>

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM attachments WHERE caseId = :caseId")
    suspend fun maxSortOrder(caseId: Long): Long

    @Query("SELECT * FROM attachments")
    suspend fun allOnce(): List<Attachment>

    /**
     * عدد المرفقات الأخرى (غير المرفق المستثنى) التي تشير إلى نفس رابط الملف.
     * يُستخدم قبل تحرير صلاحية الوصول الدائمة (Persistable URI Permission) عند الحذف:
     * لا تُحرَّر الصلاحية إلا إذا لم يعد أي مرفق آخر يستخدم نفس الرابط، حتى لا
     * ينكسر فتح ملف مرفق في قضية أخرى يشارك المرفقَ المحذوف نفس الملف الأصلي.
     */
    @Query("SELECT COUNT(*) FROM attachments WHERE uri = :uri AND id != :excludeId")
    suspend fun countOthersByUri(uri: String, excludeId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(a: Attachment): Long

    @Update
    suspend fun update(a: Attachment)

    @Delete suspend fun delete(a: Attachment)

    @Query("DELETE FROM attachments") suspend fun clear()
}

@Dao
interface AlertDao {
    // ترتيب تنازلي: أولاً بحسب تاريخ الميعاد (الأحدث أولاً)، ثم عند تساوي التاريخ بحسب تاريخ الإضافة (الأحدث أولاً)
    @Query("SELECT * FROM alerts ORDER BY date DESC, createdAt DESC")
    fun all(): Flow<List<Alert>>

    @Query("SELECT * FROM alerts WHERE done = 0 AND date <= :until ORDER BY date DESC, createdAt DESC")
    fun due(until: Long): Flow<List<Alert>>

    @Query("SELECT COUNT(*) FROM alerts WHERE done = 0 AND date >= :from AND date <= :until")
    fun countDue(from: Long, until: Long): Flow<Int>

    // === استعلامات مقسّمة للصفحات (Pagination) — تُحمّل دفعات بحجم محدود بدل الجدول كاملًا ===

    /** جميع التنبيهات مرتبة بالأحدث إنشاءً (لفلتر "الكل" — تنازلي حسب وقت الإنشاء) */
    @Query("SELECT * FROM alerts ORDER BY createdAt DESC LIMIT :limit")
    fun allPaged(limit: Int): Flow<List<Alert>>

    /** التنبيهات القادمة غير المنجزة (تاريخها اليوم أو لاحقًا) — تنازلي: الأحدث أولاً */
    @Query("SELECT * FROM alerts WHERE done = 0 AND date >= :from ORDER BY date DESC, createdAt DESC LIMIT :limit")
    fun upcomingPaged(from: Long, limit: Int): Flow<List<Alert>>

    /** التنبيهات السابقة غير المنجزة (تاريخها قبل اليوم) — تنازلي: الأحدث أولاً */
    @Query("SELECT * FROM alerts WHERE done = 0 AND date < :from ORDER BY date DESC, createdAt DESC LIMIT :limit")
    fun pastPaged(from: Long, limit: Int): Flow<List<Alert>>

    /** التنبيهات المنجزة — تنازلي حسب وقت الإنجاز: الأحدث إنجازًا أولاً */
    @Query("SELECT * FROM alerts WHERE done = 1 ORDER BY completedAt DESC, date DESC LIMIT :limit")
    fun donePaged(limit: Int): Flow<List<Alert>>

    // === استعلامات كاملة لمرة واحدة (تُستخدم لتصدير PDF بحيث يشمل التصدير كل السجلات لا الصفحة المعروضة فقط) ===
    @Query("SELECT * FROM alerts WHERE done = 0 AND date >= :from ORDER BY date DESC, createdAt DESC")
    suspend fun upcomingAllOnce(from: Long): List<Alert>

    @Query("SELECT * FROM alerts WHERE done = 0 AND date < :from ORDER BY date DESC, createdAt DESC")
    suspend fun pastAllOnce(from: Long): List<Alert>

    @Query("SELECT * FROM alerts WHERE done = 1 ORDER BY completedAt DESC, date DESC")
    suspend fun doneAllOnce(): List<Alert>

    @Query("SELECT * FROM alerts ORDER BY createdAt DESC")
    suspend fun allSortedOnce(): List<Alert>

    @Query("SELECT * FROM alerts WHERE caseId = :caseId")
    suspend fun byCaseOnce(caseId: Long): List<Alert>

    @Query("SELECT * FROM alerts WHERE adminTaskId = :adminTaskId LIMIT 1")
    suspend fun byAdminTaskOnce(adminTaskId: Long): Alert?

    @Query("SELECT * FROM alerts WHERE caseId = :caseId AND date = :date AND title = :title LIMIT 1")
    suspend fun getByCaseAndDate(caseId: Long, date: Long, title: String): Alert?

    @Query("SELECT * FROM alerts")
    suspend fun allOnce(): List<Alert>

    /**
     * يجلب فقط التنبيهات المستقبلية غير المنجزة (تاريخها اليوم أو لاحقًا ولم تُنجز بعد).
     * يُستخدم عند إعادة جدولة الإشعارات لتجاهل التنبيهات القديمة المنقضية تمامًا،
     * مما يجعل بدء التطبيق أسرع ويوفّر موارد الجهاز مع تراكم مئات التنبيهات القديمة.
     */
    @Query("SELECT * FROM alerts WHERE done = 0 AND date >= :from")
    suspend fun futureUndoneOnce(from: Long): List<Alert>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(a: Alert): Long

    /** حفظ آمن: إدراج إذا كان التنبيه جديدًا، وتحديث في المكان إذا كان موجودًا (بدون REPLACE المدمّر) */
    @Transaction
    suspend fun upsert(a: Alert): Long =
        if (a.id == 0L) insert(a) else { update(a); a.id }

    @Update suspend fun update(a: Alert)

    @Delete suspend fun delete(a: Alert)

    @Query("DELETE FROM alerts WHERE adminTaskId = :adminTaskId")
    suspend fun deleteByAdminTask(adminTaskId: Long)

    @Query("DELETE FROM alerts") suspend fun clear()
}

@Dao
interface AdminTaskDao {
    // ترتيب تنازلي: أولاً بحسب تاريخ الاستحقاق (الأحدث أولاً)، ثم عند تساوي التاريخ بحسب تاريخ الإضافة (الأحدث أولاً)
    @Query("SELECT * FROM admin_tasks ORDER BY dueDate DESC, createdAt DESC")
    fun all(): Flow<List<AdminTask>>

    @Query("SELECT * FROM admin_tasks WHERE done = 0 ORDER BY dueDate DESC, createdAt DESC")
    fun pending(): Flow<List<AdminTask>>

    @Query("SELECT COUNT(*) FROM admin_tasks WHERE done = 0")
    fun countPending(): Flow<Int>

    /** الأعمال الإدارية المرتبطة بقضية محددة — المصدر نفسه لقائمة الأعمال العامة. */
    @Query("""
        SELECT * FROM admin_tasks WHERE caseId = :caseId
        ORDER BY done ASC,
            CASE WHEN done = 0 AND dueDate = 0 THEN 1 ELSE 0 END ASC,
            CASE WHEN done = 0 THEN dueDate END DESC,
            CASE WHEN done = 1 THEN completedAt END DESC,
            createdAt DESC
    """)
    fun byCase(caseId: Long): Flow<List<AdminTask>>

    // === استعلامات مقسّمة للصفحات (Pagination) ===
    // ملاحظة: المهام بلا تاريخ استحقاق (dueDate = 0) تُدفع لأسفل مجموعتها بدل أن تتصدّرها.

    /**
     * جميع المهام (لفلتر "الكل"): غير المنجزة أولًا (تنازلي حسب الأحدث استحقاقًا)،
     * يليها المنجزة (تنازلي حسب وقت الإنجاز — الأحدث إنجازًا أولاً).
     */
    @Query("""
        SELECT * FROM admin_tasks
        ORDER BY done ASC,
            CASE WHEN done = 0 AND dueDate = 0 THEN 1 ELSE 0 END ASC,
            CASE WHEN done = 0 THEN dueDate END DESC,
            CASE WHEN done = 0 THEN createdAt END DESC,
            CASE WHEN done = 1 THEN completedAt END DESC
        LIMIT :limit
    """)
    fun allPaged(limit: Int): Flow<List<AdminTask>>

    /** المهام غير المنجزة — تنازلي: الأحدث استحقاقًا أولاً، ثم الأحدث إضافةً عند التساوي */
    @Query("SELECT * FROM admin_tasks WHERE done = 0 ORDER BY CASE WHEN dueDate = 0 THEN 1 ELSE 0 END ASC, dueDate DESC, createdAt DESC LIMIT :limit")
    fun pendingPaged(limit: Int): Flow<List<AdminTask>>

    @Query("SELECT * FROM admin_tasks WHERE (:filter = 'الكل' OR (:filter = 'غير منجزة' AND done = 0) OR (:filter IN ('منجزة', 'المنجزة') AND done = 1)) AND (title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%') ORDER BY done ASC, CASE WHEN done = 0 AND dueDate = 0 THEN 1 ELSE 0 END ASC, CASE WHEN done = 0 THEN dueDate END DESC, CASE WHEN done = 1 THEN completedAt END DESC LIMIT :limit")
    fun searchedPaged(filter: String, query: String, limit: Int): Flow<List<AdminTask>>

    /** المهام المنجزة — تنازلي حسب وقت الإنجاز: الأحدث إنجازًا أولاً */
    @Query("SELECT * FROM admin_tasks WHERE done = 1 ORDER BY completedAt DESC, dueDate DESC LIMIT :limit")
    fun donePaged(limit: Int): Flow<List<AdminTask>>

    // === استعلامات كاملة لمرة واحدة (لتصدير PDF شاملًا كل السجلات) ===
    @Query("SELECT * FROM admin_tasks WHERE done = 0 ORDER BY CASE WHEN dueDate = 0 THEN 1 ELSE 0 END ASC, dueDate DESC, createdAt DESC")
    suspend fun pendingAllOnce(): List<AdminTask>

    @Query("SELECT * FROM admin_tasks WHERE done = 1 ORDER BY completedAt DESC, dueDate DESC")
    suspend fun doneAllOnce(): List<AdminTask>

    @Query("""
        SELECT * FROM admin_tasks
        ORDER BY done ASC,
            CASE WHEN done = 0 AND dueDate = 0 THEN 1 ELSE 0 END ASC,
            CASE WHEN done = 0 THEN dueDate END DESC,
            CASE WHEN done = 0 THEN createdAt END DESC,
            CASE WHEN done = 1 THEN completedAt END DESC
    """)
    suspend fun allSortedOnce(): List<AdminTask>

    @Query("SELECT * FROM admin_tasks")
    suspend fun allOnce(): List<AdminTask>

    @Query("SELECT * FROM admin_tasks WHERE id = :id")
    suspend fun byIdOnce(id: Long): AdminTask?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(t: AdminTask): Long

    /** حفظ آمن: إدراج إذا كانت المهمة جديدة، وتحديث في المكان إذا كانت موجودة (بدون REPLACE المدمّر) */
    @Transaction
    suspend fun upsert(t: AdminTask): Long =
        if (t.id == 0L) insert(t) else { update(t); t.id }

    @Update suspend fun update(t: AdminTask)
    @Delete suspend fun delete(t: AdminTask)
    @Query("DELETE FROM admin_tasks") suspend fun clear()
}


@Dao
interface OfficeFileDao {
    @Query("SELECT * FROM office_files ORDER BY createdAt DESC")
    fun all(): Flow<List<OfficeFile>>

    @Query("SELECT * FROM office_files ORDER BY createdAt DESC LIMIT :limit")
    fun paged(limit: Int): Flow<List<OfficeFile>>

    /** بحث ملفات المكتب (رقم الملف، الموضوع، رقم القضية، الموكل، المحكمة، الخصم، التفاصيل) مع تقسيم صفحات */
    @Query("""
        SELECT * FROM office_files
        WHERE (:query = '' OR fileNumber LIKE '%' || :query || '%'
            OR title LIKE '%' || :query || '%'
            OR caseNumber LIKE '%' || :query || '%'
            OR caseYear LIKE '%' || :query || '%'
            OR clientName LIKE '%' || :query || '%'
            OR clientPhone LIKE '%' || :query || '%'
            OR court LIKE '%' || :query || '%'
            OR opponent LIKE '%' || :query || '%'
            OR details LIKE '%' || :query || '%')
        ORDER BY createdAt DESC
        LIMIT :limit
    """)
    fun searchPaged(query: String, limit: Int): Flow<List<OfficeFile>>

    @Query("SELECT * FROM office_files WHERE id = :id")
    fun byId(id: Long): Flow<OfficeFile?>

    @Query("SELECT * FROM office_files WHERE id = :id")
    suspend fun byIdOnce(id: Long): OfficeFile?

    @Query("SELECT * FROM office_files")
    suspend fun allOnce(): List<OfficeFile>

    @Query("SELECT * FROM office_files WHERE fileNumber = :fileNumber AND id != :excludeId LIMIT 1")
    suspend fun findByFileNumber(fileNumber: String, excludeId: Long = 0): OfficeFile?

    @Query(
        """
        SELECT * FROM office_files
        WHERE clientName = :clientName AND title = :title AND id != :excludeId
        LIMIT 1
        """,
    )
    suspend fun findByClientNameAndTitle(clientName: String, title: String, excludeId: Long = 0): OfficeFile?

    @Query("SELECT fileNumber FROM office_files")
    suspend fun allFileNumbers(): List<String>

    @Query("SELECT * FROM office_files WHERE caseId = :caseId")
    suspend fun byCaseId(caseId: Long): List<OfficeFile>

    @Query("SELECT * FROM office_files WHERE clientId = :clientId")
    suspend fun byClientId(clientId: Long): List<OfficeFile>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(f: OfficeFile): Long

    @Update
    suspend fun update(f: OfficeFile)

    @Transaction
    suspend fun upsert(f: OfficeFile): Long =
        if (f.id == 0L) insert(f) else { update(f); f.id }

    @Delete
    suspend fun delete(f: OfficeFile)

    @Query("DELETE FROM office_files")
    suspend fun clear()
}

