package com.lifeassistance.feature.dailybriefing

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefingReadingTest {
    private val day = LocalDate.parse("2026-12-20")
    private val morning = BriefingIssue(day, BriefingEdition.MORNING, 37)
    private val evening = morning.copy(edition = BriefingEdition.EVENING)
    private val initial = BriefingReading(null, null)
    private val morningAt = day.atTime(LocalTime.of(8, 30)).atZone(briefingZone).toInstant().toEpochMilli()
    private val eveningAt = day.atTime(LocalTime.of(19, 0)).atZone(briefingZone).toInstant().toEpochMilli()

    @Test fun eveningWithSameNumberAsMorningIsUnreadUntilViewed() {
        val read = initial.update(morning, viewed = true, scheduledAt = morningAt)
        assertFalse(read.unread)
        assertNull(read.badge(day))
        val pending = read.update(evening, viewed = false, scheduledAt = eveningAt)
        assertTrue(pending.unread)
        assertEquals("今天 19:00", pending.badge(day))
        assertEquals("昨天 19:00", pending.badge(day.plusDays(1)))
        assertEquals("12月20日 19:00", pending.badge(day.plusDays(2)))
        assertEquals(pending, pending.update(morning, viewed = true))
        assertEquals(pending, pending.update(morning.copy(date = day.minusDays(1)), viewed = true))
        assertNull(pending.update(evening, viewed = true).badge(day))
    }

    @Test fun delayedDeliveriesAndHistoryNeverReopenReadIssues() {
        val read = initial.update(evening, viewed = true, scheduledAt = eveningAt)
        assertEquals(read, read.update(evening, viewed = false))
        assertEquals(read, read.update(morning, viewed = false))
        assertEquals(read, read.update(morning, viewed = true))
        assertEquals("今天晚报", read.update(evening.copy(issue = 38), viewed = false).badge(day))
        assertNull(read.badge(day.plusDays(1)))
        assertNull(initial.badge(day))
    }

    @Test fun viewingWithoutScheduledAtKeepsExistingTimestamp() {
        val pending = initial.update(evening, viewed = false, scheduledAt = eveningAt)
        assertEquals("今天 19:00", pending.badge(day))
        val read = pending.update(evening, viewed = true)
        assertNull(read.badge(day))
        assertEquals(eveningAt, read.latestAt)
    }

    @Test fun validateSiteIdentity() {
        assertEquals(evening, BriefingIssue.parse("2026-12-20#37#evening"))
        assertEquals(morning, BriefingIssue.parse(morning.key))
        listOf(null, "", "2026-12-20", "2026-12-32#37#evening", "2026-12-20#0#morning",
            "2026-12-20#37#other", "2026-12-20#888888888888#evening").forEach {
            assertNull(BriefingIssue.parse(it))
        }
    }
}
