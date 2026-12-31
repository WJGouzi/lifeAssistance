package com.lifeassistance.feature.shouldercare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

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

    @Test
    fun everyPhaseHasEnoughRoomForNextPreBeatToneAndItsOwnVoice() {
        // Max measured MP3 durations (ms) across lin/zhou/xu bundled assets for each cue category.
        val maxVoiceMsByType = mapOf(
            ShoulderPhaseType.COUNTDOWN to 432L,
            ShoulderPhaseType.MOVE to 1488L,
            ShoulderPhaseType.RETURN to 1152L,
            ShoulderPhaseType.REST to 1008L,
            ShoulderPhaseType.TRANSITION to 1272L,
        )

        for (plan in ShoulderCareCatalog.plans) {
            val phases = ShoulderCareCatalog.buildTimeline(plan)
            phases.forEachIndexed { index, phase ->
                val phaseMs = (phase.seconds * 1000f).roundToInt().toLong()
                val nextToneCue = if (index + 1 < phases.size) phases[index + 1].toneCue else "change"
                val nextToneMs = ShoulderCareCatalog.Timing.toneDurationMs(nextToneCue)
                val toneStart = ShoulderCareCatalog.Timing.preBeatToneStartMs(phaseMs, nextToneMs)
                if (nextToneMs > 0L) {
                    assertTrue(
                        "Plan ${plan.id} phase #$index (${phase.type}) too short ($phaseMs ms) for pre-beat tone $nextToneMs ms",
                        toneStart > 0L,
                    )
                }
                if (phase.voiceCue != null) {
                    val voiceMs = maxVoiceMsByType.getValue(phase.type)
                    val deadline = ShoulderCareCatalog.Timing.speechDeadlineMs(phaseMs, nextToneMs)
                    assertTrue(
                        "Plan ${plan.id} phase #$index (${phase.type}) overflows before next tone: voice=$voiceMs, deadline=$deadline",
                        ShoulderCareCatalog.Timing.canFitVoiceInPhase(0L, voiceMs, deadline),
                    )
                }
            }
        }
    }

    @Test
    fun resumedPhaseSkipsVoiceWhenWindowWouldOverflowNextBeat() {
        val boundaryMs = 1_000L
        val nextToneMs = ShoulderCareCatalog.Timing.toneDurationMs("up") // 140ms
        val deadline = ShoulderCareCatalog.Timing.speechDeadlineMs(boundaryMs, nextToneMs) // 823ms
        assertTrue(ShoulderCareCatalog.Timing.canFitVoiceInPhase(0L, 432L, deadline))
        assertFalse(ShoulderCareCatalog.Timing.canFitVoiceInPhase(500L, 432L, deadline))
    }
}
