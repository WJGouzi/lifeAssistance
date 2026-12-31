package com.lifeassistance.feature.dietguide

enum class FoodCategory(val label: String) {
    GRAIN("谷薯主食"),
    VEGETABLE("蔬菜菌藻"),
    PROTEIN("优质蛋白"),
    DAIRY("奶及奶制品"),
    CONDIMENT("调味"),
}

enum class PurineLevel(val label: String) {
    LOW("低嘌呤"),
    MEDIUM("中嘌呤"),
    HIGH("高嘌呤"),
}

enum class RiskTag(val label: String) {
    HIGH_SODIUM("高钠风险"),
    HIGH_SUGAR("添加糖风险"),
    HIGH_FAT("高脂/油炸"),
    ALCOHOL("含酒精"),
}

data class FoodRuleEntry(
    val keyword: String,
    val category: FoodCategory,
    val purine: PurineLevel = PurineLevel.LOW,
    val risks: Set<RiskTag> = emptySet(),
)

data class RecipeAuditResult(
    val blockedReason: String? = null,
    val categories: Set<FoodCategory> = emptySet(),
    val maxPurine: PurineLevel = PurineLevel.LOW,
    val warnings: List<String> = emptyList(),
    val statusBadge: String = "已按食养规则筛查",
)

data class MealBalanceSummary(
    val coveredCategories: Set<FoodCategory>,
    val missingHint: String?,
    val allScreened: Boolean,
)

/**
 * 轻量化常见食材分级参考字典（对照《中国食物成分表（标准版）》第 6 版与卫健委成人食养指南原则）。
 * 注：仅作日常家庭选材与烹饪筛查，不替代临床营养师精确称重计算。
 */
object FoodNutrientTable {
    private val ENTRIES: List<FoodRuleEntry> = listOf(
        // 高嘌呤（高尿酸诉求硬拦截）
        FoodRuleEntry("猪肝", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("鸡肝", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("鸭肝", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("内脏", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("牛肚", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("肥肠", FoodCategory.PROTEIN, PurineLevel.HIGH, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("腰花", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("脑花", FoodCategory.PROTEIN, PurineLevel.HIGH, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("浓肉汤", FoodCategory.CONDIMENT, PurineLevel.HIGH, setOf(RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("牡蛎", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("生蚝", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("扇贝", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("蛤蜊", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("凤尾鱼", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("沙丁鱼", FoodCategory.PROTEIN, PurineLevel.HIGH),
        FoodRuleEntry("啤酒", FoodCategory.CONDIMENT, PurineLevel.HIGH, setOf(RiskTag.ALCOHOL)),

        // 含酒精 / 高脂 / 高糖 / 高钠风险
        FoodRuleEntry("白酒", FoodCategory.CONDIMENT, RiskTag.ALCOHOL.let { PurineLevel.LOW }, setOf(RiskTag.ALCOHOL)),
        FoodRuleEntry("黄酒", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.ALCOHOL)),
        FoodRuleEntry("五花肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("肥肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("猪油", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("油炸", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("白糖", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR)),
        FoodRuleEntry("冰糖", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR)),
        FoodRuleEntry("豆瓣酱", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("榨菜", FoodCategory.VEGETABLE, PurineLevel.LOW, setOf(RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("腊肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_SODIUM, RiskTag.HIGH_FAT)),
        FoodRuleEntry("香肠", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_SODIUM, RiskTag.HIGH_FAT)),

        // 中嘌呤优质蛋白（高尿酸建议限量或先焯水）
        FoodRuleEntry("猪里脊", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("瘦猪肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("鸡胸肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("牛肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("鲈鱼", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("鱼", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("虾", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("chicken", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("beef", FoodCategory.PROTEIN, PurineLevel.MEDIUM),
        FoodRuleEntry("pork", FoodCategory.PROTEIN, PurineLevel.MEDIUM),

        // 低嘌呤优质蛋白 & 豆制品
        FoodRuleEntry("鸡蛋", FoodCategory.PROTEIN, PurineLevel.LOW),
        FoodRuleEntry("egg", FoodCategory.PROTEIN, PurineLevel.LOW),
        FoodRuleEntry("豆腐", FoodCategory.PROTEIN, PurineLevel.LOW),
        FoodRuleEntry("tofu", FoodCategory.PROTEIN, PurineLevel.LOW),

        // 奶及奶制品
        FoodRuleEntry("牛奶", FoodCategory.DAIRY, PurineLevel.LOW),
        FoodRuleEntry("酸奶", FoodCategory.DAIRY, PurineLevel.LOW),

        // 谷薯主食
        FoodRuleEntry("大米", FoodCategory.GRAIN),
        FoodRuleEntry("小米", FoodCategory.GRAIN),
        FoodRuleEntry("燕麦", FoodCategory.GRAIN),
        FoodRuleEntry("挂面", FoodCategory.GRAIN),
        FoodRuleEntry("全麦", FoodCategory.GRAIN),
        FoodRuleEntry("红薯", FoodCategory.GRAIN),
        FoodRuleEntry("玉米", FoodCategory.GRAIN),
        FoodRuleEntry("rice", FoodCategory.GRAIN),
        FoodRuleEntry("noodle", FoodCategory.GRAIN),

        // 常见蔬菜菌藻
        FoodRuleEntry("南瓜", FoodCategory.VEGETABLE),
        FoodRuleEntry("小白菜", FoodCategory.VEGETABLE),
        FoodRuleEntry("蒜苗", FoodCategory.VEGETABLE),
        FoodRuleEntry("番茄", FoodCategory.VEGETABLE),
        FoodRuleEntry("生菜", FoodCategory.VEGETABLE),
        FoodRuleEntry("黄瓜", FoodCategory.VEGETABLE),
        FoodRuleEntry("木耳", FoodCategory.VEGETABLE),
        FoodRuleEntry("西兰花", FoodCategory.VEGETABLE),
        FoodRuleEntry("冬瓜", FoodCategory.VEGETABLE),
        FoodRuleEntry("海带", FoodCategory.VEGETABLE),
        FoodRuleEntry("丝瓜", FoodCategory.VEGETABLE),
        FoodRuleEntry("西葫芦", FoodCategory.VEGETABLE),
        FoodRuleEntry("菠菜", FoodCategory.VEGETABLE),
        FoodRuleEntry("口蘑", FoodCategory.VEGETABLE, PurineLevel.MEDIUM),
        FoodRuleEntry("平菇", FoodCategory.VEGETABLE, PurineLevel.MEDIUM),
        FoodRuleEntry("broccoli", FoodCategory.VEGETABLE),
    )

    fun evaluateRecipe(recipe: DietRecipe, profile: DietProfile): RecipeAuditResult {
        val hay = buildString {
            append(recipe.title).append(' ')
            append(recipe.ingredients.joinToString(" ") { it.name })
        }.lowercase()

        val matched = ENTRIES.filter { hay.contains(it.keyword.lowercase()) }
        val categories = matched.map { it.category }.filterNot { it == FoodCategory.CONDIMENT }.toSet()
        val maxPurine = when {
            matched.any { it.purine == PurineLevel.HIGH } -> PurineLevel.HIGH
            matched.any { it.purine == PurineLevel.MEDIUM } -> PurineLevel.MEDIUM
            else -> PurineLevel.LOW
        }
        val risks = matched.flatMap { it.risks }.toSet()

        val wantsLowPurine = profile.goals.any { it.contains("嘌呤") || it.contains("尿酸") }
        val wantsLiverCare = profile.goals.any { it.contains("脂肪肝") || it.contains("护肝") }
        val wantsLowSalt = profile.goals.any { it.contains("控盐") || it.contains("高血压") }
        val wantsLowSugar = profile.goals.any { it.contains("控糖") || it.contains("减脂") }

        val blocked = when {
            wantsLowPurine && maxPurine == PurineLevel.HIGH -> "含高嘌呤食材，已为高尿酸偏好拦截"
            wantsLiverCare && RiskTag.ALCOHOL in risks -> "含酒精，已为脂肪肝防护拦截"
            wantsLiverCare && RiskTag.HIGH_FAT in risks -> "偏高脂/油炸，已为脂肪肝防护拦截"
            wantsLowSugar && RiskTag.HIGH_SUGAR in risks -> "含添加糖，已为减脂控糖拦截"
            else -> null
        }

        val warnings = mutableListOf<String>()
        if (wantsLowPurine && maxPurine == PurineLevel.MEDIUM) {
            warnings += "含中嘌呤肉/菌类，建议焯水 1–2 分钟并控量"
        }
        if (wantsLowSalt && RiskTag.HIGH_SODIUM in risks) {
            warnings += "含高钠调味，建议减半使用"
        }
        if (RiskTag.HIGH_FAT in risks && blocked == null) {
            warnings += "注意控制烹调用油（每日 25–30g 内）"
        }

        val badge = when {
            blocked != null -> "已拦截"
            recipe.sourceLabel.contains("API") && warnings.isEmpty() -> "通用菜谱 · 需控油盐"
            warnings.isNotEmpty() -> "已筛查 · 留意提示"
            else -> "已按食养规则筛查"
        }

        return RecipeAuditResult(
            blockedReason = blocked,
            categories = categories,
            maxPurine = maxPurine,
            warnings = warnings,
            statusBadge = badge,
        )
    }

    fun evaluateMealBalance(recipes: List<DietRecipe>, profile: DietProfile): MealBalanceSummary {
        val audits = recipes.map { evaluateRecipe(it, profile) }
        val covered = audits.flatMap { it.categories }.toSet()
        val missing = buildList {
            if (FoodCategory.VEGETABLE !in covered) add("新鲜蔬菜")
            if (FoodCategory.PROTEIN !in covered) add("优质蛋白")
            if (FoodCategory.GRAIN !in covered) add("主食（建议掺杂粮）")
        }
        val hint = if (missing.isNotEmpty()) "建议另配：${missing.joinToString("、")}" else null
        return MealBalanceSummary(
            coveredCategories = covered,
            missingHint = hint,
            allScreened = audits.all { it.blockedReason == null },
        )
    }
}
