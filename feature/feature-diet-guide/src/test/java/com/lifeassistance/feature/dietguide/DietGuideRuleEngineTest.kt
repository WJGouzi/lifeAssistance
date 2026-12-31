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

    @Test
    fun soyProductsWarnInPurineModeAndBlockWhenAvoidSoyIsEnabled() {
        val tofuDish = DietGuideCatalog.FALLBACK_RECIPES.first { it.id == "ex-m-34" } // 丝瓜炒嫩豆腐
        val driedSoyDish = tofuDish.copy(
            id = "test-dried-soy",
            title = "凉拌腐竹豆干",
            ingredients = listOf(DietIngredient("腐竹", "80g"), DietIngredient("豆干", "100g")),
        )

        val purineProfile = DietProfile(goals = listOf("控嘌呤/高尿酸"), restrictions = emptyList())
        val tofuAudit = FoodNutrientTable.evaluateRecipe(tofuDish, purineProfile)
        assertTrue(tofuAudit.blockedReason == null)
        assertTrue(tofuAudit.warnings.any { it.contains("急性发作期") })
        assertTrue(tofuAudit.statusBadge.contains("留意提示"))

        val driedAudit = FoodNutrientTable.evaluateRecipe(driedSoyDish, purineProfile)
        assertTrue(driedAudit.warnings.any { it.contains("干豆/浓缩豆制品") })

        val strictSoyProfile = DietProfile(goals = listOf("控嘌呤/高尿酸"), restrictions = listOf("不吃豆制品"))
        assertFalse(DietRuleEngine.isAllowed(tofuDish, strictSoyProfile))
        assertFalse(DietRuleEngine.isAllowed(driedSoyDish, strictSoyProfile))
    }

    @Test
    fun allRemainingHealthGoalsEmitBlocksOrWarnings() {
        val base = DietGuideCatalog.FALLBACK_RECIPES.first()

        // 养胃易消化：硬拦截辛辣，提醒生冷/难消化
        val spicyDish = base.copy(id = "t-spicy", title = "麻辣香锅", ingredients = listOf(DietIngredient("小米辣", "10g")))
        val coldDish = base.copy(id = "t-cold", title = "凉拌黄瓜", ingredients = listOf(DietIngredient("黄瓜", "200g")))
        val stomachProfile = DietProfile(goals = listOf("养胃易消化"), restrictions = emptyList())
        assertFalse(DietRuleEngine.isAllowed(spicyDish, stomachProfile))
        assertTrue(FoodNutrientTable.evaluateRecipe(coldDish, stomachProfile).warnings.any { it.contains("生冷") })

        // 控糖 & 减脂：硬拦截添加糖，提醒精制主食
        val sugarDish = base.copy(id = "t-sugar", title = "糖醋排骨", ingredients = listOf(DietIngredient("白糖", "30g")))
        val congeeDish = base.copy(id = "t-congee", title = "白米粥", ingredients = listOf(DietIngredient("白米粥", "300g")))
        val sugarProfile = DietProfile(goals = listOf("控糖", "减脂减肥"), restrictions = emptyList())
        assertFalse(DietRuleEngine.isAllowed(sugarDish, sugarProfile))
        assertTrue(FoodNutrientTable.evaluateRecipe(congeeDish, sugarProfile).warnings.any { it.contains("精制主食") })

        // 控盐/高血压：提醒高钠调味
        val saltyDish = base.copy(id = "t-salty", title = "榨菜炒肉", ingredients = listOf(DietIngredient("榨菜", "50g")))
        val saltProfile = DietProfile(goals = listOf("控盐/高血压"), restrictions = emptyList())
        assertTrue(FoodNutrientTable.evaluateRecipe(saltyDish, saltProfile).warnings.any { it.contains("高钠") })

        // 增肌高蛋白：纯素无蛋白提醒补蛋白
        val vegOnlyDish = base.copy(id = "t-veg", title = "清炒西兰花", ingredients = listOf(DietIngredient("西兰花", "200g")))
        val muscleProfile = DietProfile(goals = listOf("增肌高蛋白"), restrictions = emptyList())
        assertTrue(FoodNutrientTable.evaluateRecipe(vegOnlyDish, muscleProfile).warnings.any { it.contains("优质蛋白偏少") })
    }

    @Test
    fun riskLevelsAndRegionTiersWorkAsDesigned() {
        val base = DietGuideCatalog.FALLBACK_RECIPES.first()
        val sproutDish = base.copy(
            id = "t-sprout",
            region = "西南地区",
            title = "清炒黄豆芽",
            ingredients = listOf(DietIngredient("黄豆芽", "200g")),
        )
        val driedSoyDish = base.copy(
            id = "t-dried",
            region = "内陆地区",
            title = "拌腐竹",
            ingredients = listOf(DietIngredient("腐竹", "100g")),
        )
        val neDish = base.copy(id = "t-ne", region = "东北地区", title = "炖白菜")

        // 黄豆芽不得被误判为干黄豆高嘌呤拦截
        val purineProfile = DietProfile(goals = listOf("控嘌呤/高尿酸"), restrictions = emptyList())
        val sproutAudit = FoodNutrientTable.evaluateRecipe(sproutDish, purineProfile)
        assertTrue(sproutAudit.blockedReason == null)
        assertEquals(RiskLevel.LOW, sproutAudit.riskLevel)

        // 干豆/腐竹为 HIGH（高风险），默认推荐池不抽取
        val driedAudit = FoodNutrientTable.evaluateRecipe(driedSoyDish, purineProfile)
        assertEquals(RiskLevel.HIGH, driedAudit.riskLevel)

        // 地域层级映射
        assertEquals(3, DietRuleEngine.regionMatchTier(base.copy(region = "四川地区"), "四川地区"))
        assertEquals(2, DietRuleEngine.regionMatchTier(sproutDish, "四川地区"))
        assertEquals(1, DietRuleEngine.regionMatchTier(driedSoyDish, "四川地区"))
        assertEquals(0, DietRuleEngine.regionMatchTier(neDish, "四川地区"))
        assertEquals(0, DietRuleEngine.regionMatchTier(base.copy(region = "四川地区"), "全国均衡"))
    }

    @Test
    fun knowledgeSearchMergesSynonymsIntoExistingTopics() {
        val topics = DietGuideCatalog.DEFAULT_KNOWLEDGE.map { it.topic }.toSet()
        assertEquals("控嘌呤/高尿酸", DietGuideCatalog.resolveKnowledgeTopic("痛风", topics))
        assertEquals("控嘌呤/高尿酸", DietGuideCatalog.resolveKnowledgeTopic("降尿酸", topics))
        assertEquals("减脂控糖", DietGuideCatalog.resolveKnowledgeTopic("糖尿病", topics))
        assertEquals("控盐护心", DietGuideCatalog.resolveKnowledgeTopic("高血压", topics))
        assertEquals("高脂血症防护", DietGuideCatalog.resolveKnowledgeTopic("胆固醇", topics))
        assertEquals("养胃护肠", DietGuideCatalog.resolveKnowledgeTopic("胃炎", topics))
        assertEquals(null, DietGuideCatalog.resolveKnowledgeTopic("备孕叶酸", topics))

        val legacyCustom = listOf(
            DietKnowledgeItem("痛风", "旧痛风卡片", "内容", localSaved = true),
            DietKnowledgeItem("备孕叶酸", "新主题卡片", "内容", localSaved = true),
        )
        val cleaned = DietGuideCatalog.removeDuplicateCustomKnowledge(legacyCustom)
        assertEquals(listOf("备孕叶酸"), cleaned.map { it.topic })
    }
}
