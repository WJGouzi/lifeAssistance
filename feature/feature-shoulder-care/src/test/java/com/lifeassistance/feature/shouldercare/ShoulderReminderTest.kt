package com.lifeassistance.feature.shouldercare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoulderReminderTest {
    private val slot = ShoulderReminder("test", "自定义标题", 10, 30, true)

    @Test fun allMinutesKeepTheirExistingIdsOutsidePcRange() {
        for (minute in 0 until 1440) {
            val code = slot.copy(hour = minute / 60, minute = minute % 60).requestCode
            assertEquals(31000 + minute, code)
            assertTrue(isShoulderRequest(code))
        }
        for (code in listOf(1001, 2000, 3439, 30999, 32440)) assertFalse(isShoulderRequest(code))
    }

    @Test fun ignoresHiddenDisabledDeletedAndMovedSlots() {
        val code = slot.requestCode
        assertEquals(slot, listOf(slot).activeSlot(code, false))
        assertNull(listOf(slot).activeSlot(code, true))
        assertNull(emptyList<ShoulderReminder>().activeSlot(code, false))
        assertNull(listOf(slot.copy(enabled = false)).activeSlot(code, false))
        assertNull(listOf(slot.copy(hour = 11)).activeSlot(code, false))
    }

    @Test fun privacyMasksBothCustomTitleAndActivity() {
        assertEquals(slot.title, slot.notification(false).title)
        assertEquals("肩颈活动提醒", slot.copy(title = "").notification(false).title)
        val content = slot.notification(true)
        assertEquals("neck_shoulder_care", content.toolId)
        assertEquals("生活助手", content.title)
        assertFalse(content.body.contains("肩颈"))
        assertFalse(content.body.contains(slot.title))
    }
}
