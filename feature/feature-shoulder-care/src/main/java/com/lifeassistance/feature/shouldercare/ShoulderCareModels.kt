package com.lifeassistance.feature.shouldercare

import kotlin.math.roundToInt

data class ShoulderLesson(
    val id: String,
    val title: String,
    val muscleGroup: String,
    val actionLabel: String,
    val releaseLabel: String,
    val posture: String = "坐姿",
    val sets: Int = 2,
    val reps: Int = 6,
    val bilateral: Boolean = false,
    val moveSec: Float = 2f,
    val holdSec: Float = 3f,
    val releaseSec: Float = 2f,
    val settleSec: Float = 1f,
    val isContinuousRoll: Boolean = false,
    val setup: String = "",
    val steps: List<String> = emptyList(),
    val tip: String,
    val caution: String,
    val moveCue: String?,
    val returnCue: String?,
) {
    val dosageText: String
        get() = if (bilateral) "$sets 组 × 左右各 ${reps / 2} 次" else "$sets 组 × $reps 次"
}

data class ShoulderPlan(
    val id: String,
    val name: String,
    val lessonIds: List<String>,
)

enum class ShoulderPhaseType {
    COUNTDOWN,
    MOVE,
    HOLD,
    RETURN,
    SETTLE,
    REST,
    TRANSITION,
}

data class ShoulderPhase(
    val type: ShoulderPhaseType,
    val lessonId: String,
    val lessonIndex: Int,
    val setIndex: Int,
    val repIndex: Int,
    val seconds: Float,
    val label: String,
    val side: Int = 1,
    val countValue: Int = 0,
    val toneCue: String? = null,
    val voiceCue: String? = null,
)

data class ShoulderHandbookChapter(
    val id: String,
    val group: String,
    val title: String,
    val summary: String,
    val description: String,
    val demoLessonIds: List<String> = emptyList(),
    val checks: List<Pair<String, String>>,
    val sources: List<Pair<String, String>>,
)

object ShoulderCareCatalog {
    const val REST_SECONDS = 10f
    const val TRANSITION_SECONDS = 10f

    val lessons: Map<String, ShoulderLesson> = linkedMapOf(
        "roll" to ShoulderLesson(
            id = "roll",
            title = "肩部慢绕",
            muscleGroup = "上斜方肌与肩袖周边",
            actionLabel = "肩部慢绕",
            releaseLabel = "回到自然位",
            sets = 2,
            reps = 6,
            moveSec = 3f,
            holdSec = 0f,
            releaseSec = 0f,
            settleSec = 1.5f,
            isContinuousRoll = true,
            steps = listOf("两臂自然放松", "两肩轻轻向上、向后", "两肩回到自然位置"),
            tip = "从肩线看小幅连续绕动，手臂和头保持自然，避免快速甩动。",
            caution = "出现肩部刺痛、手臂串痛、麻木或胸部不适时立即停止。",
            moveCue = "shoulder_roll",
            returnCue = null,
        ),
        "scap" to ShoulderLesson(
            id = "scap",
            title = "肩胛轻收",
            muscleGroup = "菱形肌与中下斜方肌",
            actionLabel = "肩胛轻收",
            releaseLabel = "慢慢松开",
            sets = 2,
            reps = 6,
            moveSec = 2f,
            holdSec = 3f,
            releaseSec = 2f,
            settleSec = 1f,
            setup = "坐稳，手臂自然放松。",
            tip = "看两侧肩胛轻轻向中间靠拢并保持 3 秒，再慢慢松开。留意肩膀高度，避免耸肩或挺腰。",
            caution = "出现刺痛、肩臂串痛或手麻时立即停止。",
            moveCue = "neck_scap_action",
            returnCue = "neck_scap_return",
        ),
        "chin" to ShoulderLesson(
            id = "chin",
            title = "轻收下巴",
            muscleGroup = "颈前深层屈肌",
            actionLabel = "下巴轻收",
            releaseLabel = "慢慢回正",
            sets = 2,
            reps = 6,
            moveSec = 2f,
            holdSec = 3f,
            releaseSec = 2f,
            settleSec = 1f,
            setup = "目光平视，放松肩膀。",
            tip = "轻轻把下巴往后收并保持 3 秒，再回到自然位置。眼睛平视，避免明显低头或仰头。",
            caution = "出现头晕、刺痛、手臂串痛或手麻时立即停止。",
            moveCue = "neck_chin_action",
            returnCue = "neck_chin_return",
        ),
        "turn" to ShoulderLesson(
            id = "turn",
            title = "轻柔左右转头",
            muscleGroup = "颈侧肌群（胸锁乳突肌）",
            actionLabel = "轻轻转头",
            releaseLabel = "慢慢回正",
            sets = 2,
            reps = 8,
            bilateral = true,
            moveSec = 2f,
            holdSec = 2f,
            releaseSec = 2f,
            settleSec = 1f,
            steps = listOf("目光平视，肩线朝前", "转向一侧停 2 秒，回到正中", "停稳后换边，每组左右各 4 次"),
            tip = "用肩线作参照，留意头和肩的方向，两侧只做舒适范围。",
            caution = "出现头晕、眼花、恶心、刺痛或手麻时立即停止。",
            moveCue = null,
            returnCue = "neck_chin_return",
        ),
        "back" to ShoulderLesson(
            id = "back",
            title = "坐姿上背转动",
            muscleGroup = "胸椎旁与上背旋转肌群",
            actionLabel = "轻转上背",
            releaseLabel = "慢慢回正",
            sets = 2,
            reps = 8,
            bilateral = true,
            moveSec = 2f,
            holdSec = 2f,
            releaseSec = 2f,
            settleSec = 1f,
            steps = listOf("脚踩稳，手臂轻抱", "上半身和头一起转并停 2 秒", "回正停稳换边，每组左右各 4 次"),
            tip = "从正面观察骨盆和双膝是否稳定，上半身和头同步转动。",
            caution = "出现明显疼痛、胸部不适、手麻或头晕时立即停止。",
            moveCue = null,
            returnCue = "neck_chin_return",
        ),
        "chest" to ShoulderLesson(
            id = "chest",
            title = "坐姿胸前舒展",
            muscleGroup = "胸大肌与胸前肌群",
            actionLabel = "轻轻打开",
            releaseLabel = "手臂放回",
            sets = 2,
            reps = 5,
            moveSec = 2f,
            holdSec = 4f,
            releaseSec = 2f,
            settleSec = 1f,
            setup = "肩膀放松，双手抬到舒服的低位。",
            tip = "双手轻轻向两侧打开并保持轻柔牵拉 4 秒，再慢慢放回。避免耸肩、掀肋骨或过度后仰。",
            caution = "出现胸痛、压迫、气短或肩部疼痛时立即停止。",
            moveCue = "neck_chest_action",
            returnCue = "neck_chest_return",
        ),
        "nod" to ShoulderLesson(
            id = "nod",
            title = "靠墙轻点头",
            muscleGroup = "颈前深层屈肌",
            actionLabel = "轻轻点头",
            releaseLabel = "慢慢回正",
            sets = 2,
            reps = 6,
            moveSec = 2f,
            holdSec = 3f,
            releaseSec = 2f,
            settleSec = 1f,
            tip = "上背靠稳，后脑轻靠墙面或软垫。做小幅点头并保持 3 秒，再慢慢回正，保持肩膀放松。",
            caution = "引起颈痛加重、头晕、手臂串痛或新发手麻时立即停止。",
            moveCue = "shoulder_nod",
            returnCue = "neck_chin_return",
        ),
        "raise" to ShoulderLesson(
            id = "raise",
            title = "交替向前抬臂",
            muscleGroup = "三角肌前束",
            actionLabel = "手臂向前抬",
            releaseLabel = "慢慢放下",
            sets = 2,
            reps = 8,
            bilateral = true,
            moveSec = 2f,
            holdSec = 1.5f,
            releaseSec = 2f,
            settleSec = 1f,
            tip = "坐稳，空手交替向前抬臂，在舒适高度停 1.5 秒，最高到肩平，每组左右各 4 次。",
            caution = "抬臂引起明显夹痛、串痛或麻木时立即停止。",
            moveCue = "shoulder_raise",
            returnCue = "shoulder_lower",
        ),
        "wall" to ShoulderLesson(
            id = "wall",
            title = "墙面俯卧撑",
            muscleGroup = "胸大肌与三角肌前束",
            actionLabel = "屈肘靠近",
            releaseLabel = "轻轻推回",
            posture = "站姿",
            sets = 2,
            reps = 8,
            moveSec = 2f,
            holdSec = 1f,
            releaseSec = 2f,
            settleSec = 1f,
            tip = "双手在胸口高度与肩同宽撑墙，双脚站稳。弯肘靠近墙面停 1 秒，再轻轻推回，头和躯干一起移动。",
            caution = "出现胸痛、压迫、异常气短或明显肩腕痛时立即停止。",
            moveCue = "shoulder_wall_in",
            returnCue = "shoulder_wall_out",
        ),
    )

    val plans: List<ShoulderPlan> = listOf(
        ShoulderPlan("neck", "颈肩基础", listOf("roll", "scap", "chin", "turn", "back", "chest")),
        ShoulderPlan("front", "前侧肌群", listOf("chin", "nod", "raise", "wall", "chest")),
        ShoulderPlan("balanced", "颈肩综合", listOf("roll", "scap", "chin", "turn", "back", "chest", "nod", "raise", "wall")),
    )

    fun planById(id: String): ShoulderPlan = plans.firstOrNull { it.id == id } ?: plans.first()

    fun lessonById(id: String): ShoulderLesson = lessons[id] ?: lessons.values.first()

    fun buildTimeline(plan: ShoulderPlan): List<ShoulderPhase> {
        val phases = mutableListOf<ShoulderPhase>()
        val firstLessonId = plan.lessonIds.first()
        for (c in listOf(3, 2, 1)) {
            phases += ShoulderPhase(
                type = ShoulderPhaseType.COUNTDOWN,
                lessonId = firstLessonId,
                lessonIndex = 0,
                setIndex = 1,
                repIndex = 0,
                seconds = 1f,
                label = "准备",
                countValue = c,
                toneCue = "count",
                voiceCue = "countdown_$c",
            )
        }
        plan.lessonIds.forEachIndexed { idx, lessonId ->
            val lesson = lessonById(lessonId)
            for (set in 1..lesson.sets) {
                for (rep in 1..lesson.reps) {
                    val side = if (rep % 2 == 1) 1 else -1
                    val dir = if (side == 1) "左" else "右"
                    if (lesson.isContinuousRoll) {
                        phases += ShoulderPhase(
                            type = ShoulderPhaseType.MOVE,
                            lessonId = lessonId,
                            lessonIndex = idx,
                            setIndex = set,
                            repIndex = rep,
                            seconds = lesson.moveSec,
                            label = lesson.actionLabel,
                            side = side,
                            toneCue = "up",
                            voiceCue = lesson.moveCue,
                        )
                        phases += ShoulderPhase(
                            type = ShoulderPhaseType.SETTLE,
                            lessonId = lessonId,
                            lessonIndex = idx,
                            setIndex = set,
                            repIndex = rep,
                            seconds = lesson.settleSec,
                            label = "放松",
                            side = side,
                        )
                        continue
                    }
                    val moveCue = lesson.moveCue ?: "neck_${lessonId}_${if (side == 1) "left" else "right"}"
                    val moveLabel = when (lessonId) {
                        "turn" -> "向${dir}转头"
                        "back" -> "向${dir}转上背"
                        else -> lesson.actionLabel
                    }
                    phases += ShoulderPhase(
                        type = ShoulderPhaseType.MOVE,
                        lessonId = lessonId,
                        lessonIndex = idx,
                        setIndex = set,
                        repIndex = rep,
                        seconds = lesson.moveSec,
                        label = moveLabel,
                        side = side,
                        toneCue = "up",
                        voiceCue = moveCue,
                    )
                    phases += ShoulderPhase(
                        type = ShoulderPhaseType.HOLD,
                        lessonId = lessonId,
                        lessonIndex = idx,
                        setIndex = set,
                        repIndex = rep,
                        seconds = lesson.holdSec,
                        label = "保持",
                        side = side,
                    )
                    phases += ShoulderPhase(
                        type = ShoulderPhaseType.RETURN,
                        lessonId = lessonId,
                        lessonIndex = idx,
                        setIndex = set,
                        repIndex = rep,
                        seconds = lesson.releaseSec,
                        label = lesson.releaseLabel,
                        side = side,
                        toneCue = "down",
                        voiceCue = lesson.returnCue,
                    )
                    phases += ShoulderPhase(
                        type = ShoulderPhaseType.SETTLE,
                        lessonId = lessonId,
                        lessonIndex = idx,
                        setIndex = set,
                        repIndex = rep,
                        seconds = lesson.settleSec,
                        label = "放松",
                        side = side,
                    )
                }
                if (set < lesson.sets) {
                    phases += ShoulderPhase(
                        type = ShoulderPhaseType.REST,
                        lessonId = lessonId,
                        lessonIndex = idx,
                        setIndex = set,
                        repIndex = lesson.reps,
                        seconds = REST_SECONDS,
                        label = "组间休息",
                        toneCue = "change",
                        voiceCue = "shoulder_rest",
                    )
                }
            }
            if (idx < plan.lessonIds.lastIndex) {
                phases += ShoulderPhase(
                    type = ShoulderPhaseType.TRANSITION,
                    lessonId = plan.lessonIds[idx + 1],
                    lessonIndex = idx + 1,
                    setIndex = 1,
                    repIndex = 0,
                    seconds = TRANSITION_SECONDS,
                    label = "换动作",
                    toneCue = "change",
                    voiceCue = "shoulder_next",
                )
            }
        }
        return phases
    }

    fun estimatedMinutes(plan: ShoulderPlan): Int {
        val totalSeconds = buildTimeline(plan).sumOf { it.seconds.toDouble() }
        return (totalSeconds / 60.0).roundToInt().coerceAtLeast(1)
    }

    object Timing {
        const val TONE_TO_VOICE_GAP_MS = 12L
        const val SPEECH_END_MARGIN_MS = 25L
        const val SPEECH_START_MARGIN_MS = 35L

        fun toneDurationMs(toneCue: String?): Long = when (toneCue) {
            "count" -> 80L
            "up", "down" -> 140L
            "change" -> 130L
            else -> 0L
        }

        fun preBeatToneStartMs(boundaryMs: Long, toneDurationMs: Long): Long =
            if (toneDurationMs > 0L) boundaryMs - toneDurationMs - TONE_TO_VOICE_GAP_MS else Long.MAX_VALUE

        fun speechDeadlineMs(boundaryMs: Long, nextToneDurationMs: Long): Long {
            val cutoff = if (nextToneDurationMs > 0L) {
                preBeatToneStartMs(boundaryMs, nextToneDurationMs)
            } else {
                boundaryMs
            }
            return cutoff - SPEECH_END_MARGIN_MS
        }

        fun canFitVoiceInPhase(nowMs: Long, voiceDurationMs: Long, speechDeadlineMs: Long): Boolean =
            nowMs + voiceDurationMs + SPEECH_START_MARGIN_MS <= speechDeadlineMs
    }

    val handbookChapters: List<ShoulderHandbookChapter> = listOf(
        ShoulderHandbookChapter(
            id = "front",
            group = "认识肩颈与活动",
            title = "颈前、肩前和胸前怎么练",
            summary = "用三维解剖看清点头、抬臂和推墙",
            description = "用侧面观察点头的幅度，用斜前方看抬臂时的肩线，再从侧面看推墙时头和躯干的位置。",
            demoLessonIds = listOf("nod", "raise", "wall"),
            checks = listOf(
                "颈前深层屈肌" to lessons.getValue("nod").tip,
                "三角肌前束" to lessons.getValue("raise").tip,
                "胸前肌群" to lessons.getValue("wall").tip,
                "出现不适" to "如果动作引起明显疼痛或症状加重，先停下。原因未明的胸前不适应先就医评估。",
            ),
            sources = listOf(
                "国家体育总局 · 墙式俯卧撑" to "https://www.sport.gov.cn/n20001280/n20001265/n20066978/c24858452/content.html",
            ),
        ),
        ShoulderHandbookChapter(
            id = "upper",
            group = "认识肩颈与活动",
            title = "辨别胸前舒展与胸部不适",
            summary = "看起始位、打开位和停止提示",
            description = "观察双手打开时的肘部和肩线。胸前不适原因未明，或走路、爬楼时反复胸闷，应先就医评估。",
            demoLessonIds = listOf("chest"),
            checks = listOf(
                "看动作范围" to "双手在低于肩的舒适高度轻柔打开，不要强拉或挺腰。",
                "留意异常不适" to "出现胸痛、压迫感或异常气短时立即停止并求助。",
            ),
            sources = listOf(
                "北京市卫生健康委 · 胸痛的识别与处置" to "https://wjw.beijing.gov.cn/bmfw_20143/jkzs/jzjj/202211/t20221102_2850165.html",
            ),
        ),
        ShoulderHandbookChapter(
            id = "desk",
            group = "办公与屏幕",
            title = "把工位调顺手",
            summary = "屏幕、键鼠和前臂支撑",
            description = "先把常用屏幕放在正前方，再调桌椅和键鼠的位置。看屏幕时留意自己是否总在探头、侧转或耸肩。",
            checks = listOf(
                "先调屏幕" to "让视线自然落在屏幕上，字太小时先调大字号。",
                "再调键鼠" to "把常用键鼠拿近，让前臂在舒服的位置有支撑。",
            ),
            sources = listOf(
                "北京市卫生健康委 · 肩颈科普" to "https://wjw.beijing.gov.cn/bmfw_20143/jkzs/jksh/202204/t20220415_2678031.html",
            ),
        ),
        ShoulderHandbookChapter(
            id = "sleep",
            group = "睡眠与恢复",
            title = "试着找合适的枕头支撑",
            summary = "对照仰卧和侧卧",
            description = "仰卧看头颈有没有舒服的承托。侧卧看枕头能否填上肩与头之间的空隙，让头颈和躯干大致连成一线。",
            checks = listOf(
                "看压下去后的高度" to "把头枕上去再判断，床垫下陷和枕头软硬都会影响支撑。",
                "留意反复痛醒" to "颈肩痛反复痛醒、持续或加重时，请及时就医评估。",
            ),
            sources = listOf(
                "北京市卫生健康委 · 缓解颈肩痛选好枕头" to "https://wjw.beijing.gov.cn/bmfw_20143/jkzs/jksh/202310/t20231011_3275456.html",
            ),
        ),
        ShoulderHandbookChapter(
            id = "urgent",
            group = "停练和求助",
            title = "什么情况要停下、就医或拨打 120",
            summary = "按症状判断下一步",
            description = "训练中出现新的不适先停下，按症状选择求助方式。",
            checks = listOf(
                "停止本场" to "手麻、串痛、刺痛或头晕在练中出现或加重，先停止训练并就医评估。",
                "立即求助" to "突然嘴歪、说话不清、一侧无力，或明显胸部压迫伴气短、冷汗，请立即拨打 120。",
            ),
            sources = listOf(
                "首都之窗 · 正确拨打 120" to "https://www.beijing.gov.cn/fuwu/bmfw/sy/jrts/202607/t20260713_4759730.html",
            ),
        ),
    )
}
