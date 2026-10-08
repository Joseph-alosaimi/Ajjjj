package com.josephlawyer.app.core.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import com.josephlawyer.app.office.viewmodel.AppViewModel

/**
 * ساعة مشتركة على مستوى التطبيق تُصدِر الوقت **عند بداية كل دقيقة** و**عند بداية كل يوم** فقط.
 *
 * تحلّ محل عدة مؤقتات مستقلة كانت تعمل في وقت واحد
 * (حلقة كل دقيقة في AppViewModel + مؤقتات Compose في Dashboard وAgenda وAlerts).
 *
 * تُبثّ القيم عبر `stateIn` بسياسة `WhileSubscribed`، فيعمل المؤقّت الوحيد فقط
 * عندما تشترك شاشة أو ViewModel واحد على الأقل، ويتوقّف تلقائيًا عند غياب أي مشترك.
 */
object AppClock {
    private val scope = CoroutineScope(SupervisorJob())

    /**
     * تدفّق الوقت بدقّة الدقيقة: يبعث القيمة الحالية فورًا، ثم ينام حتى بداية
     * الدقيقة التالية تمامًا (لا كل 60 ثانية من لحظة الاشتراك)، ثم يواصل كل دقيقة.
     */
    val minuteTick: StateFlow<Long> = flow {
        while (true) {
            val now = System.currentTimeMillis()
            emit(now)
            val millisIntoMinute = now % 60_000L
            delay(60_000L - millisIntoMinute)
        }
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = System.currentTimeMillis(),
    )

    /**
     * بداية اليوم الحالي (منتصف الليل المحلي). لا يتغيّر إلا عند عبور منتصف الليل،
     * فيُعاد استعلام القوائم اليومية (قادمة/فائتة) دون إعادة حساب كل دقيقة.
     */
    val dayTick: StateFlow<Long> = minuteTick
        .map { startOfDay(it) }
        .distinctUntilChanged()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = startOfDay(System.currentTimeMillis()),
        )

    /** بداية اليوم الحالي (منتصف الليل) بالتوقيت المحلي، لأي لحظة مُعطاة. */
    fun startOfDay(nowMillis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

/** يُعيد الوقت الحالي (بدقّة الدقيقة) من الساعة المشتركة، متزامنًا مع دورة حياة الشاشة. */
@Composable
fun rememberMinuteTick(): State<Long> = AppClock.minuteTick.collectAsStateWithLifecycle()

/** يُعيد بداية اليوم الحالي من الساعة المشتركة، ويتحدّث عند منتصف الليل فقط. */
@Composable
fun rememberDayTick(): State<Long> = AppClock.dayTick.collectAsStateWithLifecycle()
