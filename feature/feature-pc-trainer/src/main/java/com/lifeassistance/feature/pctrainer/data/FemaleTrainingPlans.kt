package com.lifeassistance.feature.pctrainer.data

internal fun defaultCustomTrainingSettings(planId: String): CustomTrainingSettings =
    if (planId == "female_custom") {
        CustomTrainingSettings(contractSec = 5, relaxSec = 5, sets = 3, reps = 8)
    } else {
        CustomTrainingSettings()
    }

internal val femalePlanHeadlines = mapOf(
    "beginner" to "先练轻提和完全松开，再加入坐姿快收",
    "week_activate" to "从坐姿过渡到站姿，练习在下一次发力前松开",
    "month_challenge" to "把坐姿轻提带到起身与站稳的动作中",
    "endurance_challenge" to "21 天耐力进阶，从 5 秒过渡到 9 秒",
    "long_term" to "坐姿与站姿交替，巩固轻提、放松和日常动作",
    "custom" to "按自己的收紧和放松能力编排秒数与组次",
)

internal val femalePlanSummaries = mapOf(
    "beginner" to "7 天 · 3 个阶段 · 仰卧定位、坐姿慢收、坐姿快收",
    "week_activate" to "14 天 · 3 个阶段 · 慢收 4、5、6 秒",
    "month_challenge" to "30 天 · 4 个阶段 · 坐姿到站姿，慢收 5–8 秒",
    "endurance_challenge" to "21 天 · 3 个阶段 · 等长收放 5、7、9 秒",
    "long_term" to "60 天 · 3 个阶段 · 建议每周 3–4 练",
    "custom" to "21 天 · 可调整收紧、放松、组数和次数",
)

internal val femalePlanStages = mapOf(
    "beginner" to listOf(
        lesson(1..2, "仰卧定位与松开", "仰卧屈膝",
            hold("呼吸与轻提", seconds = 3, sets = 1, reps = 5, cue = "呼气时轻提阴道口和肛门周围，继续自然呼吸"),
            hold("基础慢收", seconds = 3, sets = 2, reps = 6, rest = 20, cue = "每次松回起点后再轻提", adjustableByFeedback = true),
            breathe(sets = 1, reps = 5),
        ),
        lesson(3..4, "坐姿慢收与快收入门", "坐姿",
            hold("呼吸热身", seconds = 3, sets = 1, reps = 6, cue = "坐稳，双脚平放"),
            hold("坐姿慢收", seconds = 4, sets = 2, reps = 7, rest = 20, cue = "保持阴道口轻轻向内上提，臀部松软", adjustableByFeedback = true),
            quick("坐姿快收", sets = 1, reps = 6),
            breathe(sets = 1, reps = 5, posture = "仰卧屈膝"),
        ),
        lesson(5..7, "坐姿快慢交替", "坐姿",
            hold("坐姿热身", seconds = 3, sets = 1, reps = 6, cue = "让小腹随呼吸自然起伏"),
            quick("坐姿快收", sets = 2, reps = 6),
            hold("稳定慢收", seconds = 4, sets = 2, reps = 8, rest = 20, cue = "轻提后完全松开，留意大腿是否代偿", adjustableByFeedback = true),
            breathe(sets = 1, reps = 6, posture = "仰卧屈膝"),
        ),
    ),
    "week_activate" to listOf(
        lesson(1..4, "坐姿快慢配合", "坐姿",
            hold("呼吸热身", seconds = 3, sets = 1, reps = 6, cue = "轻提前先找到自然放松的位置"),
            quick("坐姿快收", sets = 2, reps = 8),
            hold("坐姿慢收", seconds = 4, sets = 2, reps = 8, rest = 20, cue = "小腹和臀部松软，慢收后完全放开", adjustableByFeedback = true),
            breathe(sets = 2, reps = 4, posture = "仰卧屈膝"),
        ),
        lesson(5..9, "坐姿到扶站", "坐姿／扶站",
            hold("坐姿热身", seconds = 4, sets = 1, reps = 6, posture = "坐姿", cue = "轻提阴道口，肩颈松软"),
            quick("扶站快收", sets = 2, reps = 8, posture = "扶站"),
            hold("扶站慢收", seconds = 5, sets = 2, reps = 8, rest = 20, posture = "扶站", cue = "手轻扶稳固支撑，保持自然呼吸", adjustableByFeedback = true),
            breathe(sets = 2, reps = 4, posture = "仰卧屈膝"),
        ),
        lesson(10..14, "站姿收放", "站姿",
            hold("站姿热身", seconds = 4, sets = 1, reps = 6, cue = "双膝自然放松"),
            quick("站姿快收", sets = 2, reps = 9),
            hold("站姿慢收", seconds = 6, sets = 2, reps = 8, rest = 20, cue = "保持轻提，放开时感受盆底回到起点", adjustableByFeedback = true),
            breathe(sets = 2, reps = 5, posture = "坐姿"),
        ),
    ),
    "month_challenge" to listOf(
        lesson(1..7, "坐姿控制", "坐姿",
            hold("坐姿热身", seconds = 4, sets = 1, reps = 7, cue = "双脚着地，随呼吸轻提"),
            hold("坐姿慢收", seconds = 5, sets = 2, reps = 8, rest = 20, cue = "轻提阴道口和肛门周围，再完整松开", adjustableByFeedback = true),
            quick("坐姿快收", sets = 2, reps = 8),
            breathe(sets = 2, reps = 5),
        ),
        lesson(8..15, "扶站与重心稳定", "扶站",
            hold("扶站热身", seconds = 4, sets = 1, reps = 6, cue = "双脚均匀承重"),
            quick("扶站快收", sets = 2, reps = 9),
            hold("扶站耐力", seconds = 6, sets = 2, reps = 8, rest = 20, cue = "站稳后轻提，臀腿保持松软", adjustableByFeedback = true),
            breathe(sets = 2, reps = 5, posture = "坐姿"),
        ),
        lesson(16..23, "站姿耐力", "站姿",
            hold("站姿热身", seconds = 4, sets = 1, reps = 7, cue = "让小腹随呼吸自然起伏"),
            quick("站姿快收", sets = 2, reps = 10),
            hold("站姿保持", seconds = 7, sets = 2, reps = 8, rest = 25, cue = "保持轻提，下一次前完全放松", adjustableByFeedback = true),
            breathe(sets = 2, reps = 5, posture = "坐姿"),
        ),
        lesson(24..30, "站姿综合与起身应用", "坐姿／站姿",
            quick("坐姿快收", sets = 2, reps = 9, posture = "坐姿"),
            hold("起身前轻提练习", seconds = 4, sets = 1, reps = 6, posture = "坐姿起身", cue = "起身前轻提，站稳后松开"),
            hold("站姿耐力保持", seconds = 8, sets = 2, reps = 6, rest = 25, posture = "站姿", cue = "在能自然呼吸的力度下保持", adjustableByFeedback = true),
            breathe(sets = 2, reps = 5, posture = "坐姿"),
        ),
    ),
    "endurance_challenge" to listOf(
        lesson(1..7, "坐姿耐力保持", "坐姿",
            hold("耐力热身", seconds = 3, sets = 1, reps = 6, cue = "找准轻提和放松的起点"),
            hold("坐姿耐力保持", seconds = 5, sets = 2, reps = 5, rest = 20, cue = "保持轻提，整个动作正常呼吸", adjustableByFeedback = true),
            quick("坐姿快收", sets = 1, reps = 8),
            breathe(sets = 2, reps = 4),
        ),
        lesson(8..14, "扶站耐力保持", "扶站",
            hold("扶站热身", seconds = 4, sets = 1, reps = 6, cue = "轻扶支撑，臀腿松软"),
            hold("扶站耐力保持", seconds = 7, sets = 2, reps = 5, rest = 25, cue = "自然呼吸，放松时回到起点", adjustableByFeedback = true),
            quick("扶站快收", sets = 1, reps = 8),
            breathe(sets = 2, reps = 4, posture = "坐姿"),
        ),
        lesson(15..21, "站姿耐力保持", "站姿",
            hold("站姿热身", seconds = 4, sets = 1, reps = 6, cue = "双脚均匀承重"),
            hold("站姿耐力保持", seconds = 9, sets = 2, reps = 4, rest = 25, cue = "只保持能边做边自然呼吸的力度", adjustableByFeedback = true),
            quick("站姿快收", sets = 1, reps = 8),
            breathe(sets = 2, reps = 5, posture = "坐姿"),
        ),
    ),
    "long_term" to listOf(
        lesson(1..20, "坐姿与站姿巩固", "坐姿／站姿",
            hold("坐姿热身", seconds = 4, sets = 1, reps = 6, posture = "坐姿", cue = "坐稳后轻提盆底"),
            quick("坐姿快收", sets = 2, reps = 8, posture = "坐姿"),
            hold("站姿慢收", seconds = 7, sets = 2, reps = 7, rest = 25, posture = "站姿", cue = "保持自然呼吸，完整松开", adjustableByFeedback = true),
            breathe(sets = 2, reps = 4, posture = "坐姿"),
        ),
        lesson(21..40, "起身控制与耐力", "坐姿／站姿",
            hold("起身前轻提练习", seconds = 4, sets = 1, reps = 6, posture = "坐姿起身", cue = "起身前轻提，在站稳后松开"),
            quick("站姿快收", sets = 2, reps = 8, posture = "站姿"),
            hold("站姿耐力保持", seconds = 8, sets = 2, reps = 6, rest = 25, posture = "站姿", cue = "让收紧和放松都保持平稳", adjustableByFeedback = true),
            breathe(sets = 2, reps = 5, posture = "坐姿"),
        ),
        lesson(41..60, "站姿保持与放松", "站姿",
            hold("站姿热身", seconds = 4, sets = 1, reps = 6, cue = "先确认可以轻提并松开"),
            quick("站姿快收", sets = 2, reps = 8),
            hold("长期耐力保持", seconds = 9, sets = 2, reps = 5, rest = 25, cue = "疲劳时减轻力度或缩短本次保持", adjustableByFeedback = true),
            breathe(sets = 2, reps = 5, posture = "坐姿"),
        ),
    ),
    "custom" to run {
        val defaults = defaultCustomTrainingSettings("female_custom")
        listOf(
            lesson(1..21, "自定义节拍训练", "自由体位",
                hold(
                    "自定义节拍主训练",
                    seconds = defaults.contractSec,
                    sets = defaults.sets,
                    reps = defaults.reps,
                    adjustableByFeedback = true,
                    cue = "找到阴道口和肛门周围轻提、完全松开的感觉",
                ),
            ),
        )
    },
)

private fun lesson(days: IntRange, title: String, posture: String, vararg blocks: ExerciseBlock) = PlanStage(
    dayStart = days.first,
    dayEnd = days.last,
    rangeLabel = "Day ${days.first}–${days.last}",
    title = title,
    posture = posture,
    exercises = blocks.map { block -> if (block.posture.isBlank()) block.copy(posture = posture) else block },
)

private fun hold(
    name: String,
    seconds: Int,
    sets: Int,
    reps: Int,
    rest: Int = 15,
    posture: String = "",
    cue: String,
    adjustableByFeedback: Boolean = false,
) = ExerciseBlock(name, ExerciseKind.SLOW_HOLD, sets, reps, seconds, seconds, rest, posture, cue, adjustableByFeedback)

private fun quick(name: String, sets: Int, reps: Int, posture: String = "") = ExerciseBlock(
    name, ExerciseKind.QUICK_PULSE, sets, reps, 1, 1, 15, posture, "轻快上提，每次完全松开，臀腿保持放松",
)

private fun breathe(sets: Int, reps: Int, posture: String = "") = ExerciseBlock(
    "呼吸舒展", ExerciseKind.REVERSE_RELAX, sets, reps, 2, 4, 15, posture, "随着呼吸让盆底自然舒展",
)
