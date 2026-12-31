package com.lifeassistance.feature.dietguide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DietGuideRuleEngineTest {
    private val today = LocalDate.of(2026, 12, 31)

    @Test
    fun restrictionFiltersMatchingIngredientsAndAvoidTags() {
        val fish = DietGuideCatalog.FALLBACK_RECIPES.first { it.title == "清蒸鲈鱼" }
        val lettuce = DietGuideCatalog.FALLBACK_RECIPES.first { it.title == "白灼生菜" }
        val profile = DietProfile(restrictions = listOf("不吃海鲜", "不吃蒜"))

        assertFalse(DietRuleEngine.isAllowed(fish, profile))
        assertFalse(DietRuleEngine.isAllowed(lettuce, profile))
    }

    @Test
    fun cooldownWindowBlocksRecentDaysAndAllowsOlderDishesToReturn() {
        val recent = mapOf(
            "m-sc-1" to today.minusDays(1).toString(),
            "m-sc-2" to today.minusDays(2).toString(),
            "m-sc-3" to today.minusDays(3).toString(),
        )

        assertTrue(DietRuleEngine.isInCooldown("m-sc-1", recent, today))
        assertTrue(DietRuleEngine.isInCooldown("m-sc-2", recent, today))
        assertFalse(DietRuleEngine.isInCooldown("m-sc-3", recent, today))
    }

    @Test
    fun buildDayPlanProducesMultiDishLunchAndDinnerWithoutDuplicates() {
        val profile = DietProfile()
        val plan = DietRuleEngine.buildDayPlan(
            today = today,
            recipes = DietGuideCatalog.FALLBACK_RECIPES,
            profile = profile,
            recentDishDates = emptyMap(),
        )

        assertEquals(1, plan.breakfastIds.size)
        assertEquals(3, plan.lunchIds.size)
        assertEquals(3, plan.dinnerIds.size)
        assertEquals(7, plan.allIds().size)
    }

    @Test
    fun realImagePreferenceScoresHigherThanMissingImage() {
        val base = DietGuideCatalog.FALLBACK_RECIPES.first()
        val withImage = base.copy(id = "with-img", imageUrl = "https://example.com/dish.jpg")
        val withoutImage = base.copy(id = "no-img", imageUrl = "")
        val profile = DietProfile()

        assertTrue(DietRuleEngine.scoreRecipe(withImage, profile) > DietRuleEngine.scoreRecipe(withoutImage, profile))
    }

    @Test
    fun mealDbJsonParsesPhotoIngredientsAndSteps() {
        val sampleJson = """
            {"meals":[{
              "idMeal":"52956",
              "strMeal":"Chicken Congee",
              "strMealThumb":"https://www.themealdb.com/images/media/meals/1529446352.jpg",
              "strInstructions":"Rinse rice well.\nSimmer with chicken until soft.",
              "strIngredient1":"Chicken",
              "strMeasure1":"200g",
              "strIngredient2":"Rice",
              "strMeasure2":"100g"
            }]}
        """.trimIndent()
        val parsed = TheMealDbChineseSource.parseMealDetail(
            raw = sampleJson,
            json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true },
            sourceLabel = "公开菜谱 API",
        )
        assertEquals("mealdb-52956", parsed?.id)
        assertEquals("breakfast", parsed?.mealScope)
        assertEquals("https://www.themealdb.com/images/media/meals/1529446352.jpg", parsed?.imageUrl)
        assertEquals(2, parsed?.ingredients?.size)
        assertEquals(2, parsed?.steps?.size)
    }
}
