package com.lifeassistance.feature.dietguide

import kotlinx.serialization.Serializable

@Serializable
data class DietSourceCitation(
    val id: Int,
    val org: String,
    val year: String,
    val title: String,
    val summary: String,
    val url: String,
)

@Serializable
enum class DietMealType(val label: String) {
    BREAKFAST("早餐"),
    LUNCH("午餐"),
    DINNER("晚餐"),
}

@Serializable
data class DietIngredient(
    val name: String,
    val amount: String,
    val group: String = "主料",
)

@Serializable
data class DietRecipe(
    val id: String,
    val mealScope: String, // "breakfast" or "main" (flexible lunch/dinner pool)
    val region: String,
    val title: String,
    val minutes: Int,
    val difficulty: String,
    val sourceLabel: String,
    val imageUrl: String = "",
    val tags: List<String> = emptyList(),
    val goals: List<String> = emptyList(),
    val avoidTags: List<String> = emptyList(),
    val cites: List<Int> = listOf(1),
    val reason: String,
    val ingredients: List<DietIngredient>,
    val steps: List<String>,
)

@Serializable
data class DietKnowledgeItem(
    val topic: String,
    val title: String,
    val body: String,
    val cites: List<Int> = listOf(1),
    val localSaved: Boolean = false,
)

@Serializable
data class DietProfile(
    val region: String = "四川地区",
    val ageGroup: String = "青年 18–39 岁",
    val goals: List<String> = listOf("控嘌呤/高尿酸", "脂肪肝防护"),
    val restrictions: List<String> = listOf("不吃内脏"),
    val servings: String = "2–4 人家庭",
    val difficulty: String = "家常30–40分",
    val customOptions: Map<String, List<String>> = emptyMap(),
    val removedOptions: Map<String, List<String>> = emptyMap(),
)

@Serializable
data class DietDayPlan(
    val dateKey: String,
    val opened: Boolean = false,
    val breakfastIds: List<String> = emptyList(),
    val lunchIds: List<String> = emptyList(),
    val dinnerIds: List<String> = emptyList(),
) {
    fun idsFor(meal: DietMealType): List<String> = when (meal) {
        DietMealType.BREAKFAST -> breakfastIds
        DietMealType.LUNCH -> lunchIds
        DietMealType.DINNER -> dinnerIds
    }

    fun allIds(): Set<String> = (breakfastIds + lunchIds + dinnerIds).toSet()
}

@Serializable
data class DietBackupPayload(
    val profile: DietProfile = DietProfile(),
    val favorites: List<String> = emptyList(),
    val recentDishDates: Map<String, String> = emptyMap(),
    val savedDays: List<DietDayPlan> = emptyList(),
    val customKnowledge: List<DietKnowledgeItem> = emptyList(),
    val cachedRecipes: List<DietRecipe> = emptyList(),
)

data class DietSummaryCache(
    val openedToday: Boolean = false,
    val offline: Boolean = false,
    val activeMealLabel: String = "晚餐",
    val region: String = "四川地区",
    val primaryGoal: String = "",
)

enum class DietProfileGroup(val key: String, val title: String, val allowAdd: Boolean, val multiSelect: Boolean) {
    REGION("region", "地区 / 口味偏好", true, false),
    AGE_GROUP("age_group", "年龄层", false, false),
    GOALS("goals", "健康诉求", true, true),
    RESTRICTIONS("restrictions", "忌口与过敏源", true, true),
    SERVINGS("servings", "用餐人数", true, false),
    DIFFICULTIES("difficulties", "烹饪难度", false, false),
}

enum class DietGuideTab(val label: String) {
    BOX("今日盲盒"),
    KNOWLEDGE("健康常识"),
    HISTORY("历史收藏"),
}
