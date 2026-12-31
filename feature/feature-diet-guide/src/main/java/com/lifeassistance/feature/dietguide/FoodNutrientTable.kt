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

enum class RiskLevel(val label: String, val weight: Int) {
    LOW("低风险", 100),
    MEDIUM("中风险", 35),
    HIGH("高风险", 0),
    BLOCKED("极高风险", 0),
}

enum class RiskTag(val label: String) {
    HIGH_SODIUM("高钠风险"),
    HIGH_SUGAR("添加糖风险"),
    HIGH_FAT("高脂/油炸"),
    ALCOHOL("含酒精"),
    SOY_PRODUCT("豆制品（阶段慎食）"),
    HIGH_PURINE_SOY("干豆/浓缩豆制品"),
    SPICY_IRRITANT("辛辣刺激"),
    RAW_COLD_HARD("生冷/难消化"),
    REFINED_CARB("精制高升糖主食"),
}

data class FoodRuleEntry(
    val keyword: String,
    val category: FoodCategory,
    val purine: PurineLevel = PurineLevel.LOW,
    val risks: Set<RiskTag> = emptySet(),
)

data class RecipeAuditResult(
    val blockedReason: String? = null,
    val riskLevel: RiskLevel = RiskLevel.LOW,
    val riskByGoal: Map<String, RiskLevel> = emptyMap(),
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
        FoodRuleEntry("白酒", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.ALCOHOL)),
        FoodRuleEntry("黄酒", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.ALCOHOL)),
        FoodRuleEntry("五花肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("肥肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("扣肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_FAT, RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("猪油", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("黄油", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_FAT)),
        FoodRuleEntry("油炸", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_FAT, RiskTag.RAW_COLD_HARD)),
        FoodRuleEntry("煎炸", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_FAT, RiskTag.RAW_COLD_HARD)),
        FoodRuleEntry("白糖", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR)),
        FoodRuleEntry("冰糖", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR)),
        FoodRuleEntry("红糖", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR)),
        FoodRuleEntry("蜂蜜", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR)),
        FoodRuleEntry("糖醋", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR)),
        FoodRuleEntry("甜面酱", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR, RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("红烧汁", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SUGAR, RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("豆瓣酱", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SODIUM, RiskTag.SPICY_IRRITANT)),
        FoodRuleEntry("榨菜", FoodCategory.VEGETABLE, PurineLevel.LOW, setOf(RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("咸菜", FoodCategory.VEGETABLE, PurineLevel.LOW, setOf(RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("虾皮", FoodCategory.PROTEIN, PurineLevel.HIGH, setOf(RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("蚝油", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("腊肉", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_SODIUM, RiskTag.HIGH_FAT)),
        FoodRuleEntry("香肠", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_SODIUM, RiskTag.HIGH_FAT)),

        // 辛辣刺激 / 生冷难消化（养胃易消化诉求）
        FoodRuleEntry("辣椒", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.SPICY_IRRITANT)),
        FoodRuleEntry("小米辣", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.SPICY_IRRITANT)),
        FoodRuleEntry("泡椒", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.SPICY_IRRITANT, RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("麻辣", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.SPICY_IRRITANT)),
        FoodRuleEntry("红油", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.SPICY_IRRITANT, RiskTag.HIGH_FAT)),
        FoodRuleEntry("凉拌", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.RAW_COLD_HARD)),
        FoodRuleEntry("冰镇", FoodCategory.CONDIMENT, PurineLevel.LOW, setOf(RiskTag.RAW_COLD_HARD)),
        FoodRuleEntry("生鱼片", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.RAW_COLD_HARD)),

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

        // 干豆与浓缩豆制品（嘌呤明显偏高）
        FoodRuleEntry("黄豆", FoodCategory.PROTEIN, PurineLevel.HIGH, setOf(RiskTag.HIGH_PURINE_SOY)),
        FoodRuleEntry("干豆", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_PURINE_SOY)),
        FoodRuleEntry("腐竹", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_PURINE_SOY)),
        FoodRuleEntry("豆腐干", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_PURINE_SOY, RiskTag.HIGH_SODIUM)),
        FoodRuleEntry("豆干", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_PURINE_SOY)),
        FoodRuleEntry("豆皮", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_PURINE_SOY)),
        FoodRuleEntry("素鸡", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_PURINE_SOY)),
        FoodRuleEntry("纳豆", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.HIGH_PURINE_SOY)),

        // 高水分豆制品（缓解期可适量，急性期或医嘱忌豆者慎食）
        FoodRuleEntry("北豆腐", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.SOY_PRODUCT)),
        FoodRuleEntry("老豆腐", FoodCategory.PROTEIN, PurineLevel.MEDIUM, setOf(RiskTag.SOY_PRODUCT)),
        FoodRuleEntry("嫩豆腐", FoodCategory.PROTEIN, PurineLevel.LOW, setOf(RiskTag.SOY_PRODUCT)),
        FoodRuleEntry("内酯豆腐", FoodCategory.PROTEIN, PurineLevel.LOW, setOf(RiskTag.SOY_PRODUCT)),
        FoodRuleEntry("豆浆", FoodCategory.PROTEIN, PurineLevel.LOW, setOf(RiskTag.SOY_PRODUCT)),
        FoodRuleEntry("豆腐", FoodCategory.PROTEIN, PurineLevel.LOW, setOf(RiskTag.SOY_PRODUCT)),
        FoodRuleEntry("tofu", FoodCategory.PROTEIN, PurineLevel.LOW, setOf(RiskTag.SOY_PRODUCT)),

        // 低嘌呤优质蛋白
        FoodRuleEntry("鸡蛋", FoodCategory.PROTEIN, PurineLevel.LOW),
        FoodRuleEntry("egg", FoodCategory.PROTEIN, PurineLevel.LOW),

        // 奶及奶制品
        FoodRuleEntry("牛奶", FoodCategory.DAIRY, PurineLevel.LOW),
        FoodRuleEntry("酸奶", FoodCategory.DAIRY, PurineLevel.LOW),

        // 谷薯主食（标注精制高升糖风险）
        FoodRuleEntry("白米粥", FoodCategory.GRAIN, PurineLevel.LOW, setOf(RiskTag.REFINED_CARB)),
        FoodRuleEntry("大米", FoodCategory.GRAIN, PurineLevel.LOW, setOf(RiskTag.REFINED_CARB)),
        FoodRuleEntry("糯米", FoodCategory.GRAIN, PurineLevel.LOW, setOf(RiskTag.REFINED_CARB, RiskTag.RAW_COLD_HARD)),
        FoodRuleEntry("年糕", FoodCategory.GRAIN, PurineLevel.LOW, setOf(RiskTag.REFINED_CARB, RiskTag.RAW_COLD_HARD)),
        FoodRuleEntry("小米", FoodCategory.GRAIN),
        FoodRuleEntry("燕麦", FoodCategory.GRAIN),
        FoodRuleEntry("挂面", FoodCategory.GRAIN, PurineLevel.LOW, setOf(RiskTag.REFINED_CARB)),
        FoodRuleEntry("白面", FoodCategory.GRAIN, PurineLevel.LOW, setOf(RiskTag.REFINED_CARB)),
        FoodRuleEntry("全麦", FoodCategory.GRAIN),
        FoodRuleEntry("红薯", FoodCategory.GRAIN),
        FoodRuleEntry("玉米", FoodCategory.GRAIN),
        FoodRuleEntry("rice", FoodCategory.GRAIN, PurineLevel.LOW, setOf(RiskTag.REFINED_CARB)),
        FoodRuleEntry("noodle", FoodCategory.GRAIN, PurineLevel.LOW, setOf(RiskTag.REFINED_CARB)),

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
        val hayNoSprout = hay.replace("黄豆芽", "")

        val matched = ENTRIES.filter { entry ->
            val targetHay = if (entry.keyword == "黄豆") hayNoSprout else hay
            targetHay.contains(entry.keyword.lowercase())
        }
        val categories = matched.map { it.category }.filterNot { it == FoodCategory.CONDIMENT }.toSet()
        val maxPurine = when {
            matched.any { it.purine == PurineLevel.HIGH } -> PurineLevel.HIGH
            matched.any { it.purine == PurineLevel.MEDIUM } -> PurineLevel.MEDIUM
            else -> PurineLevel.LOW
        }
        val risks = matched.flatMap { it.risks }.toSet()

        val riskByGoal = buildMap {
            put("控嘌呤/高尿酸", when {
                maxPurine == PurineLevel.HIGH -> RiskLevel.BLOCKED
                RiskTag.HIGH_PURINE_SOY in risks -> RiskLevel.HIGH
                maxPurine == PurineLevel.MEDIUM || RiskTag.SOY_PRODUCT in risks -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            })
            put("脂肪肝防护", when {
                RiskTag.ALCOHOL in risks || RiskTag.HIGH_FAT in risks -> RiskLevel.BLOCKED
                RiskTag.HIGH_SUGAR in risks -> RiskLevel.HIGH
                RiskTag.REFINED_CARB in risks -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            })
            put("减脂减肥", when {
                RiskTag.HIGH_SUGAR in risks -> RiskLevel.BLOCKED
                RiskTag.HIGH_FAT in risks -> RiskLevel.HIGH
                RiskTag.REFINED_CARB in risks -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            })
            put("控糖", when {
                RiskTag.HIGH_SUGAR in risks -> RiskLevel.BLOCKED
                RiskTag.REFINED_CARB in risks -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            })
            put("控盐/高血压", when {
                RiskTag.ALCOHOL in risks -> RiskLevel.BLOCKED
                RiskTag.HIGH_SODIUM in risks -> RiskLevel.HIGH
                else -> RiskLevel.LOW
            })
            put("增肌高蛋白", when {
                FoodCategory.PROTEIN in categories || FoodCategory.DAIRY in categories -> RiskLevel.LOW
                else -> RiskLevel.HIGH
            })
            put("养胃易消化", when {
                RiskTag.SPICY_IRRITANT in risks -> RiskLevel.BLOCKED
                RiskTag.HIGH_FAT in risks || RiskTag.ALCOHOL in risks -> RiskLevel.HIGH
                RiskTag.RAW_COLD_HARD in risks -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            })
            put("均衡养生", when {
                RiskTag.HIGH_SUGAR in risks || RiskTag.HIGH_SODIUM in risks -> RiskLevel.HIGH
                RiskTag.HIGH_FAT in risks -> RiskLevel.MEDIUM
                else -> RiskLevel.LOW
            })
        }

        val wantsLowPurine = profile.goals.any { it.contains("嘌呤") || it.contains("尿酸") }
        val wantsLiverCare = profile.goals.any { it.contains("脂肪肝") || it.contains("护肝") }
        val wantsLowSalt = profile.goals.any { it.contains("控盐") || it.contains("高血压") }
        val wantsLowSugar = profile.goals.any { it.contains("控糖") }
        val wantsFatLoss = profile.goals.any { it.contains("减脂") || it.contains("减肥") }
        val wantsHighProtein = profile.goals.any { it.contains("增肌") || it.contains("高蛋白") }
        val wantsStomachCare = profile.goals.any { it.contains("养胃") || it.contains("易消化") }
        val avoidsSoy = profile.restrictions.any { it.contains("豆制品") || it.contains("忌豆") || it.contains("不吃豆腐") }
        val hasSoy = RiskTag.SOY_PRODUCT in risks || RiskTag.HIGH_PURINE_SOY in risks

        val selectedRisks = profile.goals.mapNotNull { riskByGoal[it] }
        val worstRisk = if (avoidsSoy && hasSoy) {
            RiskLevel.BLOCKED
        } else {
            selectedRisks.maxByOrNull { it.ordinal } ?: RiskLevel.LOW
        }

        val blocked = when {
            avoidsSoy && hasSoy -> "含豆制品，已按你的忌口规则拦截"
            wantsLowPurine && maxPurine == PurineLevel.HIGH -> "含高嘌呤食材，已为高尿酸偏好拦截"
            wantsLiverCare && RiskTag.ALCOHOL in risks -> "含酒精，已为脂肪肝防护拦截"
            wantsLiverCare && RiskTag.HIGH_FAT in risks -> "偏高脂/油炸，已为脂肪肝防护拦截"
            (wantsLowSugar || wantsFatLoss) && RiskTag.HIGH_SUGAR in risks -> "含添加糖，已为减脂控糖拦截"
            wantsStomachCare && RiskTag.SPICY_IRRITANT in risks -> "含辛辣刺激调味，已为养胃易消化拦截"
            wantsLowSalt && RiskTag.ALCOHOL in risks -> "含酒精，已为控盐/高血压拦截"
            else -> null
        }

        val warnings = mutableListOf<String>()
        if (wantsLowPurine) {
            if (RiskTag.HIGH_PURINE_SOY in risks) {
                warnings += "含干豆/浓缩豆制品，嘌呤偏高，建议严格限量或勾选「不吃豆制品」"
            } else if (RiskTag.SOY_PRODUCT in risks) {
                warnings += "含豆制品（嫩豆腐缓解期可适量；急性发作期或医嘱忌豆者慎食，可勾选「不吃豆制品」）"
            }
            if (maxPurine == PurineLevel.MEDIUM) {
                warnings += "含中嘌呤肉/菌类，建议焯水 1–2 分钟并控量"
            }
        }
        if (wantsLiverCare) {
            if (RiskTag.HIGH_SUGAR in risks && blocked == null) {
                warnings += "脂肪肝需控游离糖，建议减糖或省去甜味调味"
            }
            if (RiskTag.REFINED_CARB in risks) {
                warnings += "含精制主食，脂肪肝建议掺入 1/3–1/2 杂粮"
            }
        }
        if (wantsFatLoss) {
            if (RiskTag.HIGH_FAT in risks && blocked == null) {
                warnings += "减脂需控油脂，建议少油蒸煮或控量"
            }
            if (RiskTag.REFINED_CARB in risks) {
                warnings += "含精制主食，减脂建议控制分量并搭配杂粮"
            }
        }
        if (wantsLowSugar && RiskTag.REFINED_CARB in risks) {
            warnings += "精制主食升糖较快，建议先吃蔬菜蛋白、主食掺杂粮并减量"
        }
        if (wantsLowSalt) {
            if (RiskTag.HIGH_SODIUM in risks) {
                warnings += "含高钠调味/腌制品，高血压建议减半或替换"
            }
            if (RiskTag.ALCOHOL in risks) {
                warnings += "含酒精，控盐/血压人群建议避免"
            }
        }
        if (wantsHighProtein && FoodCategory.PROTEIN !in categories && FoodCategory.DAIRY !in categories) {
            warnings += "本道优质蛋白偏少，增肌建议另配鸡蛋、鸡胸、瘦肉、鱼虾或低脂奶"
        }
        if (wantsStomachCare) {
            if (RiskTag.RAW_COLD_HARD in risks) {
                warnings += "偏生冷或较难消化，养胃建议改温热蒸煮软烂"
            }
            if (RiskTag.HIGH_FAT in risks && blocked == null) {
                warnings += "油脂偏高易增加胃排空负担，建议少油"
            }
        }
        if (warnings.isEmpty() && RiskTag.HIGH_FAT in risks && blocked == null) {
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
            riskLevel = worstRisk,
            riskByGoal = riskByGoal,
            categories = categories,
            maxPurine = maxPurine,
            warnings = warnings.distinct(),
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
