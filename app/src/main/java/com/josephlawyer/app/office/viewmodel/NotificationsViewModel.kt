package com.josephlawyer.app.office.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.josephlawyer.app.core.data.AdminTask
import com.josephlawyer.app.core.data.Alert
import com.josephlawyer.app.core.data.CaseEntity
import com.josephlawyer.app.core.data.Client
import com.josephlawyer.app.core.data.LawyerSettings
import com.josephlawyer.app.core.di.AppContainer
import com.josephlawyer.app.core.util.AppClock
import com.josephlawyer.app.core.util.NotificationHelper
import com.josephlawyer.app.core.util.formatCaseNumber
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel متخصص بعمليات التنبيهات (Notifications/Alerts) والأعمال الإدارية.
 * يفصل منطق التنبيهات عن [AppViewModel]، ويشمل الفلترة، التقسيم، الحفظ،
 * التبديل، الحذف، وإعادة جدولة الإشعارات.
 */
class NotificationsViewModel(app: Application) : AndroidViewModel(app) {

    private val app: Application get() = getApplication()
    private val repo = AppContainer.get(app).officeRepository

    val alertDraft = AlertFormState()
    val adminTaskDraft = AdminTaskFormState()

    fun clearDraftAlert() = alertDraft.clear()
    fun clearDraftAdminTask() = adminTaskDraft.clear()

    val alerts: StateFlow<List<Alert>> = repo.alertDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminTasks: StateFlow<List<AdminTask>> = repo.adminTaskDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cases: StateFlow<List<CaseEntity>> = repo.caseDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clients: StateFlow<List<Client>> = repo.clientDao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // عدّ التنبيهات المستحقة (فقط القادمة, لا السابقة)
    fun dueAlertsCount(from: Long, until: Long): Flow<Int> = repo.alertDao.countDue(from, until)

    // عدّ الأعمال الإدارية غير المنجزة (لشارة تبويب الأعمال الإدارية)
    fun pendingAdminTasksCount(): Flow<Int> = repo.adminTaskDao.countPending()

    fun adminTasksByCase(caseId: Long): Flow<List<AdminTask>> = repo.adminTaskDao.byCase(caseId)

    private fun startOfTodayMillis(): Long = AppClock.startOfDay(System.currentTimeMillis())

    // التنبيهات مع تقسيم صفحات وفلترة على مستوى قاعدة البيانات
    private val _alertFilter = MutableStateFlow("الكل")
    private val _alertPageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastAlertCount = 0

    fun setAlertFilter(f: String) {
        if (_alertFilter.value != f) {
            _alertFilter.value = f
            _alertPageLimit.value = PAGE_SIZE
        }
    }

    fun loadMoreAlerts() {
        if (lastAlertCount >= _alertPageLimit.value) {
            _alertPageLimit.value += PAGE_SIZE
        }
    }

    val pagedAlerts: Flow<List<Alert>> =
        combine(_alertFilter, _alertPageLimit, repo.alertDao.all()) { filter, limit, allAlerts ->
            val now = startOfTodayMillis()
            allAlerts.asSequence()
                .filter { alert ->
                    when (filter) {
                        "منجزة" -> alert.done
                        "قادمة" -> !alert.done && alert.date >= now
                        "فائتة" -> !alert.done && alert.date in 1..(now - 1)
                        else -> true
                    }
                }
                .sortedWith(compareByDescending<Alert> { it.date }.thenByDescending { it.createdAt }.thenByDescending { it.id })
                .take(limit)
                .toList()
        }.onEach { lastAlertCount = it.size }

    suspend fun alertsForExport(filter: String): List<Alert> {
        val all = repo.alertDao.allOnce()
        val now = startOfTodayMillis()
        return when (filter) {
            "منجزة" -> all.filter { it.done }
            "قادمة" -> all.filter { !it.done && it.date >= now }
            "فائتة" -> all.filter { !it.done && it.date in 1..(now - 1) }
            else -> all
        }.sortedWith(compareByDescending<Alert> { it.date }.thenByDescending { it.createdAt }.thenByDescending { it.id })
    }

    // الأعمال الإدارية مع تقسيم صفحات وفلترة
    private val _adminFilter = MutableStateFlow("الكل")
    private val _adminPageLimit = MutableStateFlow(PAGE_SIZE)
    @Volatile private var lastAdminCount = 0

    fun setAdminFilter(f: String) {
        if (_adminFilter.value != f) {
            _adminFilter.value = f
            _adminPageLimit.value = PAGE_SIZE
        }
    }

    fun loadMoreAdminTasks() {
        if (lastAdminCount >= _adminPageLimit.value) {
            _adminPageLimit.value += PAGE_SIZE
        }
    }

    val pagedAdminTasks: Flow<List<AdminTask>> =
        combine(_adminFilter, _adminPageLimit, repo.adminTaskDao.all()) { filter, limit, allTasks ->
            allTasks.asSequence()
                .filter { task ->
                    when (filter) {
                        "منجزة" -> task.done
                        "غير منجزة" -> !task.done
                        else -> true
                    }
                }
                .sortedWith(compareByDescending<AdminTask> { it.dueDate }.thenByDescending { it.createdAt }.thenByDescending { it.id })
                .take(limit)
                .toList()
        }.onEach { lastAdminCount = it.size }

    suspend fun adminTasksForExport(filter: String): List<AdminTask> {
        val all = repo.adminTaskDao.allOnce()
        return when (filter) {
            "منجزة" -> all.filter { it.done }
            "غير منجزة" -> all.filter { !it.done }
            else -> all
        }.sortedWith(compareByDescending<AdminTask> { it.dueDate }.thenByDescending { it.createdAt }.thenByDescending { it.id })
    }

    private suspend fun noteDataChanged() {
        LawyerSettings.markDataChanged(app)
    }

    fun saveAlert(a: Alert) = viewModelScope.launch {
        // إذا كان تعديلًا لتنبيه موجود، نُلغي إشعاره المجدول القديم أولاً
        if (a.id != 0L) {
            NotificationHelper.cancelAlertNotification(app, a.id)
        }
        val normalized = if (a.date <= 0L) a.copy(date = startOfTodayMillis()) else a
        val alertId = repo.alertDao.upsert(normalized)
        val savedAlert = normalized.copy(id = alertId)
        if (!savedAlert.done) {
            val (reminderHour, reminderMinute) = NotificationHelper.readReminderTime(app)
            val notifyTime = NotificationHelper.computeNotifyTime(savedAlert.date, reminderHour, reminderMinute)
            if (notifyTime > System.currentTimeMillis()) {
                NotificationHelper.scheduleAlertNotification(app, savedAlert)
            }
        }
        noteDataChanged()
        SharedState.toast("تم حفظ التنبيه")
    }

    fun toggleAlert(a: Alert) = viewModelScope.launch {
        val newDone = !a.done
        val completedAt = if (newDone) System.currentTimeMillis() else 0L
        repo.alertDao.update(a.copy(done = newDone, completedAt = completedAt))
        if (newDone) {
            NotificationHelper.cancelAlertNotification(app, a.id)
        } else {
            val (reminderHour, reminderMinute) = NotificationHelper.readReminderTime(app)
            val notifyTime = NotificationHelper.computeNotifyTime(a.date, reminderHour, reminderMinute)
            if (notifyTime > System.currentTimeMillis()) {
                NotificationHelper.scheduleAlertNotification(app, a.copy(done = false))
            }
        }
    }

    fun deleteAlert(a: Alert) = viewModelScope.launch {
        repo.alertDao.delete(a)
        NotificationHelper.cancelAlertNotification(app, a.id)
        noteDataChanged()
        SharedState.toast("تم الحذف")
    }

    fun saveAdminTask(t: AdminTask) = viewModelScope.launch {
        val taskId = repo.adminTaskDao.upsert(t)
        val savedTask = t.copy(id = taskId)

        val existingAlert = repo.alertDao.byAdminTaskOnce(taskId)
        if (existingAlert != null) {
            NotificationHelper.cancelAlertNotification(app, existingAlert.id)
            repo.alertDao.delete(existingAlert)
        }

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

        SharedState.toast("تم حفظ المهمة")
    }

    fun toggleAdminTask(t: AdminTask) = viewModelScope.launch {
        val newDone = !t.done
        val completedAt = if (newDone) System.currentTimeMillis() else 0L
        repo.adminTaskDao.update(t.copy(done = newDone, completedAt = completedAt))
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
        SharedState.toast(if (newDone) "تم إنجاز المهمة" else "تم فتح المهمة")
    }

    fun deleteAdminTask(t: AdminTask) = viewModelScope.launch {
        // إلغاء إشعار التنبيه المرتبط (سيُحذف تلقائيًا من قاعدة البيانات بفضل CASCADE)
        val linkedAlert = repo.alertDao.byAdminTaskOnce(t.id)
        if (linkedAlert != null) {
            NotificationHelper.cancelAlertNotification(app, linkedAlert.id)
        }
        repo.adminTaskDao.delete(t)
        SharedState.toast("تم حذف المهمة")
    }

    /**
     * إعادة جدولة جميع الإشعارات المستقبلية.
     */
    fun rescheduleAllNotifications() = viewModelScope.launch {
        try {
            NotificationHelper.rescheduleAllNotifications(app)
            SharedState.toast("تم تحديث مواعيد التنبيهات")
        } catch (_: Exception) {
            SharedState.toast("فشل تحديث التنبيهات")
        }
    }

    /**
     * إعادة جدولة صامتة — تُستدعى عند عودة المستخدم من إعدادات النظام
     * بعد منح إذن المنبهات الدقيقة.
     */
    fun rescheduleAllNotificationsSilently() = viewModelScope.launch {
        runCatching { NotificationHelper.rescheduleAllNotifications(app) }
    }

    companion object {
        private const val PAGE_SIZE = 20
    }
}