package com.lifeassistance.feature.pctrainer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.toolapi.BackupContributor
import com.lifeassistance.core.toolapi.ToolVisibility
import com.lifeassistance.core.toolapi.observeLocalDay
import com.lifeassistance.core.ui.ProfileGender
import com.lifeassistance.core.ui.ProfilePreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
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
    val adjustableByFeedback: Boolean = false,
) {
    val acceptsTimingFeedback: Boolean
        get() = adjustableByFeedback && contractSec == relaxSec &&
            (kind == ExerciseKind.SLOW_HOLD || kind == ExerciseKind.PYRAMID)

    internal fun limitFeedbackOffset(offset: Int, maxSeconds: Int): Int {
        if (!acceptsTimingFeedback) return 0
        val minOffset = if (contractSec > 2) -1 else 0
        val maxOffset = (maxSeconds - contractSec).coerceIn(0, 3)
        return offset.coerceIn(minOffset, maxOffset)
    }

    val groupRestSec: Int
        get() = maxOf(restBetweenSetsSec, relaxSec)

    fun hasGroupRestAfter(set: Int, rep: Int): Boolean = set < sets && rep == reps

    val estimatedSeconds: Int
        get() {
            val repetitionSeconds = sets * reps * (contractSec + relaxSec)
            val extraRestSeconds = (sets - 1).coerceAtLeast(0) * (groupRestSec - relaxSec)
            return repetitionSeconds + extraRestSeconds
        }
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
    val audience: ProfileGender? = null,
    val familyId: String = id,
) {
    val isCustom: Boolean get() = familyId == "custom"
    internal val feedbackMaxSeconds: Int get() = if (isCustom) 12 else 10
}

@Serializable
data class CustomTrainingSettings(
    val contractSec: Int = 6,
    val relaxSec: Int = 6,
    val sets: Int = 4,
    val reps: Int = 10,
) {
    fun withinEditableRange() = copy(
        contractSec = contractSec.coerceIn(2, 30),
        relaxSec = relaxSec.coerceIn(2, 40),
        sets = sets.coerceIn(1, 8),
        reps = reps.coerceIn(1, 20),
    )
}

enum class PcReminderPreset(val id: String, val title: String, val subtitle: String, val requestCode: Int) {
    MORNING("morning", "早间提醒", "仰卧激活", 1001),
    NOON("noon", "午间提醒", "坐姿训练", 1002),
    NIGHT("night", "晚间提醒", "深度耐力", 1003),
}

const val DEFAULT_CUSTOM_REMINDER_TITLE = "自定义提醒"

@Serializable
data class StageTimingAdjustment(
    val planId: String,
    val stageStartDay: Int,
    val offsets: Map<String, Int>,
)

@Serializable
data class PlanProgress(
    val startedDateIso: String? = null,
    val completedDatesIso: Set<String> = emptySet(),
    val completedRounds: Int = 0,
    val lastCompletedRoundDateIso: String? = null,
    val timingAdjustment: StageTimingAdjustment? = null,
    val lastRpeLabel: String? = null,
) {
    val completedDaysCount: Int
        get() = completedDatesIso.size

    fun completedDaysFor(totalDays: Int): Int =
        completedDaysCount.coerceAtMost(totalDays)

    fun isCurrentRoundCompleted(totalDays: Int): Boolean =
        totalDays > 0 && completedDaysCount >= totalDays
}

@Serializable
data class TrainingHistoryRecord(
    val planId: String,
    val planName: String,
    val roundNumber: Int,
    val dayNumber: Int,
    val dateIso: String,
    val rpeLabel: String,
    val completedRound: Boolean = false,
)

@Serializable
data class PcTrainerState(
    val activePlanId: String? = null,
    val planStartDateIso: String? = null,
    val completedDatesIso: Set<String> = emptySet(),
    val rpeDeltaSec: Int = 0,
    val lastRpeLabel: String? = null,
    val customContractSec: Int = 6,
    val customRelaxSec: Int = 6,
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
    val customPlans: Map<String, CustomTrainingSettings> = emptyMap(),
    val hasLegacyCustomSettings: Boolean = false,
    val timingAdjustment: StageTimingAdjustment? = null,
    val planProgress: Map<String, PlanProgress> = emptyMap(),
    val trainingHistory: List<TrainingHistoryRecord> = emptyList(),
    @Transient val profileGender: ProfileGender? = null,
    @Transient internal val lastStartedDay: Long? = null,
) {
    internal val legacyCustomSettings: CustomTrainingSettings?
        get() {
            val settings = CustomTrainingSettings(customContractSec, customRelaxSec, customSets, customReps)
            return settings.takeIf { hasLegacyCustomSettings || activePlanId == "custom" || it != CustomTrainingSettings() }
        }

    fun customSettings(planId: String): CustomTrainingSettings =
        customPlans[planId] ?: legacyCustomSettings ?: defaultCustomTrainingSettings(planId)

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

    fun progressFor(planId: String): PlanProgress {
        planProgress[planId]?.let { return it }
        if (activePlanId == planId) {
            val start = planStartDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val legacyDates = if (start != null) {
                completedDatesIso.filterTo(mutableSetOf()) { iso ->
                    val d = runCatching { LocalDate.parse(iso) }.getOrNull()
                    d != null && !d.isBefore(start)
                }
            } else {
                completedDatesIso
            }
            if (legacyDates.isNotEmpty() || planStartDateIso != null || timingAdjustment != null || lastRpeLabel != null) {
                return PlanProgress(
                    startedDateIso = planStartDateIso,
                    completedDatesIso = legacyDates,
                    timingAdjustment = timingAdjustment?.takeIf { it.planId == planId },
                    lastRpeLabel = lastRpeLabel,
                )
            }
        }
        return PlanProgress()
    }

    fun progressFor(plan: TrainingPlan): PlanProgress {
        planProgress[plan.id]?.let { return it }
        val activeId = activePlanId
        if (activeId == plan.id || activeId == plan.familyId) {
            return progressFor(activeId)
        }
        return PlanProgress()
    }

    fun completedDaysFor(plan: TrainingPlan): Int =
        progressFor(plan).completedDaysFor(plan.totalDays)

    val trainedDaysCount: Int
        get() {
            val activeId = activePlanId ?: return 0
            return progressFor(activeId).completedDaysCount
        }
}

@Singleton
class PcTrainerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profilePreferences: ProfilePreferencesRepository,
    private val visibility: ToolVisibility,
    private val voicePackRepository: VoicePackRepository,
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
    private val keyLastStartedDay = longPreferencesKey("last_started_day")
    private val keyRpeDelta = intPreferencesKey("rpe_delta_sec")
    private val keyTimingAdjustment = stringPreferencesKey("timing_adjustment")
    private val keyLastRpe = stringPreferencesKey("last_rpe_label")
    private val keyPlanProgress = stringPreferencesKey("plan_progress_map")
    private val keyTrainingHistory = stringPreferencesKey("training_history_list")
    private val keyCustomContract = intPreferencesKey("custom_contract_sec")
    private val keyCustomRelax = intPreferencesKey("custom_relax_sec")
    private val keyCustomSets = intPreferencesKey("custom_sets")
    private val keyCustomReps = intPreferencesKey("custom_reps")
    private val keyCustomPlans = stringPreferencesKey("custom_plans_by_audience")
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

    private val planTemplates: List<TrainingPlan> = listOf(
        TrainingPlan(
            id = "beginner",
            tabLabel = "零基础",
            name = "零基础入门",
            totalDays = 7,
            headline = "从仰卧屈膝到坐姿，熟悉收紧与放松",
            summaryLine = "7 天 · 3 个阶段 · 找准发力、快收慢收、呼吸放松",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 2,
                    rangeLabel = "Day 1–2",
                    title = "感知定位与神经募集",
                    posture = "仰卧屈膝",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 6, contractSec = 3, relaxSec = 3, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "40% 轻柔发力唤醒盆底，保持自然呼吸"),
                        ExerciseBlock("基础慢收定位", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 20, posture = "仰卧屈膝", cueHint = "50–60% 力（RPE 5–6），小腹与臀部完全松软", adjustableByFeedback = true),
                        ExerciseBlock("轻度爆发训练", ExerciseKind.QUICK_PULSE, sets = 2, reps = 8, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("逆向凯格尔深呼吸", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 5, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "吸气时肋骨扩张，盆底肌自然舒展下沉，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 3,
                    dayEnd = 4,
                    rangeLabel = "Day 3–4",
                    title = "稳定节拍与呼吸配合",
                    posture = "仰卧屈膝",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 6, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "呼气轻提、吸气沉展，建立呼吸联动"),
                        ExerciseBlock("仰卧爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 8, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("稳定慢收耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 5, relaxSec = 5, restBetweenSetsSec = 20, posture = "仰卧屈膝", cueHint = "呼气匀速上提至 60% 力，严禁屏气借力", adjustableByFeedback = true),
                        ExerciseBlock("逆向凯格尔深呼吸", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 5, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "吸气时盆底如花朵绽放般自然放松"),
                    ),
                ),
                PlanStage(
                    dayStart = 5,
                    dayEnd = 7,
                    rangeLabel = "Day 5–7",
                    title = "慢肌进阶与坐姿过渡",
                    posture = "仰卧/端坐",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 6, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "先在仰卧位找准孤立发力感"),
                        ExerciseBlock("坐姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 2, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "端坐", cueHint = "快提快放、每次放松彻底归零，大腿内侧不夹紧"),
                        ExerciseBlock("慢肌进阶保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 5, relaxSec = 5, restBetweenSetsSec = 20, posture = "端坐", cueHint = "轻轻向上提，下一次收紧前完全松开", adjustableByFeedback = true),
                        ExerciseBlock("逆向凯格尔深呼吸", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧屈膝", cueHint = "保持自然呼吸，感受盆底松开"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("练习等长节拍", "慢收默认收放等长。每次完全松开后再开始下一次，跟不上时可暂停并降低节拍。"),
                TutorialPoint("爆发训练铁律", "爆发训练强调「快提快放、完全归零、绝不憋气」，严禁屏气向下推挤（Valsalva）。"),
                TutorialPoint("逆向凯格尔安全口诀", "吸气时肋骨自然扩张，让盆底肌被动舒展下沉，零主动向下用力。"),
            ),
        ),
        TrainingPlan(
            id = "week_activate",
            tabLabel = "14天激活",
            name = "14天激活计划",
            totalDays = 14,
            headline = "从仰卧到坐姿、站姿，逐步练习快收和慢收",
            summaryLine = "14 天 · 3 个阶段 · 建议每周 5–6 练",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 4,
                    rangeLabel = "Day 1–4",
                    title = "仰卧快慢肌协同建立",
                    posture = "仰卧",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "40% 轻柔预热盆底肌群"),
                        ExerciseBlock("仰卧爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("慢肌耐力主训", ExerciseKind.SLOW_HOLD, sets = 3, reps = 9, contractSec = 5, relaxSec = 5, restBetweenSetsSec = 20, posture = "仰卧", cueHint = "匀速呼气上提至 70% 力，放松期彻底归零", adjustableByFeedback = true),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 5, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气自然舒展下沉，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 5,
                    dayEnd = 9,
                    rangeLabel = "Day 5–9",
                    title = "坐姿抗重力进阶",
                    posture = "端坐",
                    exercises = listOf(
                        ExerciseBlock("坐姿呼吸热身", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "端坐", cueHint = "双脚平放地面，轻拍臀部确认松软"),
                        ExerciseBlock("坐姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "端坐", cueHint = "快提快放、完全归零，大腿内侧不夹紧"),
                        ExerciseBlock("坐姿抗重力耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 9, contractSec = 6, relaxSec = 6, restBetweenSetsSec = 20, posture = "端坐", cueHint = "70% 力稳住上提，严禁屏气与收紧腹肌", adjustableByFeedback = true),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "随着呼吸让盆底自然放松"),
                    ),
                ),
                PlanStage(
                    dayStart = 10,
                    dayEnd = 14,
                    rangeLabel = "Day 10–14",
                    title = "站姿过渡与神经巩固",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯呼吸预热", ExerciseKind.LADDER, sets = 1, reps = 8, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "4 秒内逐级平稳上提，放松彻底归零"),
                        ExerciseBlock("坐姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "保持爆发干脆利落，每次完全松开"),
                        ExerciseBlock("深度耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 7, relaxSec = 7, restBetweenSetsSec = 25, posture = "站姿", cueHint = "站姿抗重力，保持 70–75% 力与细长呼气", adjustableByFeedback = true),
                        ExerciseBlock("深度逆向放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "深腹式呼吸彻底释放盆底肌群"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("先爆发后耐力排序", "先在神经精力充沛时完成快肌「爆发训练」，再进入慢肌耐力主训，留意快收后能否完全松开。"),
                TutorialPoint("每周 5–6 练节奏", "建议每练 5–6 天安排 1 天纯逆向呼吸放松日，出现疼痛或反复难以松开时暂停主动收缩。"),
            ),
        ),
        TrainingPlan(
            id = "month_challenge",
            tabLabel = "1个月挑战",
            name = "1个月挑战",
            totalDays = 30,
            headline = "从坐姿到站姿，结合快收、慢收和日常动作",
            summaryLine = "30 天 · 4 个阶段 · 快收、阶梯、金字塔与耐力",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 7,
                    rangeLabel = "Day 1–7",
                    title = "第一周 · 基础力量夯实",
                    posture = "坐姿",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "呼气提拉，保持肩颈与小腹松软"),
                        ExerciseBlock("坐姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("稳定慢收耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 9, contractSec = 6, relaxSec = 6, restBetweenSetsSec = 20, posture = "坐姿", cueHint = "70–75% 力匀速保持，放松彻底下沉", adjustableByFeedback = true),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 5, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气自然舒展下沉，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 8,
                    dayEnd = 15,
                    rangeLabel = "Day 8–15",
                    title = "第二周 · 阶梯组合与抗重力",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯组合预热", ExerciseKind.LADDER, sets = 2, reps = 6, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "逐级平稳叠加发力深度，不借腹臀力"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "站姿", cueHint = "站姿快提快放、每次完全归零"),
                        ExerciseBlock("抗重力耐力", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 7, relaxSec = 7, restBetweenSetsSec = 25, posture = "站姿", cueHint = "站姿抗重力，小腹保持平缓，匀速吐气", adjustableByFeedback = true),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "随着呼吸让盆底自然放松"),
                    ),
                ),
                PlanStage(
                    dayStart = 16,
                    dayEnd = 23,
                    rangeLabel = "Day 16–23",
                    title = "第三周 · 高耐力与高频爆发",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯进阶激活", ExerciseKind.LADDER, sets = 2, reps = 6, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "站姿", cueHint = "平稳激活盆底深层肌纤维"),
                        ExerciseBlock("高频爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "站姿", cueHint = "干脆利落收紧后立即归零，绝不憋气"),
                        ExerciseBlock("高耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 8, relaxSec = 8, restBetweenSetsSec = 25, posture = "站姿", cueHint = "保持自然呼吸，下一次收紧前完全松开", adjustableByFeedback = true),
                        ExerciseBlock("逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "深呼吸释放站姿高负荷张力"),
                    ),
                ),
                PlanStage(
                    dayStart = 24,
                    dayEnd = 30,
                    rangeLabel = "Day 24–30",
                    title = "第四阶段 · 站姿综合与耐力保持",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "站姿", cueHint = "趁神经充沛先完成快肌爆发，每次彻底归零"),
                        ExerciseBlock("金字塔递增保持", ExerciseKind.PYRAMID, sets = 3, reps = 6, contractSec = 9, relaxSec = 9, restBetweenSetsSec = 25, posture = "站姿", cueHint = "稳住上提，放开时让盆底自然回落", adjustableByFeedback = true),
                        ExerciseBlock("稳态保持", ExerciseKind.SLOW_HOLD, sets = 2, reps = 2, contractSec = 10, relaxSec = 10, restBetweenSetsSec = 30, posture = "站姿", cueHint = "严格控制在 40–50% 柔和力（RPE 5–6），全程自然呼吸严禁憋气", adjustableByFeedback = true),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气时自然舒展，保持盆底松开"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("在腹压增加前轻提", "可在咳嗽或打喷嚏前轻提一下盆底，动作结束后松开。"),
                TutorialPoint("安排休息日", "每连续训练 5–6 天建议安排 1 天纯逆向呼吸放松日，疲劳时可减少次数。"),
            ),
        ),
        TrainingPlan(
            id = "endurance_challenge",
            tabLabel = "耐力挑战",
            name = "耐力挑战",
            totalDays = 21,
            headline = "21 天耐力进阶，从 6 秒过渡到 10 秒",
            summaryLine = "21 天 · 3 个阶段 · 保持稳定上提与自然呼吸",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 7,
                    rangeLabel = "Day 1–7",
                    title = "第一阶段 · 耐力建立",
                    posture = "仰卧/坐姿",
                    exercises = listOf(
                        ExerciseBlock("呼吸热身唤醒", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 4, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "40% 轻柔预热盆底肌群，自然腹式呼吸"),
                        ExerciseBlock("爆发训练神经激活", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "先练快肌爆发，快提快放完全归零"),
                        ExerciseBlock("坐姿耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 3, contractSec = 6, relaxSec = 6, restBetweenSetsSec = 25, posture = "坐姿", cueHint = "保持 40–50% 亚极量发力（RPE 5–6），全程匀速呼吸严禁屏气", adjustableByFeedback = true),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "充分释放长时间收缩后的肌群张力"),
                    ),
                ),
                PlanStage(
                    dayStart = 8,
                    dayEnd = 14,
                    rangeLabel = "Day 8–14",
                    title = "第二阶段 · 耐力进阶",
                    posture = "坐姿/站姿",
                    exercises = listOf(
                        ExerciseBlock("阶梯呼吸预热", ExerciseKind.LADDER, sets = 1, reps = 8, contractSec = 5, relaxSec = 5, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "平稳过渡到长保持状态"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "站姿", cueHint = "快肌充分激活后再进入长耐力，每次彻底放松"),
                        ExerciseBlock("站姿耐力进阶", ExerciseKind.SLOW_HOLD, sets = 3, reps = 3, contractSec = 8, relaxSec = 8, restBetweenSetsSec = 30, posture = "站姿", cueHint = "40–50% 柔和托举，听语音伴随平稳腹式呼吸", adjustableByFeedback = true),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气自然下沉舒展，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 15,
                    dayEnd = 21,
                    rangeLabel = "Day 15–21",
                    title = "第三阶段 · 稳定保持",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("耐力呼吸热身", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 5, relaxSec = 5, restBetweenSetsSec = 15, posture = "坐姿", cueHint = "温和唤醒慢缩肌纤维"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "站姿", cueHint = "快提快放、完全归零、绝不憋气"),
                        ExerciseBlock("站姿耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 2, contractSec = 10, relaxSec = 10, restBetweenSetsSec = 30, posture = "站姿", cueHint = "30–50% 亚极量稳住全程，保持平稳腹式呼吸切勿屏气", adjustableByFeedback = true),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气时自然舒展，保持盆底松开"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("保持时自然呼吸", "用能稳定维持、随时能松开的力度。需要屏气或夹紧臀部时，缩短保持时间。"),
                TutorialPoint("按当前能力进阶", "在当前保持时长下能自然呼吸、每次都能完全松开，再进入下一阶段。"),
            ),
        ),
        TrainingPlan(
            id = "long_term",
            tabLabel = "长期巩固",
            name = "长期巩固计划",
            totalDays = 60,
            headline = "站姿耐力与日常动作巩固",
            summaryLine = "60 天 · 3 个阶段 · 建议每周 3–4 练",
            stages = listOf(
                PlanStage(
                    dayStart = 1,
                    dayEnd = 20,
                    rangeLabel = "Day 1–20",
                    title = "耐力巩固期（每周 3–4 练）",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("呼吸激活热身", ExerciseKind.SLOW_HOLD, sets = 1, reps = 8, contractSec = 5, relaxSec = 5, restBetweenSetsSec = 15, posture = "站姿", cueHint = "温和唤醒核心与盆底联动"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 8, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "站姿", cueHint = "快提快放、完全归零、保持快肌灵敏度"),
                        ExerciseBlock("站姿耐力保持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 8, contractSec = 8, relaxSec = 8, restBetweenSetsSec = 30, posture = "站姿", cueHint = "保持自然呼吸，下一次收紧前完全松开", adjustableByFeedback = true),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "吸气自然舒展下沉，零主动推挤"),
                    ),
                ),
                PlanStage(
                    dayStart = 21,
                    dayEnd = 40,
                    rangeLabel = "Day 21–40",
                    title = "进阶巩固期（每周 3–4 练）",
                    posture = "站姿",
                    exercises = listOf(
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "站姿", cueHint = "先练爆发训练，快提快放彻底归零"),
                        ExerciseBlock("金字塔耐力组", ExerciseKind.PYRAMID, sets = 3, reps = 6, contractSec = 10, relaxSec = 10, restBetweenSetsSec = 30, posture = "站姿", cueHint = "小腹保持松软，下一次收紧前完全松开", adjustableByFeedback = true),
                        ExerciseBlock("稳态保持", ExerciseKind.SLOW_HOLD, sets = 2, reps = 2, contractSec = 10, relaxSec = 10, restBetweenSetsSec = 30, posture = "站姿", cueHint = "40–50% 亚极量发力，全程腹式呼吸切勿屏气", adjustableByFeedback = true),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "释放长耐力张力，保持盆底柔韧"),
                    ),
                ),
                PlanStage(
                    dayStart = 41,
                    dayEnd = 60,
                    rangeLabel = "Day 41–60",
                    title = "长效维持与弹性巩固（每周 3–4 练）",
                    posture = "站姿/仰卧",
                    exercises = listOf(
                        ExerciseBlock("阶梯呼吸激活", ExerciseKind.LADDER, sets = 1, reps = 8, contractSec = 5, relaxSec = 5, restBetweenSetsSec = 15, posture = "站姿", cueHint = "平稳激活盆底肌群"),
                        ExerciseBlock("站姿爆发训练", ExerciseKind.QUICK_PULSE, sets = 3, reps = 10, contractSec = 1, relaxSec = 1, restBetweenSetsSec = 15, posture = "站姿", cueHint = "保持快肌神经反应与完全放松能力"),
                        ExerciseBlock("耐力维持", ExerciseKind.SLOW_HOLD, sets = 3, reps = 2, contractSec = 10, relaxSec = 10, restBetweenSetsSec = 30, posture = "站姿", cueHint = "30–50% 稳定维持张力，自然呼吸绝不憋气", adjustableByFeedback = true),
                        ExerciseBlock("深度逆向凯格尔放松", ExerciseKind.REVERSE_RELAX, sets = 2, reps = 6, contractSec = 2, relaxSec = 4, restBetweenSetsSec = 15, posture = "仰卧", cueHint = "随着呼吸让盆底自然放松"),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("每周 3–4 练", "可隔日训练。保持动作稳定、每次完全松开，疲劳时适当减少次数。"),
                TutorialPoint("出现不适时暂停", "若出现盆腔或会阴疼痛、排尿困难或反复无法松开，暂停主动收缩，咨询医生或盆底康复治疗师。"),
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
                        ExerciseBlock("自定义节拍主训练", ExerciseKind.SLOW_HOLD, sets = 4, reps = 10, contractSec = 6, relaxSec = 6, restBetweenSetsSec = 15, posture = "自由体位", cueHint = "先用等长节拍，按完全松开所需时间调整", adjustableByFeedback = true),
                    ),
                ),
            ),
            tutorials = listOf(
                TutorialPoint("体感调整", "收放设为等长时，体感反馈可在基础节拍上微调。手动保存新的秒数后，以新设定为基础。"),
                TutorialPoint("动作自检", "保持自然呼吸，小腹和臀腿放松。盆腔疼痛或盆底相关术后，请先向医生或盆底康复治疗师咨询。"),
            ),
        ),
    )

    // 独立于原有课表的慢节拍语音陪伴方案：专为长句挑逗语音包（如许宁 v6）预留完整播报窗口，不覆盖既有方案
    private val voicePacedPlanTemplate = TrainingPlan(
        id = "voice_paced",
        tabLabel = "许宁挑逗版",
        name = "许宁挑逗版（30天）",
        totalDays = 30,
        headline = "独立长语音节奏，每句引导完整播完不抢拍",
        summaryLine = "保持 16–18s · 放松 10s · 组休 28–30s",
        stages = listOf(
            PlanStage(
                dayStart = 1,
                dayEnd = 14,
                rangeLabel = "Day 1–14",
                title = "沉稳入拍 · 慢节拍耐力",
                posture = "仰卧 / 静坐",
                exercises = listOf(
                    ExerciseBlock(
                        name = "慢速长耐力",
                        kind = ExerciseKind.SLOW_HOLD,
                        sets = 3,
                        reps = 6,
                        contractSec = 16,
                        relaxSec = 10,
                        restBetweenSetsSec = 28,
                        posture = "仰卧 / 静坐",
                        cueHint = "保持段与放松段均预留完整播报窗口，自然呼吸不憋气",
                    ),
                    ExerciseBlock(
                        name = "节奏切换脉冲",
                        kind = ExerciseKind.QUICK_PULSE,
                        sets = 2,
                        reps = 8,
                        contractSec = 2,
                        relaxSec = 2,
                        restBetweenSetsSec = 28,
                        posture = "仰卧 / 静坐",
                        cueHint = "短口令干脆收放，每次彻底归零",
                    ),
                ),
            ),
            PlanStage(
                dayStart = 15,
                dayEnd = 30,
                rangeLabel = "Day 15–30",
                title = "深度控拍 · 进阶耐力",
                posture = "坐姿 / 站姿",
                exercises = listOf(
                    ExerciseBlock(
                        name = "深度长耐力",
                        kind = ExerciseKind.SLOW_HOLD,
                        sets = 3,
                        reps = 6,
                        contractSec = 18,
                        relaxSec = 10,
                        restBetweenSetsSec = 30,
                        posture = "坐姿 / 站姿",
                        cueHint = "保持稳住不借力，跟随完整语音引导完成",
                    ),
                    ExerciseBlock(
                        name = "爆发收放",
                        kind = ExerciseKind.QUICK_PULSE,
                        sets = 3,
                        reps = 10,
                        contractSec = 2,
                        relaxSec = 2,
                        restBetweenSetsSec = 28,
                        posture = "坐姿 / 站姿",
                        cueHint = "快收快放，小腹与臀部始终放松",
                    ),
                    ExerciseBlock(
                        name = "完全松弛收尾",
                        kind = ExerciseKind.REVERSE_RELAX,
                        sets = 1,
                        reps = 5,
                        contractSec = 8,
                        relaxSec = 10,
                        restBetweenSetsSec = 24,
                        posture = "仰卧",
                        cueHint = "轻吸后彻底放开，配合呼吸恢复",
                    ),
                ),
            ),
        ),
        tutorials = listOf(
            TutorialPoint("独立节奏说明", "本方案专门为长语音引导包预留保持 16–18 秒、放松 10 秒与组休 28–30 秒，确保每句提醒完整播完且不与节拍音抢拍。"),
            TutorialPoint("隐私与隔离", "仅在本机私有模式解锁时显示，不会覆盖或修改既有任何训练方案。"),
        ),
    )

    private val privateVoicePacedPlans: List<TrainingPlan> =
        if (voicePackRepository.isFlirtUnlocked) {
            listOf(
                voicePacedPlanTemplate.copy(
                    id = "male_voice_paced",
                    name = "男性 · ${voicePacedPlanTemplate.name}",
                    audience = ProfileGender.MALE,
                    tutorials = listOf(audienceGuidance(ProfileGender.MALE, "endurance_challenge")) + voicePacedPlanTemplate.tutorials,
                ),
            )
        } else {
            emptyList()
        }

    val allPlans: List<TrainingPlan> = ProfileGender.entries.flatMap { audience ->
        planTemplates.map { template ->
            template.copy(
                id = "${audience.name.lowercase()}_${template.id}",
                name = "${audience.label} · ${template.name}",
                audience = audience,
                stages = if (audience == ProfileGender.FEMALE) femalePlanStages.getValue(template.id) else template.stages,
                headline = if (audience == ProfileGender.FEMALE) femalePlanHeadlines.getValue(template.id) else template.headline,
                summaryLine = if (audience == ProfileGender.FEMALE) femalePlanSummaries.getValue(template.id) else template.summaryLine,
                tutorials = listOf(audienceGuidance(audience, template.id)) + template.tutorials,
            )
        }
    } + privateVoicePacedPlans

    private val plansById = (allPlans + planTemplates).associateBy { it.id }

    private fun audienceGuidance(audience: ProfileGender, familyId: String): TutorialPoint =
        if (audience == ProfileGender.MALE) {
            when (familyId) {
                "beginner" -> TutorialPoint("男性发力定位", "轻提肛门周围，感受阴茎根部轻微内收或阴囊轻抬，放松时回到原位。")
                "week_activate" -> TutorialPoint("男性坐姿和站姿自检", "从仰卧换到坐站姿时，保持阴茎根部轻微内收的感觉，留意臀部和大腿有没有跟着夹紧。")
                "month_challenge" -> TutorialPoint("男性站姿自检", "站起时轻提会阴，站稳后完全松开。咳嗽前可练习一次轻提。")
                "endurance_challenge" -> TutorialPoint("男性耐力自检", "用阴茎根部轻微内收确认上提，注意保持自然呼吸，结束时会阴能完全松开。")
                "long_term" -> TutorialPoint("男性日常巩固", "回到熟悉的会阴轻提感，把站姿练熟后再练习起身时轻提、站稳后松开。")
                else -> TutorialPoint("男性自定义起步", "用熟悉的阴茎根部轻微内收或会阴轻提感定位，从能自然呼吸并完全松开的节拍开始。")
            }
        } else {
            when (familyId) {
                "beginner" -> TutorialPoint("女性发力定位", "感觉阴道口和肛门周围轻轻向内、向上提，放松时回到原位。")
                "week_activate" -> TutorialPoint("女性坐姿和站姿自检", "换到坐站姿时，留意阴道口向内上提的感觉，小腹、臀部和大腿保持放松。")
                "month_challenge" -> TutorialPoint("女性站姿自检", "在起身或咳嗽前轻提阴道口和肛门周围，动作结束后完全松开。")
                "endurance_challenge" -> TutorialPoint("女性耐力自检", "保持阴道口向内、向上轻提的感觉，自然呼吸，结束时留意阴道口和肛门周围是否放松。")
                "long_term" -> TutorialPoint("女性日常巩固", "保持熟悉的盆底上提感，练习起身时轻提、站稳后松开。出现持续漏尿或下坠感时可寻求专业评估。")
                else -> TutorialPoint("女性自定义起步", "先找到阴道口和肛门周围轻提、放松的感觉，从节拍内能轻松完成的时长开始。")
            }
        }

    private fun readCustomPlans(prefs: Preferences): Map<String, CustomTrainingSettings> =
        prefs[keyCustomPlans]?.let {
            runCatching { backupJson.decodeFromString<Map<String, CustomTrainingSettings>>(it) }.getOrDefault(emptyMap())
        }.orEmpty()

    private val legacyCustomKeys = listOf(keyCustomContract, keyCustomRelax, keyCustomSets, keyCustomReps)

    private fun readLegacyCustomSettings(prefs: Preferences): CustomTrainingSettings? {
        if (legacyCustomKeys.none { it in prefs }) return null
        val defaults = CustomTrainingSettings()
        return CustomTrainingSettings(
            contractSec = prefs[keyCustomContract] ?: defaults.contractSec,
            relaxSec = prefs[keyCustomRelax] ?: defaults.relaxSec,
            sets = prefs[keyCustomSets] ?: defaults.sets,
            reps = prefs[keyCustomReps] ?: defaults.reps,
        )
    }

    private fun saveCustomSettings(
        prefs: MutablePreferences,
        planId: String,
        settings: CustomTrainingSettings,
    ) {
        if (planId == "custom") {
            prefs[keyCustomContract] = settings.contractSec
            prefs[keyCustomRelax] = settings.relaxSec
            prefs[keyCustomSets] = settings.sets
            prefs[keyCustomReps] = settings.reps
        } else {
            prefs[keyCustomPlans] = backupJson.encodeToString(readCustomPlans(prefs) + (planId to settings))
        }
    }

    private fun readState(prefs: Preferences, gender: ProfileGender? = null): PcTrainerState {
        val legacyCustomSettings = readLegacyCustomSettings(prefs)
        val customDefaults = legacyCustomSettings ?: CustomTrainingSettings()
        return PcTrainerState(
            activePlanId = prefs[keyPlanId],
            planStartDateIso = prefs[keyPlanStartDate],
            completedDatesIso = prefs[keyCompletedDates] ?: emptySet(),
            rpeDeltaSec = prefs[keyRpeDelta] ?: 0,
            lastRpeLabel = prefs[keyLastRpe],
            customContractSec = customDefaults.contractSec,
            customRelaxSec = customDefaults.relaxSec,
            customSets = customDefaults.sets,
            customReps = customDefaults.reps,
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
            customPlans = readCustomPlans(prefs),
            hasLegacyCustomSettings = legacyCustomSettings != null,
            timingAdjustment = prefs[keyTimingAdjustment]?.let { value ->
                runCatching { backupJson.decodeFromString<StageTimingAdjustment>(value) }.getOrNull()
            },
            planProgress = prefs[keyPlanProgress]?.let { value ->
                runCatching { backupJson.decodeFromString<Map<String, PlanProgress>>(value) }.getOrDefault(emptyMap())
            }.orEmpty(),
            trainingHistory = prefs[keyTrainingHistory]?.let { value ->
                runCatching { backupJson.decodeFromString<List<TrainingHistoryRecord>>(value) }.getOrDefault(emptyList())
            }.orEmpty(),
            profileGender = gender,
            lastStartedDay = prefs[keyLastStartedDay],
        )
    }

    private fun readPlanProgressMap(prefs: Preferences): Map<String, PlanProgress> =
        prefs[keyPlanProgress]?.let { value ->
            runCatching { backupJson.decodeFromString<Map<String, PlanProgress>>(value) }.getOrDefault(emptyMap())
        }.orEmpty()

    private fun readTrainingHistory(prefs: Preferences): List<TrainingHistoryRecord> =
        prefs[keyTrainingHistory]?.let { value ->
            runCatching { backupJson.decodeFromString<List<TrainingHistoryRecord>>(value) }.getOrDefault(emptyList())
        }.orEmpty()

    private fun savePlanProgressMap(prefs: MutablePreferences, map: Map<String, PlanProgress>) {
        prefs[keyPlanProgress] = backupJson.encodeToString(map)
    }

    private fun saveTrainingHistory(prefs: MutablePreferences, list: List<TrainingHistoryRecord>) {
        prefs[keyTrainingHistory] = backupJson.encodeToString(list)
    }

    private fun syncLegacyFieldsFromProgress(prefs: MutablePreferences, progress: PlanProgress) {
        if (progress.startedDateIso == null) prefs.remove(keyPlanStartDate) else prefs[keyPlanStartDate] = progress.startedDateIso
        if (progress.timingAdjustment == null) prefs.remove(keyTimingAdjustment)
        else prefs[keyTimingAdjustment] = backupJson.encodeToString(progress.timingAdjustment)
        if (progress.lastRpeLabel == null) prefs.remove(keyLastRpe) else prefs[keyLastRpe] = progress.lastRpeLabel
        prefs.remove(keyRpeDelta)
    }

    val state: Flow<PcTrainerState> = combine(context.pcTrainerDataStore.data, profilePreferences.gender) { prefs, gender ->
        readState(prefs, gender)
    }

    val hasPendingTrainingToday: Flow<Boolean> = state.combine(observeLocalDay(context)) { snapshot, today ->
        val startedToday = snapshot.lastStartedDay?.let { it == today.toEpochDay() }
            ?: (today.toString() in snapshot.completedDatesIso)
        !startedToday && resolveActivePlan(snapshot) != null
    }.distinctUntilChanged()

    override suspend fun exportJson(): String = backupJson.encodeToString(state.first())

    override fun renderBackupMarkdown(json: String): String {
        val snapshot = backupJson.decodeFromString<PcTrainerState>(json)
        val planName = snapshot.activePlanId?.let { id ->
            plansById[id]?.name ?: id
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
            val finishedRounds = snapshot.planProgress.filterValues { it.completedRounds > 0 }
            if (finishedRounds.isNotEmpty()) {
                appendLine()
                appendLine("## 已完成轮次")
                appendLine()
                finishedRounds.forEach { (id, prog) ->
                    val label = plansById[id]?.name ?: id
                    val latest = prog.lastCompletedRoundDateIso?.let { "（最近 $it）" }.orEmpty()
                    appendLine("- ${escapeMarkdown(label)}：${prog.completedRounds} 轮$latest")
                }
            }
            if (snapshot.trainingHistory.isNotEmpty()) {
                appendLine()
                appendLine("## 训练历史明细")
                appendLine()
                snapshot.trainingHistory.sortedByDescending { it.dateIso }.take(100).forEach { record ->
                    val roundDone = if (record.completedRound) " · 本轮完结" else ""
                    appendLine("- ${record.dateIso} · ${escapeMarkdown(record.planName)} · 第 ${record.roundNumber} 轮第 ${record.dayNumber} 天（${escapeMarkdown(record.rpeLabel)}）$roundDone")
                }
            }
            appendLine()
            appendLine("## 训练设置")
            appendLine()
            val customPlanIds = allPlans.filter { it.isCustom }.map { it.id }
            for (id in customPlanIds) {
                val settings = snapshot.customSettings(id)
                appendLine("- ${plansById.getValue(id).name}：${settings.sets} 组 × ${settings.reps} 次，收 ${settings.contractSec} 秒 / 放 ${settings.relaxSec} 秒")
            }
            snapshot.activePlanId?.takeIf { it in plansById }?.let { id ->
                val plan = resolvePlan(snapshot, id)
                val stage = baseStageFor(snapshot, plan)
                for ((name, offset) in feedbackOffsets(snapshot, plan, stage)) {
                    val sign = if (offset > 0) "+" else ""
                    appendLine("- ${escapeMarkdown(name)}体感调整：$sign$offset 秒")
                }
            }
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
        require(saved.activePlanId == null || saved.activePlanId in plansById)
        saved.planStartDateIso?.let { LocalDate.parse(it) }
        saved.completedDatesIso.forEach { LocalDate.parse(it) }
        saved.planProgress.values.forEach { prog ->
            prog.startedDateIso?.let { LocalDate.parse(it) }
            prog.completedDatesIso.forEach { LocalDate.parse(it) }
            prog.lastCompletedRoundDateIso?.let { LocalDate.parse(it) }
        }
        saved.trainingHistory.forEach { LocalDate.parse(it.dateIso) }
        (saved.customReminderTimes + listOf(saved.morningReminderTime, saved.noonReminderTime, saved.nightReminderTime))
            .forEach { LocalTime.parse(it) }
        context.pcTrainerDataStore.edit { prefs ->
            if (saved.activePlanId == null) prefs.remove(keyPlanId) else prefs[keyPlanId] = saved.activePlanId
            if (saved.planStartDateIso == null) prefs.remove(keyPlanStartDate) else prefs[keyPlanStartDate] = saved.planStartDateIso
            if (saved.lastRpeLabel == null) prefs.remove(keyLastRpe) else prefs[keyLastRpe] = saved.lastRpeLabel
            prefs[keyCompletedDates] = saved.completedDatesIso
            prefs[keyRpeDelta] = saved.rpeDeltaSec.coerceIn(-1, 3)
            val adjustment = saved.timingAdjustment?.takeIf { it.planId == saved.activePlanId }
            if (adjustment == null) prefs.remove(keyTimingAdjustment)
            else prefs[keyTimingAdjustment] = backupJson.encodeToString(adjustment)
            val importedProgress = saved.planProgress.filterKeys { it in plansById }.toMutableMap()
            val activeId = saved.activePlanId
            if (activeId != null && activeId !in importedProgress) {
                val migrated = saved.progressFor(activeId)
                if (migrated != PlanProgress()) {
                    importedProgress[activeId] = migrated
                }
            }
            savePlanProgressMap(prefs, importedProgress)
            saveTrainingHistory(prefs, saved.trainingHistory)
            val legacyCustomSettings = saved.legacyCustomSettings
            if (legacyCustomSettings != null) {
                saveCustomSettings(prefs, "custom", legacyCustomSettings.withinEditableRange())
            } else {
                legacyCustomKeys.forEach { prefs.remove(it) }
            }
            prefs[keyCustomPlans] = backupJson.encodeToString(
                saved.customPlans.filterKeys { id ->
                    plansById[id]?.let { it.isCustom && it.audience != null } == true
                }.mapValues { it.value.withinEditableRange() }
            )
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

    fun resolveActivePlan(state: PcTrainerState): TrainingPlan? {
        val plan = plansById[state.activePlanId] ?: return null
        if (plan.audience == null || plan.audience != state.profileGender) return null
        return resolvePlan(state, plan.id)
    }

    private suspend fun matchesProfile(planId: String?): Boolean {
        val audience = plansById[planId]?.audience ?: return false
        return audience == profilePreferences.gender.first()
    }

    fun resolvePlan(
        state: PcTrainerState,
        planId: String,
        customSettings: CustomTrainingSettings = state.customSettings(planId),
    ): TrainingPlan {
        val base = plansById[planId] ?: planTemplates.first()
        if (!base.isCustom) return base

        val stage = base.stages.single()
        val block = stage.exercises.single().copy(
            sets = customSettings.sets,
            reps = customSettings.reps,
            contractSec = customSettings.contractSec,
            relaxSec = customSettings.relaxSec,
        )
        return base.copy(
            summaryLine = "${block.sets} 组 × ${block.reps} 次 · 收 ${block.contractSec} 秒 / 放 ${block.relaxSec} 秒",
            stages = listOf(stage.copy(exercises = listOf(block))),
        )
    }

    private fun baseStageFor(state: PcTrainerState, plan: TrainingPlan): PlanStage {
        val currentDay = (state.completedDaysFor(plan) + 1).coerceIn(1, plan.totalDays)
        return plan.stages.firstOrNull { currentDay in it.dayStart..it.dayEnd } ?: plan.stages.last()
    }

    private fun feedbackOffsets(state: PcTrainerState, plan: TrainingPlan, stage: PlanStage): Map<String, Int> {
        if (state.profileGender != null && plan.audience != null && state.profileGender != plan.audience) return emptyMap()

        val progress = state.progressFor(plan)
        val saved = progress.timingAdjustment ?: state.timingAdjustment?.takeIf { it.planId == plan.id || it.planId == plan.familyId }
        val offsets = saved?.takeIf { (it.planId == plan.id || it.planId == plan.familyId) && it.stageStartDay == stage.dayStart }?.offsets.orEmpty()
        val legacyOffset = state.rpeDeltaSec.takeIf { saved == null && !plan.isCustom && (state.activePlanId == plan.id || state.activePlanId == plan.familyId) } ?: 0
        return buildMap {
            for (exercise in stage.exercises) {
                val offset = exercise.limitFeedbackOffset(offsets[exercise.name] ?: legacyOffset, plan.feedbackMaxSeconds)
                if (offset != 0) put(exercise.name, offset)
            }
        }
    }

    fun resolveTodayStage(state: PcTrainerState, plan: TrainingPlan): PlanStage {
        val stage = baseStageFor(state, plan)
        val offsets = feedbackOffsets(state, plan, stage)
        if (offsets.isEmpty()) return stage
        return stage.copy(
            exercises = stage.exercises.map { exercise ->
                if (!exercise.acceptsTimingFeedback) return@map exercise
                val offset = offsets[exercise.name] ?: return@map exercise
                val seconds = exercise.contractSec + offset
                exercise.copy(contractSec = seconds, relaxSec = seconds)
            }
        )
    }

    private fun clearTimingFeedback(prefs: MutablePreferences) {
        prefs.remove(keyRpeDelta)
        prefs.remove(keyTimingAdjustment)
        prefs.remove(keyLastRpe)
    }

    suspend fun selectPlan(planId: String, customSettings: CustomTrainingSettings? = null): Boolean {
        val plan = plansById[planId] ?: return false
        require(customSettings == null || plan.isCustom)
        val task = visibility.tryStartTask(key) ?: return false
        return task.use {
            val todayIso = LocalDate.now().toString()
            var allowed = false
            context.pcTrainerDataStore.edit { prefs ->
                if (!matchesProfile(planId)) return@edit
                allowed = true
                val before = readState(prefs)
                val currentId = before.activePlanId
                val progressMap = readPlanProgressMap(prefs).toMutableMap()

                if (customSettings != null) {
                    val settings = customSettings.withinEditableRange()
                    val previous = before.customSettings(planId)
                    if (previous.contractSec != settings.contractSec || previous.relaxSec != settings.relaxSec) {
                        val existing = progressMap[planId] ?: before.progressFor(planId)
                        val cleared = existing.copy(timingAdjustment = null, lastRpeLabel = null)
                        progressMap[planId] = cleared
                        if (currentId == planId) {
                            clearTimingFeedback(prefs)
                        }
                    }
                    saveCustomSettings(prefs, planId, settings)
                }

                // Snapshot outgoing plan's progress so switching away never loses unfinished progress
                if (currentId != null && currentId != planId) {
                    val outgoingProgress = before.progressFor(currentId)
                    if (outgoingProgress != PlanProgress() || currentId in progressMap) {
                        progressMap[currentId] = outgoingProgress
                    }
                }

                val targetProgress = when {
                    planId in progressMap -> progressMap.getValue(planId)
                    currentId == plan.familyId -> before.progressFor(currentId).let { carried ->
                        carried.copy(
                            timingAdjustment = carried.timingAdjustment?.copy(planId = planId),
                        )
                    }
                    else -> PlanProgress(startedDateIso = todayIso)
                }
                progressMap[planId] = targetProgress
                savePlanProgressMap(prefs, progressMap)

                prefs[keyPlanId] = planId
                syncLegacyFieldsFromProgress(prefs, targetProgress)
            }
            allowed
        }
    }

    /**
     * Resets ONLY the current round's unfinished progress for the active plan back to Day 1 (0%):
     * preserves completedRounds, lastCompletedRoundDateIso, all other plans' progress, and all trainingHistory.
     */
    suspend fun resetActivePlanProgress() {
        val task = visibility.tryStartTask(key) ?: return
        task.use {
            val todayIso = LocalDate.now().toString()
            context.pcTrainerDataStore.edit { prefs ->
                val activeId = prefs[keyPlanId] ?: return@edit
                if (!matchesProfile(activeId)) return@edit
                val before = readState(prefs)
                val progressMap = readPlanProgressMap(prefs).toMutableMap()
                val current = before.progressFor(activeId)
                val resetProgress = current.copy(
                    startedDateIso = todayIso,
                    completedDatesIso = emptySet(),
                    timingAdjustment = null,
                    lastRpeLabel = null,
                )
                progressMap[activeId] = resetProgress
                savePlanProgressMap(prefs, progressMap)
                syncLegacyFieldsFromProgress(prefs, resetProgress)
            }
        }
    }

    /**
     * Starts the next round for a plan whose current round is complete.
     * Clears only the current round check-ins and timing adjustments while keeping completedRounds and trainingHistory.
     */
    suspend fun startNextRound(planId: String): Boolean {
        val plan = plansById[planId] ?: return false
        val task = visibility.tryStartTask(key) ?: return false
        return task.use {
            val todayIso = LocalDate.now().toString()
            var started = false
            context.pcTrainerDataStore.edit { prefs ->
                if (!matchesProfile(planId)) return@edit
                val before = readState(prefs)
                val progressMap = readPlanProgressMap(prefs).toMutableMap()
                val current = before.progressFor(planId)
                if (!current.isCurrentRoundCompleted(plan.totalDays)) return@edit
                val nextRoundProgress = current.copy(
                    startedDateIso = todayIso,
                    completedDatesIso = emptySet(),
                    completedRounds = current.completedRounds.coerceAtLeast(1),
                    timingAdjustment = null,
                    lastRpeLabel = null,
                )
                progressMap[planId] = nextRoundProgress
                savePlanProgressMap(prefs, progressMap)
                if (prefs[keyPlanId] == planId) {
                    syncLegacyFieldsFromProgress(prefs, nextRoundProgress)
                }
                started = true
            }
            started
        }
    }

    /**
     * Debug-only helper to jump a plan's current round to a target day count (e.g. Day 12).
     * Never exposed in Release builds.
     */
    suspend fun debugJumpToDay(planId: String, targetDays: Int): Boolean {
        val plan = plansById[planId] ?: return false
        val task = visibility.tryStartTask(key) ?: return false
        return task.use {
            var updated = false
            context.pcTrainerDataStore.edit { prefs ->
                if (!matchesProfile(planId)) return@edit
                val clamped = targetDays.coerceIn(0, plan.totalDays)
                val today = LocalDate.now()
                val dates = (clamped downTo 1).map { offset ->
                    today.minusDays(offset.toLong()).toString()
                }.toSet()
                val startIso = if (clamped > 0) today.minusDays(clamped.toLong()).toString() else today.toString()
                val before = readState(prefs)
                val progressMap = readPlanProgressMap(prefs).toMutableMap()
                val current = before.progressFor(planId)
                val jumped = current.copy(
                    startedDateIso = startIso,
                    completedDatesIso = dates,
                    completedRounds = if (clamped >= plan.totalDays && current.completedRounds == 0) 1 else current.completedRounds,
                    lastCompletedRoundDateIso = if (clamped >= plan.totalDays) today.toString() else current.lastCompletedRoundDateIso,
                )
                progressMap[planId] = jumped
                savePlanProgressMap(prefs, progressMap)
                prefs[keyPlanId] = planId
                prefs[keyCompletedDates] = (prefs[keyCompletedDates] ?: emptySet()) + dates
                syncLegacyFieldsFromProgress(prefs, jumped)
                updated = true
            }
            updated
        }
    }

    internal suspend fun recordSessionStarted(day: LocalDate) {
        context.pcTrainerDataStore.edit { prefs ->
            prefs[keyLastStartedDay] = day.toEpochDay()
        }
    }

    suspend fun recordSessionCompleted(planId: String, rpeLevel: Int) {
        val todayIso = LocalDate.now().toString()
        context.pcTrainerDataStore.edit { prefs ->
            if (prefs[keyPlanId] != planId || !matchesProfile(planId)) return@edit
            val before = readState(prefs)
            val plan = resolvePlan(before, planId)
            val currentProgress = before.progressFor(planId)
            val wasCompleted = currentProgress.isCurrentRoundCompleted(plan.totalDays)
            val updatedDates = currentProgress.completedDatesIso + todayIso
            val justCompletedRound = !wasCompleted && updatedDates.size >= plan.totalDays
            val newCompletedRounds = if (justCompletedRound) currentProgress.completedRounds + 1 else currentProgress.completedRounds
            val roundNumber = if (justCompletedRound) newCompletedRounds else currentProgress.completedRounds + 1
            val dayNumber = updatedDates.size.coerceAtMost(plan.totalDays)

            val tempProgressBefore = currentProgress
            val tempProgressAfter = currentProgress.copy(
                startedDateIso = currentProgress.startedDateIso ?: todayIso,
                completedDatesIso = updatedDates,
            )
            val stateBefore = before.copy(
                planProgress = before.planProgress + (planId to tempProgressBefore),
                completedDatesIso = before.completedDatesIso + currentProgress.completedDatesIso,
            )
            val stateAfter = before.copy(
                planProgress = before.planProgress + (planId to tempProgressAfter),
                completedDatesIso = before.completedDatesIso + todayIso,
            )
            val currentStage = baseStageFor(stateBefore, plan)
            val nextStage = baseStageFor(stateAfter, plan)
            val delta = when (rpeLevel) {
                0 -> 1
                2 -> -1
                else -> 0
            }
            val previous = if (currentStage.dayStart == nextStage.dayStart) {
                feedbackOffsets(stateBefore, plan, currentStage)
            } else {
                emptyMap()
            }
            val nextOffsets = buildMap {
                for (exercise in nextStage.exercises) {
                    val offset = exercise.limitFeedbackOffset((previous[exercise.name] ?: 0) + delta, plan.feedbackMaxSeconds)
                    if (offset != 0) put(exercise.name, offset)
                }
            }
            val nextAdjustment = StageTimingAdjustment(planId, nextStage.dayStart, nextOffsets)
            val rpeSummary = when {
                nextStage.exercises.none { it.acceptsTimingFeedback } -> "已记录体感，下次按课表节拍训练"
                delta == 0 && nextStage.dayStart != currentStage.dayStart -> "已记录体感，下次按新阶段基础节拍训练"
                delta == 0 -> "上次体感刚刚好，保持当前调整"
                nextOffsets == previous && delta > 0 -> "可调主练已达时长上限"
                nextOffsets == previous -> "可调主练已达时长下限"
                delta > 0 -> "上次体感偏轻松，已按范围延长下次主练节拍"
                else -> "上次体感偏吃力，已按范围缩短下次主练节拍"
            }
            val rpeShortLabel = when (rpeLevel) {
                0 -> "偏轻松"
                2 -> "偏吃力"
                else -> "刚刚好"
            }

            val updatedProgress = tempProgressAfter.copy(
                completedRounds = newCompletedRounds,
                lastCompletedRoundDateIso = if (justCompletedRound) todayIso else currentProgress.lastCompletedRoundDateIso,
                timingAdjustment = nextAdjustment,
                lastRpeLabel = rpeSummary,
            )
            val progressMap = readPlanProgressMap(prefs).toMutableMap()
            progressMap[planId] = updatedProgress
            savePlanProgressMap(prefs, progressMap)

            val history = readTrainingHistory(prefs).toMutableList()
            history.removeAll { it.planId == planId && it.roundNumber == roundNumber && it.dateIso == todayIso }
            history.add(
                TrainingHistoryRecord(
                    planId = planId,
                    planName = plan.tabLabel,
                    roundNumber = roundNumber,
                    dayNumber = dayNumber,
                    dateIso = todayIso,
                    rpeLabel = rpeShortLabel,
                    completedRound = justCompletedRound,
                )
            )
            saveTrainingHistory(prefs, history)

            prefs[keyCompletedDates] = stateAfter.completedDatesIso
            syncLegacyFieldsFromProgress(prefs, updatedProgress)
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
