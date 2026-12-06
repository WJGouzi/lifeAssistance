package com.lifeassistance.feature.pctrainer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.pcTrainerDataStore: DataStore<Preferences> by preferencesDataStore(name = "pc_trainer_prefs")

enum class ExerciseKind(val label: String) {
    SLOW_HOLD("慢速耐力"),
    QUICK_PULSE("快收闪击"),
    LADDER("阶梯组合"),
    PYRAMID("金字塔递增"),
    REVERSE_RELAX("逆向放松"),
}

data class ExerciseBlock(
    val name: String,
    val kind: ExerciseKind,
    val sets: Int,
    val reps: Int,
    val contractSec: Int,
    val relaxSec: Int,
    val restBetweenSetsSec: Int = 15,
    val posture: String,
    val cueHint: String,
) {
    val estimatedSeconds: Int
        get() = sets * reps * (contractSec + relaxSec) + (sets - 1).coerceAtLeast(0) * restBetweenSetsSec
}

data class PlanStage(
    val dayStart: Int,
    val dayEnd: Int,
    val rangeLabel: String,
    val title: String,
    val posture: String,
    val exercises: List<ExerciseBlock>,
) {
    val totalMinutesText: String
        get() {
            val totalSec = exercises.sumOf { it.estimatedSeconds }
            val min = totalSec / 60
            val sec = totalSec % 60
            return if (sec == 0) "${min} 分钟" else "${min} 分 ${sec} 秒"
        }
}

data class TutorialPoint(
    val title: String,
    val detail: String,
)

data class TrainingPlan(
    val id: String,
    val tabLabel: String,
    val name: String,
    val totalDays: Int,
    val headline: String,
    val summaryLine: String,
    val stages: List<PlanStage>,
    val tutorials: List<TutorialPoint>,
)

data class PcTrainerState(
    val activePlanId: String? = null,
    val planStartDateIso: String? = null,
    val completedDatesIso: Set<String> = emptySet(),
    val rpeDeltaSec: Int = 0,
    val lastRpeLabel: String? = null,
    val customContractSec: Int = 5,
    val customRelaxSec: Int = 5,
    val customSets: Int = 3,
    val customReps: Int = 8,
    val morningReminderEnabled: Boolean = true,
    val noonReminderEnabled: Boolean = true,
    val nightReminderEnabled: Boolean = true,
    val customReminderTimes: Set<String> = emptySet(),
) {
    val trainedDaysCount: Int
        get() {
            val start = planStartDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: return completedDatesIso.size
            return completedDatesIso.count { iso ->
                val d = runCatching { LocalDate.parse(iso) }.getOrNull()
                d != null && !d.isBefore(start)
            }
        }
}

@Singleton
class PcTrainerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyPlanId = stringPreferencesKey("active_plan_id_v2")
    private val keyPlanStartDate = stringPreferencesKey("plan_start_date_iso")
    private val keyCompletedDates = stringSetPreferencesKey("completed_dates_iso")
    private val keyRpeDelta = intPreferencesKey("rpe_delta_sec")
    private val keyLastRpe = stringPreferencesKey("last_rpe_label")
    private val keyCustomContract = intPreferencesKey("custom_contract_sec")
    private val keyCustomRelax = intPreferencesKey("custom_relax_sec")
    private val keyCustomSets = intPreferencesKey("custom_sets")
    private val keyCustomReps = intPreferencesKey("custom_reps")
    private val keyMorning = booleanPreferencesKey("reminder_morning")
    private val keyNoon = booleanPreferencesKey("reminder_noon")
    private val keyNight = booleanPreferencesKey("reminder_night")
    private val keyCustomTimes = stringSetPreferencesKey("reminder_custom_times_v2")

    val allPlans: List<TrainingPlan> = listOf(
        TrainingPlan(
            id = "beginner",
            tabLabel = "零基础",
            name = "零基础入门",
            totalDays = 3,
            headline = "仰卧屈膝位 · 建立盆底神经感知",
            summaryLine = "3 天周期 · 每日 1 阶段 · 3s 慢收 / 3s 彻底放松",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 1,
                    rangeLabel = "Day 1",
                    title = "感知定位与轻度募集",
                    posture = "仰卧屈膝",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 5, contractSec = 3, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "轻度 4 成力唤醒盆底感觉"),
                        ExerciseBlock("基础慢收定位", ExerciseKind.SLOW_HOLD, sets = 3, reps = 6, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "仅用 5 成力，小腹与臀部完全松软"),
                        ExerciseBlock("轻度快收神经募集", ExerciseKind.QUICK_PULSE, sets = 2, reps = 6, contractSec = 2, relaxSec = 3, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "快收即放，感受回弹"),
                        ExerciseBlock("逆向凯格尔深呼吸", ExerciseKind.REVERSE_RELAX, sets = 1, reps = 5, contractSec = 3, relaxSec = 7, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "吸气时感受盆底像降落伞下沉"),
                    ),
                ),
                PlanStage(
                    dayStart = 2,
                    dayEnd = 2,
                    rangeLabel = "Day 2",
                    title = "稳定节拍与呼吸配合",
                    posture = "仰卧屈膝",
                    exercises = listOf(
                        ExerciseBlock("4s 稳定慢收", ExerciseKind.SLOW_HOLD, sets = 3, reps = 5, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "呼气匀速上提，严禁屏气"),
                    ),
                ),
                PlanStage(
                    dayStart = 3,
                    dayEnd = 3,
                    rangeLabel = "Day 3",
                    title = "慢肌耐力 + 快肌初醒",
                    posture = "仰卧屈膝",
                    exercises = listOf(
                        ExerciseBlock("4s 耐力慢收", ExerciseKind.SLOW_HOLD, sets = 2, reps = 5, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "保持盆底中心孤立微动"),
                        ExerciseBlock("快肌初激活", ExerciseKind.QUICK_PULSE, sets = 2, reps = 5, contractSec = 2, relaxSec = 3, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "干脆利落收紧后立即归零放松"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("1:1 放松法则", "收缩 3 秒必须配足 3 秒彻底放松，避免盆底高张力。"),
                TutorialPoint("逆向凯格尔 (Reverse Kegel)", "吸气时向下沉展放松，确保每次发力前肌纤维完全归位。"),
            ),
        ),
        TrainingPlan(
            id = "week_activate",
            tabLabel = "7天激活",
            name = "7天激活计划",
            totalDays = 7,
            headline = "仰卧过渡坐姿 · 快慢肌协同激活",
            summaryLine = "7 天周期 · 3 个递进阶段 · 慢肌耐力 + 快肌脉冲",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 2,
                    rangeLabel = "Day 1–2",
                    title = "仰卧慢肌耐力建立",
                    posture = "仰卧",
                    exercises = listOf(
                        ExerciseBlock("5s 慢肌保持", ExerciseKind.SLOW_HOLD, sets = 2, reps = 6, contractSec = 5, relaxSec = 5, posture = "仰卧", cueHint = "匀速呼气上提至 7 成力"),
                        ExerciseBlock("快收闪击", ExerciseKind.QUICK_PULSE, sets = 2, reps = 8, contractSec = 1, relaxSec = 2, posture = "仰卧", cueHint = "1 秒爆发收紧，立即回弹放松"),
                    ),
                ),
                PlanStage(
                    dayStart = 3,
                    dayEnd = 5,
                    rangeLabel = "Day 3–5",
                    title = "坐姿抗重力过渡",
                    posture = "端坐",
                    exercises = listOf(
                        ExerciseBlock("坐姿 5s 耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 6, contractSec = 5, relaxSec = 5, posture = "端坐", cueHint = "双脚平放地面，大腿内侧不夹紧"),
                        ExerciseBlock("快肌连击脉冲", ExerciseKind.QUICK_PULSE, sets = 2, reps = 8, contractSec = 1, relaxSec = 1, posture = "端坐", cueHint = "保持节奏清晰，不憋气"),
                    ),
                ),
                PlanStage(
                    dayStart = 6,
                    dayEnd = 7,
                    rangeLabel = "Day 6–7",
                    title = "神经募集综合巩固",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("6s 深度保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 6, contractSec = 6, relaxSec = 5, posture = "坐姿", cueHint = "尾声稳住核心不借力"),
                        ExerciseBlock("练后逆向放松", ExerciseKind.REVERSE_RELAX, sets = 1, reps = 4, contractSec = 2, relaxSec = 5, posture = "坐姿", cueHint = "深腹式呼吸彻底释放盆底压力"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("快慢肌协同", "慢肌负责持久支撑，快肌负责瞬间控制，交替训练效果最佳。"),
                TutorialPoint("坐姿纠偏", "坐姿更容易代偿夹臀，练前先轻拍臀部确认处于松软状态。"),
            ),
        ),
        TrainingPlan(
            id = "month_challenge",
            tabLabel = "1个月挑战",
            name = "1个月挑战",
            totalDays = 30,
            headline = "阶梯超负荷进阶 · 坐姿/站姿抗重力",
            summaryLine = "30 天周期 · 4 大科学阶段 · 阶梯组合 + 腹压反射",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 7,
                    rangeLabel = "Day 1–7",
                    title = "第一周 · 基础力量夯实",
                    posture = "仰卧/坐姿",
                    exercises = listOf(
                        ExerciseBlock("5s 稳定慢收", ExerciseKind.SLOW_HOLD, sets = 2, reps = 6, contractSec = 5, relaxSec = 5, posture = "坐姿", cueHint = "呼气提拉，保持肩颈放松"),
                        ExerciseBlock("快收闪击", ExerciseKind.QUICK_PULSE, sets = 2, reps = 8, contractSec = 1, relaxSec = 2, posture = "坐姿", cueHint = "快速提拉后立刻归零"),
                    ),
                ),
                PlanStage(
                    dayStart = 8,
                    dayEnd = 15,
                    rangeLabel = "Day 8–15",
                    title = "第二周 · 阶梯组合进阶",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯快闪组", ExerciseKind.LADDER, sets = 2, reps = 6, contractSec = 2, relaxSec = 2, posture = "站姿", cueHint = "逐次叠加发力深度"),
                        ExerciseBlock("6s 慢收长憋", ExerciseKind.SLOW_HOLD, sets = 2, reps = 6, contractSec = 6, relaxSec = 5, posture = "站姿", cueHint = "站姿抗重力，小腹保持平缓"),
                    ),
                ),
                PlanStage(
                    dayStart = 16,
                    dayEnd = 23,
                    rangeLabel = "Day 16–23",
                    title = "第三周 · 抗重力高耐力",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("8s 高耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 6, contractSec = 8, relaxSec = 6, posture = "站姿", cueHint = "维持均匀细长呼气"),
                        ExerciseBlock("高频爆发脉冲", ExerciseKind.QUICK_PULSE, sets = 2, reps = 10, contractSec = 1, relaxSec = 1, posture = "站姿", cueHint = "快收不拖泥带水"),
                    ),
                ),
                PlanStage(
                    dayStart = 24,
                    dayEnd = 30,
                    rangeLabel = "Day 24–30",
                    title = "第四周 · 巅峰综合与长耐力过渡",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("金字塔递增保持", ExerciseKind.PYRAMID, sets = 2, reps = 5, contractSec = 9, relaxSec = 10, restBetweenSetsSec = 20, posture = "站姿", cueHint = "稳住张力不借臀力"),
                        ExerciseBlock("20s 亚极量长耐力", ExerciseKind.SLOW_HOLD, sets = 1, reps = 1, contractSec = 20, relaxSec = 25, restBetweenSetsSec = 20, posture = "站姿", cueHint = "保持 5 成力，全程均匀呼吸严禁憋气"),
                        ExerciseBlock("逆向深呼吸恢复", ExerciseKind.REVERSE_RELAX, sets = 1, reps = 4, contractSec = 3, relaxSec = 7, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "彻底释放盆底肌群"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("阶梯组合 (The Ladder)", "3 次快收闪击后紧接 1 次 6~8 秒长憋，全面刺激快慢肌。"),
                TutorialPoint("腹压反射 (The Knack)", "咳嗽或搬重物前先瞬间预收 PC 肌，形成日常保护反射。"),
            ),
        ),
        TrainingPlan(
            id = "endurance_challenge",
            tabLabel = "耐力挑战",
            name = "耐力挑战（30s专项）",
            totalDays = 14,
            headline = "14 天长耐力进阶 · 从 15s 循序突破至 30s 稳定保持",
            summaryLine = "14 天专项 · 每课 8–11 分钟 · 呼吸热身 + 15~30s 长耐力 + 快肌唤醒 + 逆向放松",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 4,
                    rangeLabel = "Day 1–4",
                    title = "第一阶段 · 15s 亚极量耐力建立",
                    posture = "仰卧/坐姿",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 2, reps = 5, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "预热盆底肌群，保持自然腹式呼吸"),
                        ExerciseBlock("15s 持续耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 2, contractSec = 15, relaxSec = 20, restBetweenSetsSec = 20, posture = "坐姿", cueHint = "保持 5 成亚极量发力，严禁屏气"),
                        ExerciseBlock("快收弹性恢复", ExerciseKind.QUICK_PULSE, sets = 2, reps = 6, contractSec = 2, relaxSec = 3, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "恢复快肌灵敏度"),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 1, reps = 5, contractSec = 3, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "充分释放长时间收缩后的张力"),
                    ),
                ),
                PlanStage(
                    dayStart = 5,
                    dayEnd = 9,
                    rangeLabel = "Day 5–9",
                    title = "第二阶段 · 20s 抗重力耐力进阶",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯预热组", ExerciseKind.LADDER, sets = 2, reps = 6, contractSec = 5, relaxSec = 6, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "平稳过渡到长保持状态"),
                        ExerciseBlock("20s 持续耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 2, contractSec = 20, relaxSec = 25, restBetweenSetsSec = 20, posture = "站姿", cueHint = "5~6 成力稳住，听语音伴随匀速呼吸"),
                        ExerciseBlock("快收闪击组", ExerciseKind.QUICK_PULSE, sets = 2, reps = 8, contractSec = 2, relaxSec = 3, restBetweenSetsSec = 15, posture = "站姿", cueHint = "避免盆底僵硬，激活爆发弹性"),
                        ExerciseBlock("深度逆向放松", ExerciseKind.REVERSE_RELAX, sets = 1, reps = 5, contractSec = 3, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "彻底下沉舒展"),
                    ),
                ),
                PlanStage(
                    dayStart = 10,
                    dayEnd = 14,
                    rangeLabel = "Day 10–14",
                    title = "第三阶段 · 30s 巅峰长耐力突破",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("标准耐力热身", ExerciseKind.SLOW_HOLD, sets = 2, reps = 5, contractSec = 6, relaxSec = 7, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "激活慢缩肌纤维"),
                        ExerciseBlock("30s 巅峰等长耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 2, contractSec = 30, relaxSec = 30, restBetweenSetsSec = 25, posture = "站姿", cueHint = "5 成亚极量稳住全程，保持平稳腹式呼吸切勿屏气"),
                        ExerciseBlock("快收神经收尾", ExerciseKind.QUICK_PULSE, sets = 2, reps = 6, contractSec = 2, relaxSec = 3, restBetweenSetsSec = 15, posture = "站姿", cueHint = "保持肌肉控制灵敏度"),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 4, contractSec = 3, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "30s 耐力后必做，彻底防止盆底高张力"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("亚极量 5 成力原则", "15s–30s 长耐力切忌 100% 死命夹紧，应控制在 50%–60% 温和张力并全程保持自然腹式呼吸。"),
                TutorialPoint("强制等时放松与逆向收尾", "每次 30s 保持后必须配足 30s 彻底放松，并在课尾完成逆向凯格尔，杜绝盆底肌过紧。"),
            ),
        ),
        TrainingPlan(
            id = "long_term",
            tabLabel = "长期巩固",
            name = "长期巩固计划",
            totalDays = 60,
            headline = "60 天站姿巅峰耐力与金字塔维持",
            summaryLine = "60 天周期 · 3 大巩固阶段 · 10s 巅峰耐力 + 逆向放松",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 20,
                    rangeLabel = "Day 1–20",
                    title = "耐力巩固期",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("8s 站姿保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 6, contractSec = 8, relaxSec = 6, posture = "站姿", cueHint = "自然呼吸不憋气"),
                        ExerciseBlock("快肌保持敏感度", ExerciseKind.QUICK_PULSE, sets = 2, reps = 8, contractSec = 1, relaxSec = 1, posture = "站姿", cueHint = "瞬发瞬收"),
                    ),
                ),
                PlanStage(
                    dayStart = 21,
                    dayEnd = 40,
                    rangeLabel = "Day 21–40",
                    title = "30s 长耐力强化期",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("10s 标准耐力组", ExerciseKind.PYRAMID, sets = 2, reps = 5, contractSec = 10, relaxSec = 11, restBetweenSetsSec = 20, posture = "站姿", cueHint = "全程小腹松软"),
                        ExerciseBlock("30s 长时间等长收紧", ExerciseKind.SLOW_HOLD, sets = 1, reps = 2, contractSec = 30, relaxSec = 30, restBetweenSetsSec = 20, posture = "站姿", cueHint = "5 成亚极量发力，全程腹式呼吸切勿屏气"),
                    ),
                ),
                PlanStage(
                    dayStart = 41,
                    dayEnd = 60,
                    rangeLabel = "Day 41–60",
                    title = "长效维持与弹性放松",
                    posture = "站姿/仰卧",
                    exercises = listOf(
                        ExerciseBlock("30s 巅峰长耐力维持", ExerciseKind.SLOW_HOLD, sets = 1, reps = 2, contractSec = 30, relaxSec = 30, restBetweenSetsSec = 20, posture = "站姿", cueHint = "稳定维持 5~6 成张力，自然呼吸"),
                        ExerciseBlock("深度逆向放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 4, contractSec = 3, relaxSec = 7, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "维持肌群弹性与舒展"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("金字塔递增组", "长周期内稳步拉长保持时间，避免肌肉疲劳堆积。"),
                TutorialPoint("练后必做逆向放松", "高强度训练后务必充分深呼吸放松，防止盆底紧张。"),
            ),
        ),
        TrainingPlan(
            id = "custom",
            tabLabel = "自定义",
            name = "自定义节拍计划",
            totalDays = 21,
            headline = "自由编排收缩/放松秒数、次数与组数",
            summaryLine = "21 天习惯周期 · 完全自定义负荷 · 支持 RPE 自适应微调",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 21,
                    rangeLabel = "Day 1–21",
                    title = "自定义节拍训练",
                    posture = "自由体位",
                    exercises = listOf(
                        ExerciseBlock("自定义节拍主训练", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 5, relaxSec = 5, posture = "自由体位", cueHint = "按个人体感自由掌控节奏"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("RPE 自适应联动", "每次练后反馈「太轻松」下次自动 +1s，「有点吃力」自动 -1s 降载。"),
                TutorialPoint("防代偿铁律", "任何强度下都不可屏气、收紧腹肌或夹紧臀部。"),
            ),
        ),
    )

    val state: Flow<PcTrainerState> = context.pcTrainerDataStore.data.map { prefs ->
        PcTrainerState(
            activePlanId = prefs[keyPlanId],
            planStartDateIso = prefs[keyPlanStartDate],
            completedDatesIso = prefs[keyCompletedDates] ?: emptySet(),
            rpeDeltaSec = prefs[keyRpeDelta] ?: 0,
            lastRpeLabel = prefs[keyLastRpe],
            customContractSec = prefs[keyCustomContract] ?: 5,
            customRelaxSec = prefs[keyCustomRelax] ?: 5,
            customSets = prefs[keyCustomSets] ?: 3,
            customReps = prefs[keyCustomReps] ?: 8,
            morningReminderEnabled = prefs[keyMorning] ?: true,
            noonReminderEnabled = prefs[keyNoon] ?: true,
            nightReminderEnabled = prefs[keyNight] ?: true,
            customReminderTimes = prefs[keyCustomTimes] ?: emptySet(),
        )
    }

    fun resolvePlan(state: PcTrainerState, planId: String): TrainingPlan {
        val base = allPlans.firstOrNull { it.id == planId } ?: allPlans.first()
        return if (base.id == "custom") {
            val block = ExerciseBlock(
                name = "自定义节拍主训练",
                kind = ExerciseKind.SLOW_HOLD,
                sets = state.customSets,
                reps = state.customReps,
                contractSec = state.customContractSec,
                relaxSec = state.customRelaxSec,
                posture = "自由体位",
                cueHint = "按自定义节奏呼吸发力，小腹与臀部保持松软",
            )
            base.copy(
                summaryLine = "${state.customSets} 组 × ${state.customReps} 次 · 收缩 ${state.customContractSec}s / 放松 ${state.customRelaxSec}s",
                stages = listOf(
                    PlanStage(
                        dayStart = 1,
                        dayEnd = 21,
                        rangeLabel = "Day 1–21",
                        title = "自定义节拍主课表",
                        posture = "自由体位",
                        exercises = listOf(block),
                    )
                ),
            )
        } else {
            base
        }
    }

    /**
     * Resolves today's exact executable stage for the active plan, applying any RPE adaptive delta.
     */
    fun resolveTodayStage(state: PcTrainerState, plan: TrainingPlan): PlanStage {
        val currentDay = (state.trainedDaysCount + 1).coerceIn(1, plan.totalDays)
        val stage = plan.stages.firstOrNull { currentDay in it.dayStart..it.dayEnd } ?: plan.stages.last()
        if (state.rpeDeltaSec == 0) return stage
        return stage.copy(
            exercises = stage.exercises.map { ex ->
                if (ex.kind == ExerciseKind.SLOW_HOLD || ex.kind == ExerciseKind.PYRAMID) {
                    ex.copy(contractSec = (ex.contractSec + state.rpeDeltaSec).coerceIn(2, 12))
                } else {
                    ex
                }
            }
        )
    }

    suspend fun selectPlan(planId: String) {
        val todayIso = LocalDate.now().toString()
        context.pcTrainerDataStore.edit { prefs ->
            prefs[keyPlanId] = planId
            prefs[keyPlanStartDate] = todayIso
            prefs[keyRpeDelta] = 0
            prefs.remove(keyLastRpe)
        }
    }

    suspend fun updateCustomPlan(contractSec: Int, relaxSec: Int, sets: Int, reps: Int) {
        context.pcTrainerDataStore.edit {
            it[keyCustomContract] = contractSec.coerceIn(2, 30)
            it[keyCustomRelax] = relaxSec.coerceIn(2, 35)
            it[keyCustomSets] = sets.coerceIn(1, 6)
            it[keyCustomReps] = reps.coerceIn(1, 15)
        }
    }

    /**
     * Records today's training completion into the calendar and applies RPE adaptive linkage
     * to the active training plan (both built-in plans via rpeDeltaSec and custom plan).
     */
    suspend fun recordSessionCompleted(rpeLevel: Int) {
        val todayIso = LocalDate.now().toString()
        context.pcTrainerDataStore.edit { prefs ->
            val dates = (prefs[keyCompletedDates] ?: emptySet()).toMutableSet()
            dates.add(todayIso)
            prefs[keyCompletedDates] = dates

            val currentDelta = prefs[keyRpeDelta] ?: 0
            val (nextDelta, label) = when (rpeLevel) {
                0 -> (currentDelta + 1).coerceAtMost(3) to "上次体感偏轻松，已自动加量 +1s"
                2 -> (currentDelta - 1).coerceAtLeast(-2) to "上次体感偏吃力，已自动降载 -1s"
                else -> currentDelta to "上次体感刚刚好，保持当前负荷"
            }
            prefs[keyRpeDelta] = nextDelta
            prefs[keyLastRpe] = label

            if (prefs[keyPlanId] == "custom") {
                val contract = prefs[keyCustomContract] ?: 5
                if (rpeLevel == 0) prefs[keyCustomContract] = (contract + 1).coerceAtMost(12)
                if (rpeLevel == 2) prefs[keyCustomContract] = (contract - 1).coerceAtLeast(2)
            }
        }
    }

    suspend fun setReminderEnabled(slot: String, enabled: Boolean) {
        context.pcTrainerDataStore.edit {
            when (slot) {
                "morning" -> it[keyMorning] = enabled
                "noon" -> it[keyNoon] = enabled
                "night" -> it[keyNight] = enabled
            }
        }
    }

    suspend fun addCustomReminderTime(timeText: String) {
        context.pcTrainerDataStore.edit { prefs ->
            val next = (prefs[keyCustomTimes] ?: emptySet()).toMutableSet()
            next.add(timeText)
            prefs[keyCustomTimes] = next
        }
    }

    suspend fun removeCustomReminderTime(timeText: String) {
        context.pcTrainerDataStore.edit { prefs ->
            val next = (prefs[keyCustomTimes] ?: emptySet()).toMutableSet()
            next.remove(timeText)
            prefs[keyCustomTimes] = next
        }
    }
}
