/**
 * Entities - كيانات قاعدة البيانات
 *
 * هذا الملف يحتوي على تعريفات الجداول في قاعدة البيانات باستخدام Room.
 * كل كيان يمثل جدولاً في قاعدة البيانات.
 *
 * العلاقات والمفاتيح الأجنبية:
 * - cases.clientId → clients.id  (SET_NULL: عند حذف الموكل تُفرّغ القضية)
 * - sessions.caseId → cases.id   (CASCADE: عند حذف القضية تُحذف الجلسات)
 * - judgments.caseId → cases.id  (CASCADE)
 * - executions.caseId → cases.id (CASCADE)
 * - attachments.caseId → cases.id (CASCADE)
 * - alerts.caseId → cases.id     (SET_NULL: عند حذف القضية يبقى التنبيه مستقلًا)
 *
 * جميع المفاتيح الأجنبية مفهرسة لتسريع الاستعلامات.
 */
package com.josephlawyer.app.core.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "clients")
data class Client(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val nationalId: String = "",
    val address: String = "",
    val type: String = "فرد",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = createdAt,
)

@Serializable
@Entity(
    tableName = "cases",
    foreignKeys = [
        ForeignKey(
            entity = Client::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["clientId"]),
        Index(value = ["caseNumber", "caseYear"]),
        Index(value = ["status"]),
    ],
)
data class CaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseNumber: String,
    val caseYear: String = "",
    val title: String,
    val clientId: Long? = null,
    val court: String = "",
    val judgeName: String = "",
    val caseType: String = "مدنية",
    val criminalType: String = "",
    val opponent: String = "",
    val capacity: String = "مدعي",
    val status: String = "منظورة",
    val fees: Double = 0.0,
    val paid: Double = 0.0,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = createdAt,
)

@Serializable
@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["caseId"]),
        Index(value = ["date"]),
        Index(value = ["done", "date"]),
    ],
)
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val date: Long,
    val court: String = "",
    val judgeName: String = "",
    val purpose: String = "",
    val decision: String = "",
    val nextDate: Long = 0L,
    val done: Boolean = false,
    val notes: String = "",
)

@Serializable
@Entity(
    tableName = "judgments",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["caseId"]),
        Index(value = ["date"]),
    ],
)
data class Judgment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val judgmentNumber: String = "",
    val judgmentYear: String = "",
    val date: Long,
    val court: String = "",
    val judgeName: String = "",
    val summary: String = "",
    val inFavor: Boolean = true,
    val appealable: Boolean = false,
    val appealDeadline: Long = 0L,
    val notes: String = "",
)

@Serializable
@Entity(
    tableName = "executions",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["caseId"]),
        Index(value = ["date"]),
    ],
)
data class Execution(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val fileNumber: String = "",
    val fileYear: String = "",
    val date: Long,
    val amount: Double = 0.0,
    val collected: Double = 0.0,
    val status: String = "قيد التنفيذ",
    val notes: String = "",
)

@Serializable
@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["caseId"]),
    ],
)
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val caseId: Long,
    val name: String,
    val uri: String,
    val mime: String = "",
    /** معرّف الجلسة التي أُضيف منها المرفق؛ صفر يعني مرفق القضية العام. */
    val sessionId: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val sortOrder: Long = addedAt,
)

@Serializable
@Entity(
    tableName = "alerts",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = AdminTask::class,
            parentColumns = ["id"],
            childColumns = ["adminTaskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["caseId"]),
        Index(value = ["date"]),
        Index(value = ["done", "date"]),
        Index(value = ["adminTaskId"]),
    ],
)
data class Alert(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val date: Long,
    val caseId: Long? = null,
    val type: String = "عام",
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** معرّف المهمة الإدارية المرتبطة (إن وُجدت) — يُحذف التنبيه تلقائيًا عند حذف المهمة (CASCADE) */
    val adminTaskId: Long? = null,
    /** وقت إنجاز التنبيه — يُضبط لحظة تعليمه كمنجز، ويُستخدم لترتيب المنجزة (الأحدث إنجازًا أولاً) */
    val completedAt: Long = 0L,
)

@Serializable
@Entity(
    tableName = "admin_tasks",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["caseId"]),
    ],
)
data class AdminTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val dueDate: Long = 0L,
    val priority: String = "متوسطة",
    val category: String = "أخرى",
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** ربط المهمة الإدارية بقضية معينة (اختياري) */
    val caseId: Long? = null,
    /** وقت إنجاز المهمة — يُضبط لحظة تعليمها كمنجزة، ويُستخدم لترتيب المنجزة (الأحدث إنجازًا أولاً) */
    val completedAt: Long = 0L,
)

@Serializable
@Entity(
    tableName = "office_files",
    foreignKeys = [
        ForeignKey(
            entity = CaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["caseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = Client::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["fileNumber"], unique = true),
        Index(value = ["caseId"]),
        Index(value = ["clientId"]),
        Index(value = ["createdAt"]),
        Index(value = ["color"]),
    ],
)
data class OfficeFile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** رقم مرجعي فريد غير قابل للتكرار */
    val fileNumber: String,
    /** ربط اختياري بقضية */
    val caseId: Long? = null,
    val caseNumber: String = "",
    val caseYear: String = "",
    /** موضوع القضية / الملف */
    val title: String = "",
    val caseType: String = "مدنية",
    val court: String = "",
    /** ربط اختياري بموكل */
    val clientId: Long? = null,
    val clientName: String = "",
    val clientPhone: String = "",
    /** صفة الموكل */
    val capacity: String = "مدعي",
    val opponent: String = "",
    val details: String = "",
    /**
     * لون/وسم الملف:
     * general, red, yellow, green, white, blue, brown, purple, orange, box
     */
    @ColumnInfo(defaultValue = "general") val color: String = "general",
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = createdAt,
)
