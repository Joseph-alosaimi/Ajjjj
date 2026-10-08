/**
 * OnlineEntities - كيانات حفظ نتائج الخدمات الأونلاين محليًا
 *
 * تتيح للمحامي حفظ ملف محامٍ من دليل النقابة، أو قضية من دليل المحكمة العليا،
 * في قاعدة البيانات المحلية للرجوع إليها لاحقًا دون الحاجة إلى الإنترنت.
 *
 * - saved_lawyers    : ملفات المحامين المحفوظة (فهرس فريد يمنع التكرار)
 * - saved_cassations : قضايا النقض المحفوظة (رقم SMS مفتاح فريد)
 */
package com.josephlawyer.app.online.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "saved_lawyers",
    indices = [
        // يمنع حفظ نفس المحامي مرتين (القيد + الاسم يميّزان السجل لدى النقابة)
        Index(value = ["registryNo", "name"], unique = true),
        Index(value = ["savedAt"]),
    ],
)
data class SavedLawyer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val registryNo: String = "",
    val name: String = "",
    val degree: String = "",
    val branch: String = "",
    val mobile: String = "",
    val mobile2: String = "",
    val yo: String = "",
    val sabafon: String = "",
    val why: String = "",
    val office: String = "",
    val home: String = "",
    val fax: String = "",
    val address: String = "",
    val email: String = "",
    /** ملاحظة يكتبها المحامي على السجل المحفوظ */
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "saved_cassations",
    indices = [
        // رقم خدمة SMS يميّز القضية لدى المحكمة العليا
        Index(value = ["smsCode"], unique = true),
        Index(value = ["savedAt"]),
    ],
)
data class SavedCassation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val smsCode: String = "",
    val appellant: String = "",
    val respondent: String = "",
    val caseType: String = "",
    val receivedDate: String = "",
    val status: String = "",
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
) {
    /** هل ما زالت القضية منظورة لدى المحكمة العليا؟ */
    val isPending: Boolean
        get() = status.contains("مازالت") || status.contains("ما زالت") ||
            status.contains("في المحكمة") || status.contains("منظور")

    val statusLabel: String
        get() = when {
            status.isBlank() -> "غير محدد"
            isPending -> "منظورة"
            else -> "تم الفصل فيها"
        }
}

@Serializable
@Entity(
    tableName = "saved_notices",
    indices = [
        Index(value = ["reportNo", "decisionNo", "name"], unique = true),
        Index(value = ["savedAt"]),
    ],
)
data class SavedNotice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reportNo: String = "",
    val decisionNo: String = "",
    val name: String = "",
    val date: String = "",
    val decision: String = "",
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
)

@Dao
interface SavedLawyerDao {
    @Query("SELECT * FROM saved_lawyers ORDER BY savedAt DESC")
    fun all(): Flow<List<SavedLawyer>>

    @Query("SELECT * FROM saved_lawyers ORDER BY savedAt DESC")
    suspend fun allOnce(): List<SavedLawyer>

    @Query("SELECT COUNT(*) FROM saved_lawyers")
    fun count(): Flow<Int>

    @Query("SELECT * FROM saved_lawyers WHERE registryNo = :registryNo AND name = :name LIMIT 1")
    suspend fun find(registryNo: String, name: String): SavedLawyer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(l: SavedLawyer): Long

    @Delete suspend fun delete(l: SavedLawyer)

    @Query("DELETE FROM saved_lawyers WHERE registryNo = :registryNo AND name = :name")
    suspend fun deleteByKey(registryNo: String, name: String)

    @Query("DELETE FROM saved_lawyers") suspend fun clear()
}

@Dao
interface SavedCassationDao {
    @Query("SELECT * FROM saved_cassations ORDER BY savedAt DESC")
    fun all(): Flow<List<SavedCassation>>

    @Query("SELECT * FROM saved_cassations ORDER BY savedAt DESC")
    suspend fun allOnce(): List<SavedCassation>

    @Query("SELECT COUNT(*) FROM saved_cassations")
    fun count(): Flow<Int>

    @Query("SELECT * FROM saved_cassations WHERE smsCode = :smsCode LIMIT 1")
    suspend fun find(smsCode: String): SavedCassation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: SavedCassation): Long

    @Delete suspend fun delete(c: SavedCassation)

    @Query("DELETE FROM saved_cassations WHERE smsCode = :smsCode")
    suspend fun deleteByCode(smsCode: String)

    @Query("DELETE FROM saved_cassations") suspend fun clear()
}

@Dao
interface SavedNoticeDao {
    @Query("SELECT * FROM saved_notices ORDER BY savedAt DESC")
    fun all(): Flow<List<SavedNotice>>

    @Query("SELECT * FROM saved_notices ORDER BY savedAt DESC")
    suspend fun allOnce(): List<SavedNotice>

    @Query("SELECT COUNT(*) FROM saved_notices")
    fun count(): Flow<Int>

    @Query("SELECT * FROM saved_notices WHERE reportNo = :reportNo AND decisionNo = :decisionNo AND name = :name LIMIT 1")
    suspend fun find(reportNo: String, decisionNo: String, name: String): SavedNotice?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(n: SavedNotice): Long

    @Delete suspend fun delete(n: SavedNotice)

    @Query("DELETE FROM saved_notices") suspend fun clear()
}

/**
 * قضية نقض محفوظة من دليل المحكمة العليا - العاصمة المؤقتة عدن (sc-yemen.com).
 * المفتاح الفريد هو المعرّف البعيد remoteId القادم من واجهة cp.sc-yemen.com.
 */
@Serializable
@Entity(
    tableName = "saved_aden_cassations",
    indices = [
        Index(value = ["remoteId"], unique = true),
        Index(value = ["savedAt"]),
    ],
)
data class SavedAdenCassation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** معرّف القضية لدى خادم عدن */
    val remoteId: Long = 0,
    val issueNumber: String = "",
    val issueType: String = "",
    val arrivalDateM: String = "",
    val arrivalDateH: String = "",
    val arrivalSide: String = "",
    val appellantName: String = "",
    val againstAppellantName: String = "",
    val releaseDateM: String = "",
    val releaseDateH: String = "",
    val sentTo: String = "",
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
) {
    val isPending: Boolean get() = releaseDateM.isBlank()

    val statusLabel: String
        get() = when {
            isPending -> "منظورة"
            else -> "تم الفصل فيها"
        }

    val status: String
        get() = when {
            releaseDateM.isNotBlank() -> buildString {
                append("صدرت بتاريخ $releaseDateM")
                if (sentTo.isNotBlank()) append(" — أُرسلت إلى: $sentTo")
            }
            else -> "ما زالت قيد النظر لدى المحكمة العليا (عدن)"
        }
}

@Serializable
@Entity(
    tableName = "saved_judicial_rules",
    indices = [
        Index(value = ["serial"], unique = true),
        Index(value = ["savedAt"]),
    ],
)
data class SavedJudicialRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serial: String = "",
    val typeNumber: String = "",
    val issue: String = "",
    val page: String = "",
    val appeal: String = "",
    val summary: String = "",
    val subject: String = "",
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "saved_law_articles",
    indices = [
        Index(value = ["serial"], unique = true),
        Index(value = ["savedAt"]),
    ],
)
data class SavedLawArticle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serial: String = "",
    val law: String = "",
    val info: String = "",
    val book: String = "",
    val section: String = "",
    val chapter: String = "",
    val part: String = "",
    val subheading: String = "",
    val amendment: String = "",
    val articleNumber: String = "",
    val articleLabel: String = "",
    val body: String = "",
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
)

@Dao
interface SavedJudicialRuleDao {
    @Query("SELECT * FROM saved_judicial_rules ORDER BY savedAt DESC")
    fun all(): Flow<List<SavedJudicialRule>>

    @Query("SELECT * FROM saved_judicial_rules ORDER BY savedAt DESC")
    suspend fun allOnce(): List<SavedJudicialRule>

    @Query("SELECT COUNT(*) FROM saved_judicial_rules")
    fun count(): Flow<Int>

    @Query("SELECT * FROM saved_judicial_rules WHERE serial = :serial LIMIT 1")
    suspend fun find(serial: String): SavedJudicialRule?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: SavedJudicialRule): Long

    @Delete suspend fun delete(rule: SavedJudicialRule)

    @Query("DELETE FROM saved_judicial_rules") suspend fun clear()
}

@Dao
interface SavedLawArticleDao {
    @Query("SELECT * FROM saved_law_articles ORDER BY savedAt DESC")
    fun all(): Flow<List<SavedLawArticle>>

    @Query("SELECT * FROM saved_law_articles ORDER BY savedAt DESC")
    suspend fun allOnce(): List<SavedLawArticle>

    @Query("SELECT COUNT(*) FROM saved_law_articles")
    fun count(): Flow<Int>

    @Query("SELECT * FROM saved_law_articles WHERE serial = :serial LIMIT 1")
    suspend fun find(serial: String): SavedLawArticle?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(article: SavedLawArticle): Long

    @Delete suspend fun delete(article: SavedLawArticle)

    @Query("DELETE FROM saved_law_articles") suspend fun clear()
}

@Dao
interface SavedAdenCassationDao {
    @Query("SELECT * FROM saved_aden_cassations ORDER BY savedAt DESC")
    fun all(): Flow<List<SavedAdenCassation>>

    @Query("SELECT * FROM saved_aden_cassations ORDER BY savedAt DESC")
    suspend fun allOnce(): List<SavedAdenCassation>

    @Query("SELECT COUNT(*) FROM saved_aden_cassations")
    fun count(): Flow<Int>

    @Query("SELECT * FROM saved_aden_cassations WHERE remoteId = :remoteId LIMIT 1")
    suspend fun find(remoteId: Long): SavedAdenCassation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: SavedAdenCassation): Long

    @Delete suspend fun delete(c: SavedAdenCassation)

    @Query("DELETE FROM saved_aden_cassations WHERE remoteId = :remoteId")
    suspend fun deleteByRemoteId(remoteId: Long)

    @Query("DELETE FROM saved_aden_cassations") suspend fun clear()
}
