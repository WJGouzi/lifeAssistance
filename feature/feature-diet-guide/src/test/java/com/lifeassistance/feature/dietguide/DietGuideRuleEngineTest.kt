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

    @Test
    fun highPurineAndAlcoholDishesAreBlockedForMatchingGoals() {
        val liverDish = DietGuideCatalog.FALLBACK_RECIPES.first().copy(
            id = "bad-purine",
            title = "爆炒猪肝",
            ingredients = listOf(DietIngredient("猪肝", "200g")),
        )
        val wineDish = DietGuideCatalog.FALLBACK_RECIPES.first().copy(
            id = "bad-alcohol",
            title = "啤酒鸭",
            ingredients = listOf(DietIngredient("啤酒", "300ml")),
        )
        val profile = DietProfile(goals = listOf("控嘌呤/高尿酸", "脂肪肝防护"))

        assertFalse(DietRuleEngine.isAllowed(liverDish, profile))
        assertFalse(DietRuleEngine.isAllowed(wineDish, profile))
    }

    @Test
    fun mealBalanceCoversProteinAndVegetableAcrossThreeDishes() {
        val profile = DietProfile(goals = listOf("控嘌呤/高尿酸"))
        val plan = DietRuleEngine.buildDayPlan(
            today = today,
            recipes = DietGuideCatalog.FALLBACK_RECIPES,
            profile = profile,
            recentDishDates = emptyMap(),
        )
        val lunchRecipes = plan.lunchIds.map { id -> DietGuideCatalog.FALLBACK_RECIPES.first { it.id == id } }
        val balance = FoodNutrientTable.evaluateMealBalance(lunchRecipes, profile)

        assertTrue(FoodCategory.PROTEIN in balance.coveredCategories)
        assertTrue(FoodCategory.VEGETABLE in balance.coveredCategories)
        assertTrue(balance.allScreened)
    }

    @Test
    fun nhcSouthwestRecipesArePresent() {
        assertTrue(DietGuideCatalog.FALLBACK_RECIPES.any { it.sourceLabel == "卫健委食养指南示例" })
        assertTrue(DietGuideCatalog.FALLBACK_RECIPES.size >= 55)
    }

    @Test
    fun allThirteenOfficialSourcesAreIncludedAndReferenced() {
        assertEquals(13, DietGuideCatalog.SOURCES.size)
        val referenced = DietGuideCatalog.DEFAULT_KNOWLEDGE.flatMap { it.cites }.toSet()
        for (id in 1..13) {
            assertTrue("Source [$id] should be referenced in knowledge", id in referenced)
        }
    }
}
