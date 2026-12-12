package com.lifeassistance.feature.shouldercare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoulderCareTimelineTest {

    @Test
    fun allNineLessonsHaveTailoredDosages() {
        assertEquals(9, ShoulderCareCatalog.lessons.size)
        assertEquals(6, ShoulderCareCatalog.lessonById("chin").reps)
        assertEquals(8, ShoulderCareCatalog.lessonById("turn").reps)
        assertTrue(ShoulderCareCatalog.lessonById("turn").bilateral)
        assertEquals(5, ShoulderCareCatalog.lessonById("chest").reps)
        assertEquals(8, ShoulderCareCatalog.lessonById("wall").reps)
    }

    @Test
    fun plansProduceRealisticDurations() {
        val neckMins = ShoulderCareCatalog.estimatedMinutes(ShoulderCareCatalog.planById("neck"))
        val frontMins = ShoulderCareCatalog.estimatedMinutes(ShoulderCareCatalog.planById("front"))
        val balancedMins = ShoulderCareCatalog.estimatedMinutes(ShoulderCareCatalog.planById("balanced"))

        assertTrue("Neck plan should be 8-12 mins, was $neckMins", neckMins in 8..12)
        assertTrue("Front plan should be 6-10 mins, was $frontMins", frontMins in 6..10)
        assertTrue("Balanced plan should be 13-17 mins, was $balancedMins", balancedMins in 13..17)
    }

    @Test
    fun bilateralLessonsAlternateSides() {
        val timeline = ShoulderCareCatalog.buildTimeline(ShoulderCareCatalog.planById("neck"))
        val turnMoves = timeline.filter { it.lessonId == "turn" && it.type == ShoulderPhaseType.MOVE && it.setIndex == 1 }
        assertEquals(8, turnMoves.size)
        assertEquals(listOf(1, -1, 1, -1, 1, -1, 1, -1), turnMoves.map { it.side })
    }
}
