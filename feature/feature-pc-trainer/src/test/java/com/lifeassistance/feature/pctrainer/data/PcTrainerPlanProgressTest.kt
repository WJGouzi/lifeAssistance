package com.lifeassistance.feature.pctrainer.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcTrainerPlanProgressTest {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    @Test
    fun progressFor_returnsIndependentProgressPerPlan() {
        val state = PcTrainerState(
            activePlanId = "male_week_activate",
            planProgress = mapOf(
                "male_month_challenge" to PlanProgress(
                    startedDateIso = "2026-12-01",
                    completedDatesIso = (1..12).map { "2026-12-${it.toString().padStart(2, '0')}" }.toSet(),
                    completedRounds = 1,
                    lastCompletedRoundDateIso = "2026-11-30",
                ),
                "male_week_activate" to PlanProgress(
                    startedDateIso = "2026-12-20",
                    completedDatesIso = setOf("2026-12-20", "2026-12-21", "2026-12-22"),
                    completedRounds = 0,
                ),
            ),
        )

        val monthProgress = state.progressFor("male_month_challenge")
        val weekProgress = state.progressFor("male_week_activate")

        assertEquals(12, monthProgress.completedDaysFor(30))
        assertEquals(1, monthProgress.completedRounds)
        assertFalse(monthProgress.isCurrentRoundCompleted(30))

        assertEquals(3, weekProgress.completedDaysFor(14))
        assertEquals(0, weekProgress.completedRounds)
    }

    @Test
    fun progressFor_migratesLegacyActivePlanFieldsWhenMapMissing() {
        val state = PcTrainerState(
            activePlanId = "male_month_challenge",
            planStartDateIso = "2026-12-10",
            completedDatesIso = setOf(
                "2026-12-01", // before start -> ignored for current round
                "2026-12-10",
                "2026-12-11",
                "2026-12-12",
            ),
        )

        val migrated = state.progressFor("male_month_challenge")
        assertEquals("2026-12-10", migrated.startedDateIso)
        assertEquals(3, migrated.completedDaysFor(30))
        assertEquals(3, state.trainedDaysCount)
        assertEquals(0, state.progressFor("male_beginner").completedDaysCount)
    }

    @Test
    fun planProgress_detectsRoundCompletionAndCapsCount() {
        val dates = (1..9).map { "2026-12-0$it" }.toSet()
        val progress = PlanProgress(
            startedDateIso = "2026-12-01",
            completedDatesIso = dates,
            completedRounds = 2,
            lastCompletedRoundDateIso = "2026-12-09",
        )

        assertTrue(progress.isCurrentRoundCompleted(7))
        assertEquals(7, progress.completedDaysFor(7))
        assertEquals(2, progress.completedRounds)
    }

    @Test
    fun serialization_preservesMultiRoundHistoryAndReadsLegacyJson() {
        val legacyRaw = """
            {
              "activePlanId": "male_month_challenge",
              "planStartDateIso": "2026-12-01",
              "completedDatesIso": ["2026-12-01", "2026-12-02"]
            }
        """.trimIndent()
        val legacyParsed = json.decodeFromString<PcTrainerState>(legacyRaw)
        assertEquals(2, legacyParsed.progressFor("male_month_challenge").completedDaysFor(30))
        assertTrue(legacyParsed.trainingHistory.isEmpty())

        val modern = PcTrainerState(
            activePlanId = "male_beginner",
            planProgress = mapOf(
                "male_beginner" to PlanProgress(
                    startedDateIso = "2026-12-20",
                    completedDatesIso = (20..26).map { "2026-12-$it" }.toSet(),
                    completedRounds = 2,
                    lastCompletedRoundDateIso = "2026-12-26",
                )
            ),
            trainingHistory = listOf(
                TrainingHistoryRecord(
                    planId = "male_beginner",
                    planName = "零基础",
                    roundNumber = 2,
                    dayNumber = 7,
                    dateIso = "2026-12-26",
                    rpeLabel = "刚刚好",
                    completedRound = true,
                )
            ),
        )
        val roundTripped = json.decodeFromString<PcTrainerState>(json.encodeToString(modern))
        assertEquals(2, roundTripped.progressFor("male_beginner").completedRounds)
        assertEquals(1, roundTripped.trainingHistory.size)
        assertTrue(roundTripped.trainingHistory.single().completedRound)
    }
}
