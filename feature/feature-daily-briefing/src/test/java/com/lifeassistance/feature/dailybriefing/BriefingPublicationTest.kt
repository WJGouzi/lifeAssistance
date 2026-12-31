package com.lifeassistance.feature.dailybriefing

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BriefingPublicationTest {
    private val start = Instant.parse("2026-12-20T00:17:00Z").toEpochMilli()
    private val morning = BriefingSlot(BriefingEdition.MORNING, start)
    private val now = start + 6 * 60_000
    private val settings = """{"times":["08:17","21:30"]}"""
    private val ready = """{"morning":{"issue":37,"date":"2026-12-20","scheduledAt":$start,
        "assembledAt":${now - 1000},"publishedAt":$now,"file":"2026-12-20_0823.html"}}"""

    @Test fun onlyVerifiedIssueForTheSameDayEditionAndScheduleIsReady() {
        assertEquals(Publication.Ready(37, "2026-12-20_0823.html", now - 1000, now), morning.publication(ready, now))
        listOf("{}", ready.replace("morning", "evening"), ready.replace("12-20", "12-19"),
            ready.replace(start.toString(), (start + 60_000).toString()),
            ready.replace("publishedAt", "notPublished"), ready.replace("assembledAt", "notAssembled"),
            ready.replace((now - 1000).toString(), (now + 1000).toString()),
            ready.replace("_0823", "_2600"), ready.replace("_0823", "/../0823"),
            ready.replace("2026-12-20_0823.html", "https://example.org/issue.html")
        ).forEach { assertEquals(Publication.Pending, morning.publication(it, now)) }
    }

    @Test fun cancelledOrExpiredSlotsDoNotSend() {
        val skipped = """{"morning":{"date":"2026-12-20","scheduledAt":$start,"skipped":true}}"""
        assertEquals(Publication.Skipped, morning.publication(skipped, now))
        assertEquals(Publication.Skipped, morning.publication(ready, start + checkWindowMs))
    }

    @Test fun schedulesUseBeijingTimeAndKeepUnfinishedWindowOverMidnight() {
        assertEquals(morning, briefingSlots(settings, start - 1000).first())
        assertEquals(morning, briefingSlots(settings, now).first())
        assertEquals(morning.tomorrow(), briefingSlots(settings, start + checkWindowMs).first())
        val midnight = Instant.parse("2026-12-20T16:00:00Z").toEpochMilli()
        val late = briefingSlots(settings.replace("21:30","23:59"), midnight).last()
        assertEquals(midnight - 60_000, late.start)
        assertEquals("2026-12-20", late.date.toString())
    }

    @Test fun wrongEditionIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { briefingSlots(settings.replace("21:30", "15:30"), now) }
    }
}
