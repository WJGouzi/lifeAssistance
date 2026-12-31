package com.lifeassistance.feature.dailybriefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class BriefingScheduleTest {
    @Test
    fun onlyTrustedBriefingPagesCanOpenThePicker() {
        assertTrue(isBriefingOrigin(latestBriefingUrl))
        assertTrue(isBriefingOrigin("${latestBriefingUrl}evening.html"))
        listOf(
            "http://briefing.wjlhm.top/",
            "https://briefing.wjlhm.top:8000/",
            "https://briefing.wjlhm.top.example.org/",
            "https://briefing.wjlhm.top@example.org/",
            "https://example.org@briefing.wjlhm.top/",
            "about:blank",
        ).forEach { assertFalse(isBriefingOrigin(it)) }
    }

    @Test
    fun matchesOnlyKnownFieldsAndValidClockTimes() {
        assertEquals(
            BriefingTimeRequest(BriefingEdition.MORNING, LocalTime.of(8, 17)),
            briefingTimeRequest("briefing:pushTime1", "08:17"),
        )
        assertEquals(
            BriefingTimeRequest(BriefingEdition.EVENING, LocalTime.of(21, 30)),
            briefingTimeRequest("briefing:pushTime2", "21:30"),
        )
        assertNull(briefingTimeRequest("briefing:pushTime3", "09:00"))
        listOf(null, "", "8:00", "24:00", "03:60", "15:59:00", "08:17\n").forEach {
            assertNull(briefingTimeRequest("briefing:pushTime1", it))
        }
    }

    @Test
    fun minutePrecisionAndEditionBoundaryMatchTheScheduler() {
        for (minute in 0 until 24 * 60) {
            val time = LocalTime.of(minute / 60, minute % 60)
            val morning = time.hour < 16
            val valid = if (morning) BriefingEdition.MORNING else BriefingEdition.EVENING
            val invalid = if (morning) BriefingEdition.EVENING else BriefingEdition.MORNING
            assertNull(valid.validationError(time))
            assertNotNull(invalid.validationError(time))
            assertEquals(time, briefingTimeRequest("briefing:pushTime1", time.toString())?.initialTime)
        }
    }
}
