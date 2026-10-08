package com.josephlawyer.app.office.viewmodel

import android.app.Application
import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.formatCaseNumber

/**
 * عمليات كتابة الأعمال الإدارية والتنبيه المرتبط بكل مهمة.
 * منقولة حرفيًا من [AppViewModel] ضمن تجزئة الملف، والسلوك كما هو تمامًا.
 */
internal class AdminTaskWriteOps(
    private val repo: Repository,
    private val app: Application,
    private val toast: (String) -> Unit,
) {
        /**
     * حفظ مهمة إدارية جديدة أو تعديل مهمة موجودة.
     * عند تحديد تاريخ استحقاق، يُنشأ تنبيه مرتبط بالمهمة في قائمة التنبيهات تلقائيًا
     * (يُحذف عند حذف المهمة بفضل CASCADE، ويُحدَّث عند تعديل تاريخ الاستحقاق).
     */
    suspend fun saveAdminTask(t: AdminTask) {
        val oldTask = if (t.id != 0L) repo.adminTaskDao.byIdOnce(t.id) else null

        // upsert: تعديل المهمة في مكانها دون REPLACE — REPLACE كان يحذف المهمة القديمة
        // فيُشغّل CASCADE ويحذف التنبيه المرتبط بها (alerts.adminTaskId) مع كل تعديل.
        val taskId = repo.adminTaskDao.upsert(t)
        val savedTask = t.copy(id = taskId)

        // حذف التنبيه القديم المرتبط بهذه المهمة إن وُجد (سيُعاد إنشاؤه إذا كان التاريخ لا يزال صالحًا)
        val existingAlert = repo.alertDao.byAdminTaskOnce(taskId)
        if (existingAlert != null) {
            NotificationHelper.cancelAlertNotification(app, existingAlert.id)
            repo.alertDao.delete(existingAlert)
        }

        // إنشاء تنبيه جديد للمهمة إذا كان لها تاريخ استحقاق ولم تكن منجزة
        if (savedTask.dueDate > 0L && !savedTask.done) {
            val case = savedTask.caseId?.let { repo.caseDao.byIdOnce(it) }
            val desc = case?.let { "${formatCaseNumber(it.caseNumber, it.caseYear)} - ${it.title}" } ?: savedTask.description
            val alert = Alert(
                title = savedTask.title,
                description = desc,
                date = savedTask.dueDate,
                caseId = savedTask.caseId,
                type = "عمل إداري",
                adminTaskId = taskId,
            )
            val alertId = repo.alertDao.insert(alert)
            val savedAlert = alert.copy(id = alertId)
            val (reminderHour, reminderMinute) = NotificationHelper.readReminderTime(app)
            val notifyTime = NotificationHelper.computeNotifyTime(savedAlert.date, reminderHour, reminderMinute)
            if (notifyTime > System.currentTimeMillis()) {
                NotificationHelper.scheduleAlertNotification(app, savedAlert)
            }
        }

        toast("تم حفظ المهمة")
    }

    suspend fun toggleAdminTask(t: AdminTask) {
        val newDone = !t.done
        // تسجيل وقت الإنجاز عند التعليم كمنجزة، وتصفيره عند إلغاء الإنجاز
        val completedAt = if (newDone) System.currentTimeMillis() else 0L
        repo.adminTaskDao.update(t.copy(done = newDone, completedAt = completedAt))
        // مزامنة حالة التنبيه المرتبط بالمهمة
        val linkedAlert = repo.alertDao.byAdminTaskOnce(t.id)
        if (linkedAlert != null) {
            repo.alertDao.update(linkedAlert.copy(done = newDone, completedAt = completedAt))
            if (newDone) {
                NotificationHelper.cancelAlertNotification(app, linkedAlert.id)
            } else {
                val (reminderHour, reminderMinute) = NotificationHelper.readReminderTime(app)
                val notifyTime = NotificationHelper.computeNotifyTime(linkedAlert.date, reminderHour, reminderMinute)
                if (notifyTime > System.currentTimeMillis()) {
                    NotificationHelper.scheduleAlertNotification(app, linkedAlert.copy(done = false))
                }
            }
        }
    }

    suspend fun deleteAdminTask(t: AdminTask) {
        // إلغاء إشعار التنبيه المرتبط (سيُحذف تلقائيًا من قاعدة البيانات بفضل CASCADE)
        val linkedAlert = repo.alertDao.byAdminTaskOnce(t.id)
        if (linkedAlert != null) {
            NotificationHelper.cancelAlertNotification(app, linkedAlert.id)
        }
        repo.adminTaskDao.delete(t)
        toast("تم حذف المهمة")
    }

}
