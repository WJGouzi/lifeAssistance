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
import com.lifeassistance.core.toolapi.BackupContributor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

private val Context.pcTrainerDataStore: DataStore<Preferences> by preferencesDataStore(name = "pc_trainer_prefs")

enum class ExerciseKind(val label: String) {
    SLOW_HOLD("慢速耐力"),
    QUICK_PULSE("爆发训练"),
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

enum class PcReminderPreset(val id: String, val title: String, val subtitle: String, val requestCode: Int) {
    MORNING("morning", "早间提醒", "仰卧激活", 1001),
    NOON("noon", "午间提醒", "坐姿快收", 1002),
    NIGHT("night", "晚间提醒", "深度耐力", 1003),
}

const val DEFAULT_CUSTOM_REMINDER_TITLE = "自定义提醒"

@Serializable
data class PcTrainerState(
    val activePlanId: String? = null,
    val planStartDateIso: String? = null,
    val completedDatesIso: Set<String> = emptySet(),
    val rpeDeltaSec: Int = 0,
    val lastRpeLabel: String? = null,
    val customContractSec: Int = 6,
    val customRelaxSec: Int = 7,
    val customSets: Int = 4,
    val customReps: Int = 10,
    val morningReminderEnabled: Boolean = false,
    val noonReminderEnabled: Boolean = false,
    val nightReminderEnabled: Boolean = false,
    val morningReminderTime: String = "08:00",
    val noonReminderTime: String = "12:30",
    val nightReminderTime: String = "22:00",
    val customReminderTimes: Set<String> = emptySet(),
    val deletedReminderPresets: Set<String> = emptySet(),
    val presetReminderTitles: Map<String, String> = emptyMap(),
    val customReminderTitles: Map<String, String> = emptyMap(),
    val disabledCustomReminderTimes: Set<String> = emptySet(),
) {
    fun presetEnabled(preset: PcReminderPreset): Boolean =
        preset.id !in deletedReminderPresets && when (preset) {
            PcReminderPreset.MORNING -> morningReminderEnabled
            PcReminderPreset.NOON -> noonReminderEnabled
            PcReminderPreset.NIGHT -> nightReminderEnabled
        }

    fun presetTime(preset: PcReminderPreset): String = when (preset) {
        PcReminderPreset.MORNING -> morningReminderTime
        PcReminderPreset.NOON -> noonReminderTime
        PcReminderPreset.NIGHT -> nightReminderTime
    }

    fun presetTitle(preset: PcReminderPreset): String = presetReminderTitles[preset.id] ?: preset.title

    fun customTitle(time: String): String = customReminderTitles[time] ?: DEFAULT_CUSTOM_REMINDER_TITLE

    fun customReminderEnabled(time: String): Boolean =
        time in customReminderTimes && time !in disabledCustomReminderTimes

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
) : BackupContributor {
    override val key: String = "pc_trainer"
    override val backupFolderName: String = "PC肌训练"
    private val backupJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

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
    private val keyMorningTime = stringPreferencesKey("reminder_morning_time")
    private val keyNoonTime = stringPreferencesKey("reminder_noon_time")
    private val keyNightTime = stringPreferencesKey("reminder_night_time")
    private val keyCustomTimes = stringSetPreferencesKey("reminder_custom_times_v2")
    private val keyDisabledCustomTimes = stringSetPreferencesKey("reminder_disabled_custom_times")
    private val keyDeletedPresets = stringSetPreferencesKey("reminder_deleted_presets")
    private val keyPresetTitles = stringPreferencesKey("reminder_preset_titles")
    private val keyCustomTitles = stringPreferencesKey("reminder_custom_titles")

    private fun readTitles(prefs: Preferences, key: Preferences.Key<String>): Map<String, String> =
        prefs[key]?.let { backupJson.decodeFromString<Map<String, String>>(it) }.orEmpty()

    private fun enabledKey(preset: PcReminderPreset): Preferences.Key<Boolean> = when (preset) {
        PcReminderPreset.MORNING -> keyMorning
        PcReminderPreset.NOON -> keyNoon
        PcReminderPreset.NIGHT -> keyNight
    }

    private fun timeKey(preset: PcReminderPreset): Preferences.Key<String> = when (preset) {
        PcReminderPreset.MORNING -> keyMorningTime
        PcReminderPreset.NOON -> keyNoonTime
        PcReminderPreset.NIGHT -> keyNightTime
    }

    val allPlans: List<TrainingPlan> = listOf(
        TrainingPlan(
            id = "beginner",
            tabLabel = "零基础",
            name = "零基础入门",
            totalDays = 7,
            headline = "仰卧屈膝过渡坐姿 · 建立盆底精准神经感知（临床专家审核）",
            summaryLine = "7 天周期 · 3 大阶段 · 每课 8–10 分钟 · 50% 轻柔募集 + 爆发训练 + 逆向放松",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 2,
                    rangeLabel = "Day 1–2",
                    title = "感知定位与神经募集",
                    posture = "仰卧屈膝",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 6, contractSec = 3, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "40% 轻柔发力唤醒盆底，保持自然呼吸"),
                        ExerciseBlock("基础慢收定位", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 4, relaxSec = 6, restBetweenSetsSec = 20, posture = "仰卧屈膝", cueHint = "50–60% 力（RPE 5–6），小腹与臀部完全松软"),
                        ExerciseBlock("轻度爆发训练", ExerciseKind.QUICK_PULSE, sets = 2, reps = 8, contractSec = 1, relaxSec = 3, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("逆向凯格尔深呼吸", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 5, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "吸气时肋骨扩张，盆底肌自然舒展下沉，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 3,
                    dayEnd = 4,
                    rangeLabel = "Day 3–4",
                    title = "稳定节拍与呼吸配合",
                    posture = "仰卧屈膝",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 6, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "呼气轻提、吸气沉展，建立呼吸联动"),
                        ExerciseBlock("仰卧爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 8, contractSec = 1, relaxSec = 3, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("5s 稳定慢收耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 5, relaxSec = 6, restBetweenSetsSec = 20, posture = "仰卧屈膝", cueHint = "呼气匀速上提至 60% 力，严禁屏气借力"),
                        ExerciseBlock("逆向凯格尔深呼吸", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 5, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "吸气时盆底如花朵绽放般自然放松"),
                    ),
                ),
                PlanStage(
                    dayStart = 5,
                    dayEnd = 7,
                    rangeLabel = "Day 5–7",
                    title = "慢肌进阶与坐姿过渡",
                    posture = "仰卧/端坐",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 6, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "先在仰卧位找准孤立发力感"),
                        ExerciseBlock("坐姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 2, reps = 10, contractSec = 1, relaxSec = 3, restBetweenSetsSec = 15, posture = "端坐", cueHint = "快提快放、每次放松彻底归零，大腿内侧不夹紧"),
                        ExerciseBlock("5s 慢肌进阶保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 5, relaxSec = 7, restBetweenSetsSec = 20, posture = "端坐", cueHint = "保持盆底中心孤立上提，放松时长大于发力时长"),
                        ExerciseBlock("逆向凯格尔深呼吸", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "彻底释压，预防新手期盆底紧张"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("专家审核 · 1:1.5 安全放松法则", "新手期收缩后必须配足 1.2–1.5 倍彻底放松时间，力度控制在 50–60%（RPE 5–6），严防盆底高张力。"),
                TutorialPoint("爆发训练铁律", "爆发训练强调「快提快放、完全归零、绝不憋气」，严禁屏气向下推挤（Valsalva）。"),
                TutorialPoint("逆向凯格尔安全口诀", "吸气时肋骨自然扩张，让盆底肌被动舒展下沉，零主动向下用力。"),
            ),
        ),
        TrainingPlan(
            id = "week_activate",
            tabLabel = "14天激活",
            name = "14天激活计划",
            totalDays = 14,
            headline = "仰卧→坐姿→站姿抗重力 · 快慢肌协同激活（临床专家审核）",
            summaryLine = "14 天周期 · 建议每周 5–6 练 · 每课 10–12 分钟 · 先爆发后耐力科学排序",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 4,
                    rangeLabel = "Day 1–4",
                    title = "仰卧快慢肌协同建立",
                    posture = "仰卧",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "40% 轻柔预热盆底肌群"),
                        ExerciseBlock("仰卧爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("5s 慢肌耐力主训", ExerciseKind.SLOW_HOLD, sets = 3, reps = 9, contractSec = 5, relaxSec = 7, restBetweenSetsSec = 20, posture = "仰卧", cueHint = "匀速呼气上提至 70% 力，放松期彻底归零"),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 5, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气自然舒展下沉，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 5,
                    dayEnd = 9,
                    rangeLabel = "Day 5–9",
                    title = "坐姿抗重力进阶",
                    posture = "端坐",
                    exercises = listOf(
                        ExerciseBlock("坐姿呼吸热身", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "端坐", cueHint = "双脚平放地面，轻拍臀部确认松软"),
                        ExerciseBlock("坐姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "端坐", cueHint = "快提快放、完全归零，大腿内侧不夹紧"),
                        ExerciseBlock("6s 坐姿抗重力耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 9, contractSec = 6, relaxSec = 8, restBetweenSetsSec = 20, posture = "端坐", cueHint = "70% 力稳住上提，严禁屏气与收紧腹肌"),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "彻底释放盆底压力，恢复弹性基线"),
                    ),
                ),
                PlanStage(
                    dayStart = 10,
                    dayEnd = 14,
                    rangeLabel = "Day 10–14",
                    title = "站姿过渡与神经巩固",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯呼吸预热", ExerciseKind.LADDER, sets = 1, reps = 8, contractSec = 4, relaxSec = 6, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "4 秒内逐级平稳上提，放松彻底归零"),
                        ExerciseBlock("坐姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "保持爆发干脆利落，每次完全松开"),
                        ExerciseBlock("7s 深度耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 7, relaxSec = 9, restBetweenSetsSec = 25, posture = "站姿", cueHint = "站姿抗重力，保持 70–75% 力与细长呼气"),
                        ExerciseBlock("深度逆向放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "深腹式呼吸彻底释放盆底肌群"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("先爆发后耐力排序", "先在神经精力充沛时完成快肌「爆发训练」，再进入慢肌耐力主训，募集质量更高且不易代偿。"),
                TutorialPoint("每周 5–6 练节奏", "建议每练 5–6 天安排 1 天纯逆向呼吸放松日，若出现会阴酸坠感或难以放松，应暂停收缩仅做呼吸舒展。"),
            ),
        ),
        TrainingPlan(
            id = "month_challenge",
            tabLabel = "1个月挑战",
            name = "1个月挑战",
            totalDays = 30,
            headline = "30 天超负荷进阶 · 坐姿/站姿抗重力全维度强化（临床专家审核）",
            summaryLine = "30 天周期 · 4 大科学阶段 · 每课 11–14 分钟 · 爆发训练 + 阶梯/金字塔 + 20s 亚极量长耐力",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 7,
                    rangeLabel = "Day 1–7",
                    title = "第一周 · 基础力量夯实",
                    posture = "坐姿",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "呼气提拉，保持肩颈与小腹松软"),
                        ExerciseBlock("坐姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("6s 稳定慢收耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 9, contractSec = 6, relaxSec = 8, restBetweenSetsSec = 20, posture = "坐姿", cueHint = "70–75% 力匀速保持，放松彻底下沉"),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 5, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气自然舒展下沉，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 8,
                    dayEnd = 15,
                    rangeLabel = "Day 8–15",
                    title = "第二周 · 阶梯组合与抗重力",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯组合预热", ExerciseKind.LADDER, sets = 2, reps = 6, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "逐级平稳叠加发力深度，不借腹臀力"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "站姿", cueHint = "站姿快提快放、每次完全归零"),
                        ExerciseBlock("7s 抗重力耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 7, relaxSec = 9, restBetweenSetsSec = 25, posture = "站姿", cueHint = "站姿抗重力，小腹保持平缓，匀速吐气"),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "彻底释压恢复肌纤维长度"),
                    ),
                ),
                PlanStage(
                    dayStart = 16,
                    dayEnd = 23,
                    rangeLabel = "Day 16–23",
                    title = "第三周 · 高耐力与高频爆发",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯进阶激活", ExerciseKind.LADDER, sets = 2, reps = 6, contractSec = 4, relaxSec = 6, restBetweenSetsSec = 15, posture = "站姿", cueHint = "平稳激活盆底深层肌纤维"),
                        ExerciseBlock("高频爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "站姿", cueHint = "干脆利落收紧后立即归零，绝不憋气"),
                        ExerciseBlock("8s 高耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 8, relaxSec = 10, restBetweenSetsSec = 25, posture = "站姿", cueHint = "70–80% 力维持细长呼气，10 秒充分放松"),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "深呼吸释放站姿高负荷张力"),
                    ),
                ),
                PlanStage(
                    dayStart = 24,
                    dayEnd = 30,
                    rangeLabel = "Day 24–30",
                    title = "第四周 · 巅峰综合与 20s 长耐力",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "站姿", cueHint = "趁神经充沛先完成快肌爆发，每次彻底归零"),
                        ExerciseBlock("金字塔递增保持", ExerciseKind.PYRAMID, sets = 3, reps = 6, contractSec = 9, relaxSec = 11, restBetweenSetsSec = 25, posture = "站姿", cueHint = "稳住 70% 张力不借臀力，11 秒充分回落"),
                        ExerciseBlock("20s 亚极量长耐力", ExerciseKind.SLOW_HOLD, sets = 2, reps = 2, contractSec = 20, relaxSec = 25, restBetweenSetsSec = 30, posture = "站姿", cueHint = "严格控制在 40–50% 柔和力（RPE 5–6），全程自然呼吸严禁憋气"),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 9, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "长耐力后必做，彻底舒展盆底防高张力"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("腹压反射 (The Knack)", "咳嗽、打喷嚏或搬重物前先用「爆发训练」瞬间预收 PC 肌，形成日常保护反射。"),
                TutorialPoint("科学休息周期", "每连续训练 5–6 天建议安排 1 天纯逆向呼吸放松日；控制单课有效收缩 ≤65 次，质量优于堆量。"),
            ),
        ),
        TrainingPlan(
            id = "endurance_challenge",
            tabLabel = "耐力挑战",
            name = "耐力挑战（30s专项）",
            totalDays = 21,
            headline = "21 天长耐力进阶 · 从 15s 循序突破至 30s 稳定保持（临床专家审核）",
            summaryLine = "21 天专项 · 每课 12–15 分钟 · 呼吸热身 + 爆发训练 + 15~30s 亚极量长耐力 + 深度逆向放松",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 7,
                    rangeLabel = "Day 1–7",
                    title = "第一阶段 · 15s 亚极量耐力建立",
                    posture = "仰卧/坐姿",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 4, relaxSec = 5, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "40% 轻柔预热盆底肌群，自然腹式呼吸"),
                        ExerciseBlock("爆发训练神经激活", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "先练快肌爆发，快提快放完全归零"),
                        ExerciseBlock("15s 持续耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 3, contractSec = 15, relaxSec = 20, restBetweenSetsSec = 25, posture = "坐姿", cueHint = "保持 40–50% 亚极量发力（RPE 5–6），全程匀速呼吸严禁屏气"),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 8, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "充分释放长时间收缩后的肌群张力"),
                    ),
                ),
                PlanStage(
                    dayStart = 8,
                    dayEnd = 14,
                    rangeLabel = "Day 8–14",
                    title = "第二阶段 · 20s 抗重力耐力进阶",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯呼吸预热", ExerciseKind.LADDER, sets = 1, reps = 8, contractSec = 5, relaxSec = 6, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "平稳过渡到长保持状态"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "站姿", cueHint = "快肌充分激活后再进入长耐力，每次彻底放松"),
                        ExerciseBlock("20s 持续耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 3, contractSec = 20, relaxSec = 25, restBetweenSetsSec = 30, posture = "站姿", cueHint = "40–50% 柔和托举，听语音伴随平稳腹式呼吸"),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 9, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气自然下沉舒展，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 15,
                    dayEnd = 21,
                    rangeLabel = "Day 15–21",
                    title = "第三阶段 · 30s 巅峰长耐力突破",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("耐力呼吸热身", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 5, relaxSec = 6, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "温和唤醒慢缩肌纤维"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "站姿", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("30s 巅峰等长耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 2, contractSec = 30, relaxSec = 35, restBetweenSetsSec = 40, posture = "站姿", cueHint = "30–50% 亚极量稳住全程，保持平稳腹式呼吸切勿屏气"),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 10, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "30s 耐力后必做，彻底防止盆底高张力"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("专家审核 · 30–50% 亚极量原则", "15s–30s 长耐力切忌 100% 死命夹紧，应严格控制在 30–50% 温和张力（RPE 5–6）并全程自然呼吸。"),
                TutorialPoint("1:1.2+ 超长放松与微循环恢复", "每次 30s 保持后配足 35s 彻底放松与 40s 组休，确保盆底血流充分回流，课尾必做逆向凯格尔。"),
            ),
        ),
        TrainingPlan(
            id = "long_term",
            tabLabel = "长期巩固",
            name = "长期巩固计划",
            totalDays = 60,
            headline = "60 天隔日维持方案（每周 3–4 练）· 站姿耐力与弹性巩固（临床专家审核）",
            summaryLine = "60 天周期 · 建议每周 3–4 练 · 每课 13–15 分钟 · 避免过度训练与盆底高张力",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 20,
                    rangeLabel = "Day 1–20",
                    title = "耐力巩固期（每周 3–4 练）",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("呼吸激活热身", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 5, relaxSec = 6, restBetweenSetsSec = 15, posture = "站姿", cueHint = "温和唤醒核心与盆底联动"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 8, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "站姿", cueHint = "快提快放、完全归零、保持快肌灵敏度"),
                        ExerciseBlock("8s 站姿耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 8, relaxSec = 10, restBetweenSetsSec = 30, posture = "站姿", cueHint = "70% 力自然呼吸不憋气，10 秒彻底回落"),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 9, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气自然舒展下沉，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 21,
                    dayEnd = 40,
                    rangeLabel = "Day 21–40",
                    title = "长耐力强化期（每周 3–4 练）",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "站姿", cueHint = "先练爆发训练，快提快放彻底归零"),
                        ExerciseBlock("10s 金字塔耐力组", ExerciseKind.PYRAMID, sets = 3, reps = 6, contractSec = 10, relaxSec = 12, restBetweenSetsSec = 30, posture = "站姿", cueHint = "全程小腹松软，12 秒充分放松"),
                        ExerciseBlock("25s 亚极量长耐力", ExerciseKind.SLOW_HOLD, sets = 2, reps = 2, contractSec = 25, relaxSec = 30, restBetweenSetsSec = 35, posture = "站姿", cueHint = "40–50% 亚极量发力，全程腹式呼吸切勿屏气"),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 9, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "释放长耐力张力，保持盆底柔韧"),
                    ),
                ),
                PlanStage(
                    dayStart = 41,
                    dayEnd = 60,
                    rangeLabel = "Day 41–60",
                    title = "长效维持与弹性巩固（每周 3–4 练）",
                    posture = "站姿/仰卧",
                    exercises = listOf(
                        ExerciseBlock("阶梯呼吸激活", ExerciseKind.LADDER, sets = 1, reps = 8, contractSec = 5, relaxSec = 6, restBetweenSetsSec = 15, posture = "站姿", cueHint = "平稳激活盆底肌群"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 2, restBetweenSetsSec = 15, posture = "站姿", cueHint = "保持快肌神经反应与完全放松能力"),
                        ExerciseBlock("30s 巅峰长耐力维持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 2, contractSec = 30, relaxSec = 35, restBetweenSetsSec = 40, posture = "站姿", cueHint = "30–50% 稳定维持张力，自然呼吸绝不憋气"),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 10, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "维持肌群弹性与舒展，杜绝过紧"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("专家审核 · 每周 3–4 练维持频率", "长期巩固期切忌连续 60 天天天高负荷硬练！建议隔日训练（每周 3–4 次），休息日可做 5 分钟纯呼吸放松。"),
                TutorialPoint("高张力红旗预警", "若出现会阴坠胀酸痛、排尿迟缓或收缩后难以放松，请立即暂停主动收缩，切换为纯逆向凯格尔放松，必要时咨询盆底康复师。"),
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
                        ExerciseBlock("自定义节拍主训练", ExerciseKind.SLOW_HOLD, sets = 4, reps = 10, contractSec = 6, relaxSec = 7, restBetweenSetsSec = 20, posture = "自由体位", cueHint = "按个人体感自由掌控节奏，放松时长建议 ≥ 收缩时长"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("RPE 自适应联动", "每次练后反馈「太轻松」下次自动 +1s，「有点吃力」自动 -1s 降载。"),
                TutorialPoint("防代偿铁律", "任何强度下都不可屏气、收紧腹肌或夹紧臀部；慢性盆腔痛或术后 6 周内请先咨询医生。"),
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
            customContractSec = prefs[keyCustomContract] ?: 6,
            customRelaxSec = prefs[keyCustomRelax] ?: 7,
            customSets = prefs[keyCustomSets] ?: 4,
            customReps = prefs[keyCustomReps] ?: 10,
            morningReminderEnabled = prefs[keyMorning] ?: false,
            noonReminderEnabled = prefs[keyNoon] ?: false,
            nightReminderEnabled = prefs[keyNight] ?: false,
            morningReminderTime = prefs[keyMorningTime] ?: "08:00",
            noonReminderTime = prefs[keyNoonTime] ?: "12:30",
            nightReminderTime = prefs[keyNightTime] ?: "22:00",
            customReminderTimes = prefs[keyCustomTimes] ?: emptySet(),
            deletedReminderPresets = prefs[keyDeletedPresets].orEmpty(),
            presetReminderTitles = readTitles(prefs, keyPresetTitles),
            customReminderTitles = readTitles(prefs, keyCustomTitles),
            disabledCustomReminderTimes = prefs[keyDisabledCustomTimes].orEmpty(),
        )
    }

    override suspend fun exportJson(): String = backupJson.encodeToString(state.first())

    override fun renderBackupMarkdown(json: String): String {
        val snapshot = backupJson.decodeFromString<PcTrainerState>(json)
        val planName = snapshot.activePlanId?.let { id ->
            allPlans.firstOrNull { it.id == id }?.name ?: id
        }
        return buildString {
            appendLine("## 训练计划")
            appendLine()
            appendLine("- 当前计划：${planName?.let(::escapeMarkdown) ?: "未选择"}")
            appendLine("- 开始日期：${snapshot.planStartDateIso ?: "未设置"}")
            appendLine()
            appendLine("## 完成记录")
            appendLine()
            appendLine("共记录 ${snapshot.completedDatesIso.size} 天。")
            if (snapshot.completedDatesIso.isNotEmpty()) {
                appendLine()
                snapshot.completedDatesIso.sorted().forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("## 训练设置")
            appendLine()
            appendLine("- 自定义收缩：${snapshot.customContractSec} 秒")
            appendLine("- 自定义放松：${snapshot.customRelaxSec} 秒")
            appendLine("- 自定义组数：${snapshot.customSets} 组")
            appendLine("- 自定义每组次数：${snapshot.customReps} 次")
            appendLine("- 体感调整：${snapshot.rpeDeltaSec} 秒")
            appendLine("- 上次体感：${snapshot.lastRpeLabel?.let(::escapeMarkdown) ?: "未记录"}")
            appendLine()
            appendLine("## 训练提醒")
            appendLine()
            for (preset in PcReminderPreset.entries) {
                val title = escapeMarkdown(snapshot.presetTitle(preset))
                val status = when {
                    preset.id in snapshot.deletedReminderPresets -> "已删除"
                    snapshot.presetEnabled(preset) -> "开启"
                    else -> "关闭"
                }
                appendLine("- $title（${snapshot.presetTime(preset)}）：$status")
            }
            for (time in snapshot.customReminderTimes.sorted()) {
                val status = if (snapshot.customReminderEnabled(time)) "开启" else "关闭"
                appendLine("- ${escapeMarkdown(snapshot.customTitle(time))}（$time）：$status")
            }
        }
    }

    private fun escapeMarkdown(value: String): String =
        value.lineSequence().joinToString(" ").replace(Regex("""[\\`*_{}\[\]<>|~&]""")) { "\\${it.value}" }

    override suspend fun importJson(json: String) {
        val saved = backupJson.decodeFromString<PcTrainerState>(json)
        require(saved.activePlanId == null || allPlans.any { it.id == saved.activePlanId })
        saved.planStartDateIso?.let { LocalDate.parse(it) }
        saved.completedDatesIso.forEach { LocalDate.parse(it) }
        (saved.customReminderTimes + listOf(saved.morningReminderTime, saved.noonReminderTime, saved.nightReminderTime))
            .forEach { LocalTime.parse(it) }
        context.pcTrainerDataStore.edit { prefs ->
            if (saved.activePlanId == null) prefs.remove(keyPlanId) else prefs[keyPlanId] = saved.activePlanId
            if (saved.planStartDateIso == null) prefs.remove(keyPlanStartDate) else prefs[keyPlanStartDate] = saved.planStartDateIso
            if (saved.lastRpeLabel == null) prefs.remove(keyLastRpe) else prefs[keyLastRpe] = saved.lastRpeLabel
            prefs[keyCompletedDates] = saved.completedDatesIso
            prefs[keyRpeDelta] = saved.rpeDeltaSec.coerceIn(-2, 3)
            prefs[keyCustomContract] = saved.customContractSec.coerceIn(2, 30)
            prefs[keyCustomRelax] = saved.customRelaxSec.coerceIn(2, 40)
            prefs[keyCustomSets] = saved.customSets.coerceIn(1, 8)
            prefs[keyCustomReps] = saved.customReps.coerceIn(1, 20)
            prefs[keyMorning] = saved.morningReminderEnabled
            prefs[keyNoon] = saved.noonReminderEnabled
            prefs[keyNight] = saved.nightReminderEnabled
            prefs[keyMorningTime] = saved.morningReminderTime
            prefs[keyNoonTime] = saved.noonReminderTime
            prefs[keyNightTime] = saved.nightReminderTime
            prefs[keyCustomTimes] = saved.customReminderTimes
            prefs[keyDisabledCustomTimes] = saved.disabledCustomReminderTimes intersect saved.customReminderTimes
            prefs[keyDeletedPresets] = saved.deletedReminderPresets
            prefs[keyPresetTitles] = backupJson.encodeToString(saved.presetReminderTitles)
            prefs[keyCustomTitles] = backupJson.encodeToString(saved.customReminderTitles.filterKeys { it in saved.customReminderTimes })
        }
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
                    ex.copy(contractSec = (ex.contractSec + state.rpeDeltaSec).coerceIn(2, 35))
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

    /**
     * Resets the progress of the currently active training plan back to Day 1 (0%):
     * clears completed check-ins belonging to the current plan period (including today),
     * resets planStartDate to today, and clears RPE adaptive delta/feedback.
     */
    suspend fun resetActivePlanProgress() {
        val today = LocalDate.now()
        val todayIso = today.toString()
        context.pcTrainerDataStore.edit { prefs ->
            if (prefs[keyPlanId] == null) return@edit
            val oldStart = prefs[keyPlanStartDate]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val existingDates = prefs[keyCompletedDates] ?: emptySet()
            val remainingDates = existingDates.filterTo(mutableSetOf()) { iso ->
                val d = runCatching { LocalDate.parse(iso) }.getOrNull()
                if (d == null) {
                    false
                } else if (oldStart != null) {
                    d.isBefore(oldStart) && d != today
                } else {
                    false
                }
            }
            prefs[keyCompletedDates] = remainingDates
            prefs[keyPlanStartDate] = todayIso
            prefs[keyRpeDelta] = 0
            prefs.remove(keyLastRpe)
        }
    }

    suspend fun updateCustomPlan(contractSec: Int, relaxSec: Int, sets: Int, reps: Int) {
        context.pcTrainerDataStore.edit {
            it[keyCustomContract] = contractSec.coerceIn(2, 30)
            it[keyCustomRelax] = relaxSec.coerceIn(2, 40)
            it[keyCustomSets] = sets.coerceIn(1, 8)
            it[keyCustomReps] = reps.coerceIn(1, 20)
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

    suspend fun setPresetEnabled(preset: PcReminderPreset, enabled: Boolean) {
        context.pcTrainerDataStore.edit { prefs ->
            if (preset.id !in prefs[keyDeletedPresets].orEmpty()) {
                prefs[enabledKey(preset)] = enabled
            }
        }
    }

    suspend fun savePresetReminder(preset: PcReminderPreset, time: String, title: String) {
        context.pcTrainerDataStore.edit { prefs ->
            if (preset.id in prefs[keyDeletedPresets].orEmpty()) return@edit
            prefs[timeKey(preset)] = time
            val titles = readTitles(prefs, keyPresetTitles).toMutableMap()
            if (title == preset.title) titles.remove(preset.id) else titles[preset.id] = title
            prefs[keyPresetTitles] = backupJson.encodeToString(titles)
        }
    }

    suspend fun deletePresetReminder(preset: PcReminderPreset) {
        context.pcTrainerDataStore.edit { prefs ->
            prefs[keyDeletedPresets] = prefs[keyDeletedPresets].orEmpty() + preset.id
            prefs[enabledKey(preset)] = false
            prefs.remove(timeKey(preset))
            prefs[keyPresetTitles] = backupJson.encodeToString(readTitles(prefs, keyPresetTitles) - preset.id)
        }
    }

    suspend fun saveCustomReminder(oldTime: String?, time: String, title: String): Boolean {
        var saved = false
        context.pcTrainerDataStore.edit { prefs ->
            val times = prefs[keyCustomTimes].orEmpty()
            if (oldTime != null && oldTime !in times) return@edit
            if (oldTime != time && time in times) return@edit
            val titles = readTitles(prefs, keyCustomTitles).toMutableMap()
            val disabledTimes = prefs[keyDisabledCustomTimes].orEmpty().toMutableSet()
            val wasDisabled = oldTime != null && disabledTimes.remove(oldTime)
            if (oldTime != null) {
                titles.remove(oldTime)
            }
            if (title != DEFAULT_CUSTOM_REMINDER_TITLE) titles[time] = title
            if (wasDisabled) disabledTimes.add(time) else disabledTimes.remove(time)
            prefs[keyCustomTimes] = (if (oldTime == null) times else times - oldTime) + time
            prefs[keyDisabledCustomTimes] = disabledTimes
            prefs[keyCustomTitles] = backupJson.encodeToString(titles)
            saved = true
        }
        return saved
    }

    suspend fun setCustomReminderEnabled(time: String, enabled: Boolean) {
        context.pcTrainerDataStore.edit { prefs ->
            if (time !in prefs[keyCustomTimes].orEmpty()) return@edit
            val disabledTimes = prefs[keyDisabledCustomTimes].orEmpty()
            prefs[keyDisabledCustomTimes] = if (enabled) disabledTimes - time else disabledTimes + time
        }
    }

    suspend fun deleteCustomReminder(time: String) {
        context.pcTrainerDataStore.edit { prefs ->
            prefs[keyCustomTimes] = prefs[keyCustomTimes].orEmpty() - time
            prefs[keyDisabledCustomTimes] = prefs[keyDisabledCustomTimes].orEmpty() - time
            prefs[keyCustomTitles] = backupJson.encodeToString(readTitles(prefs, keyCustomTitles) - time)
        }
    }
}
