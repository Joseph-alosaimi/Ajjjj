package com.josephlawyer.app

import com.josephlawyer.app.core.util.NotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/** إصلاح 7: اختبار حساب وقت التنبيه (المنطق الحرج لجدولة الإشعارات). */
class NotificationTimeTest {

    @Test
    fun notifyTimeUsesReminderHourOnEventDay() {
        val event = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 15, 13, 45, 30)
            set(Calendar.MILLISECOND, 250)
        }.timeInMillis
        val notify = NotificationHelper.computeNotifyTime(event, 8, 30)
        val cal = Calendar.getInstance().apply { timeInMillis = notify }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.MARCH, cal.get(Calendar.MONTH))
        assertEquals(15, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
        assertEquals(0, cal.get(Calendar.SECOND))
        assertEquals(0, cal.get(Calendar.MILLISECOND))
    }
}
