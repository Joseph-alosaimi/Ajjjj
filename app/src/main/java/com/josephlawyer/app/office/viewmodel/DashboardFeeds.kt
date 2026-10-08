package com.josephlawyer.app.office.viewmodel

import com.josephlawyer.app.core.data.Repository
import com.josephlawyer.app.core.data.Session
import com.josephlawyer.app.core.util.AppClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/**
 * ===================== تجزئة AppViewModel: تدفّقات لوحة التحكم =====================
 *
 * جلسات اليوم/الأسبوع/الشهر وعدّادات الشارات، منقولة حرفيًا من [AppViewModel]
 * مع الحفاظ على نفس نمط stateIn(WhileSubscribed(5000)) الذي يمنع فقدان موضع
 * التمرير عند العودة من شاشة التفاصيل (انظر الشرح المفصّل أدناه).
 */
internal class DashboardFeeds(
    private val repo: Repository,
    private val scope: CoroutineScope,
) {
        private val DAY_MS = 86_400_000L

    @OptIn(ExperimentalCoroutinesApi::class)
    val todaySessions: StateFlow<List<Session>> = AppClock.dayTick
        .flatMapLatest { start -> repo.sessionDao.upcomingBetween(start, start + DAY_MS - 1L) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val todayNextDates: StateFlow<List<Session>> = AppClock.dayTick
        .flatMapLatest { start -> repo.sessionDao.upcomingNextDates(start, start + DAY_MS - 1L) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    // الأسبوع التالي بعد اليوم: من الغد حتى نهاية اليوم السابع بعد الغد.
    @OptIn(ExperimentalCoroutinesApi::class)
    val upcomingWeekSessions: StateFlow<List<Session>> = AppClock.dayTick
        .flatMapLatest { start -> repo.sessionDao.upcomingBetween(start + DAY_MS, start + 8L * DAY_MS - 1L) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val upcomingWeekNextDates: StateFlow<List<Session>> = AppClock.dayTick
        .flatMapLatest { start -> repo.sessionDao.upcomingNextDates(start + DAY_MS, start + 8L * DAY_MS - 1L) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    // بقية الشهر بعد نهاية نافذة الأسبوع (حتى 30 يومًا من بداية اليوم).
    @OptIn(ExperimentalCoroutinesApi::class)
    val upcomingMonthSessions: StateFlow<List<Session>> = AppClock.dayTick
        .flatMapLatest { start ->
            repo.sessionDao.upcomingBetween(start + 8L * DAY_MS, start + 31L * DAY_MS - 1L)
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val upcomingMonthNextDates: StateFlow<List<Session>> = AppClock.dayTick
        .flatMapLatest { start ->
            repo.sessionDao.upcomingNextDates(start + 8L * DAY_MS, start + 31L * DAY_MS - 1L)
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    // === عدّ التنبيهات المستحقة (فقط القادمة, لا السابقة) ===
    fun dueAlertsCount(from: Long, until: Long): Flow<Int> = repo.alertDao.countDue(from, until)

    // === عدّ الأعمال الإدارية غير المنجزة (لشارة تبويب الأعمال الإدارية) ===
    fun pendingAdminTasksCount(): Flow<Int> = repo.adminTaskDao.countPending()
}
