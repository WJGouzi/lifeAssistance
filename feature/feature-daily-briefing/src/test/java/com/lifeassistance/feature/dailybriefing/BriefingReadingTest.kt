package com.lifeassistance.feature.dailybriefing

import java.time.LocalDate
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

    @Test fun eveningWithSameNumberAsMorningIsUnreadUntilViewed() {
        val read = initial.update(morning, viewed = true)
        assertTrue(read.readOn(day))
        val pending = read.update(evening, viewed = false)
        assertFalse(pending.readOn(day))
        assertEquals(pending, pending.update(morning, viewed = true))
        assertEquals(pending, pending.update(morning.copy(date = day.minusDays(1)), viewed = true))
        assertTrue(pending.update(evening, viewed = true).readOn(day))
    }

    @Test fun delayedDeliveriesAndHistoryNeverReopenReadIssues() {
        val read = initial.update(evening, viewed = true)
        assertEquals(read, read.update(evening, viewed = false))
        assertEquals(read, read.update(morning, viewed = false))
        assertEquals(read, read.update(morning, viewed = true))
        assertFalse(read.update(evening.copy(issue = 38), viewed = false).readOn(day))
        assertFalse(read.readOn(day.plusDays(1)))
        assertFalse(initial.readOn(day))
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
