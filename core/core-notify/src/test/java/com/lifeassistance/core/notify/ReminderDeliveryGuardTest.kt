package com.lifeassistance.core.notify

import java.io.Closeable
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ReminderDeliveryGuardTest {
    private class Handler(private val codes: IntRange) : ToolReminderHandler {
        var scheduled = 0
        override fun handles(requestCode: Int) = requestCode in codes
        override suspend fun currentDaysMask() = ReminderRepeatSchedule.ALL_DAYS_MASK
        override fun beginDelivery(requestCode: Int, scheduledAtMillis: Long?) = Closeable {}
        override suspend fun isReminderEnabled(requestCode: Int) = true
        override suspend fun resolveNotificationContent(requestCode: Int, label: String) = null
        override suspend fun rescheduleAllReminders() { scheduled++ }
    }

    private val pc = Handler(1001..1003)
    private val shoulder = Handler(31000..32439)
    private val guard = ReminderDeliveryGuard(setOf(pc, shoulder))

    @Test fun dispatchesOnlyToUniqueOwner() {
        assertSame(pc, guard.handlerFor(1001))
        assertSame(shoulder, guard.handlerFor(31630))
        assertNull(guard.handlerFor(-1))
        assertNull(ReminderDeliveryGuard(setOf(shoulder, Handler(31000..31002))).handlerFor(31000))
    }

    @Test fun bootAndUpgradeRescheduleEachToolOnce() = runBlocking {
        guard.rescheduleAllReminders()
        assertEquals(1, pc.scheduled)
        assertEquals(1, shoulder.scheduled)
    }

    @Test fun repeatMasksUseMondayFirstIncludingSunday() {
        val days = java.util.Calendar.SUNDAY..java.util.Calendar.SATURDAY
        for (day in days) {
            assertEquals(day in 2..6, ReminderRepeatSchedule.matchesCalendarDay(31, day))
            assertEquals(day == 1, ReminderRepeatSchedule.matchesCalendarDay(64, day))
        }
    }
}
