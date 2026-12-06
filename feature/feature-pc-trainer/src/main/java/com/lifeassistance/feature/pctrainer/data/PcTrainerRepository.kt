package com.lifeassistance.feature.pctrainer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.pcTrainerDataStore: DataStore<Preferences> by preferencesDataStore(name = "pc_trainer_prefs")

data class TutorialPoint(
    val title: String,
    val detail: String,
)

data class TrainingPlan(
    val id: String,
    val tabLabel: String,
    val badgeTitle: String,
    val shortCode: String,
    val progressPercent: Int,
    val headline: String,
    val scheduleSummary: String,
    val detailLine: String,
    val totalSets: Int,
    val repsPerSet: Int,
    val contractSec: Int,
    val relaxSec: Int,
    val tutorials: List<TutorialPoint>,
)

data class ReminderItem(
    val id: String,
    val title: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean,
)

data class PcTrainerState(
    val activePlanId: String = "month_challenge",
    val customContractSec: Int = 5,
    val customRelaxSec: Int = 5,
    val customSets: Int = 3,
    val completedSetsToday: Int = 0,
    val morningReminderEnabled: Boolean = true,
    val noonReminderEnabled: Boolean = true,
    val nightReminderEnabled: Boolean = true,
    val customReminderTime: String? = null,
)

@Singleton
class PcTrainerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyPlanId = stringPreferencesKey("active_plan_id")
    private val keyCustomContract = intPreferencesKey("custom_contract_sec")
    private val keyCustomRelax = intPreferencesKey("custom_relax_sec")
    private val keyCustomSets = intPreferencesKey("custom_sets")
    private val keyCompletedToday = intPreferencesKey("completed_sets_today")
    private val keyMorning = booleanPreferencesKey("reminder_morning")
    private val keyNoon = booleanPreferencesKey("reminder_noon")
    private val keyNight = booleanPreferencesKey("reminder_night")
    private val keyCustomTime = stringPreferencesKey("reminder_custom_time")

    val allPlans: List<TrainingPlan> = listOf(
        TrainingPlan(
            id = "beginner",
            tabLabel = "零基础",
            badgeTitle = "零基础入门 · Day 1/3",
            shortCode = "零基础 · D1",
            progressPercent = 33,
            headline = "仰卧屈膝位 · 建立神经募集",
            scheduleSummary = "今日课表：3s 慢收 + 3s 放松 · 3 组 (约 3 分 30 秒)",
            detailLine = "3 组 · 预计 3 分 30 秒 · 3s 慢收 / 3s 彻底放松",
            totalSets = 3,
            repsPerSet = 10,
            contractSec = 3,
            relaxSec = 3,
            tutorials = listOf(
                TutorialPoint("1:1 放松法则", "收缩 3 秒必须配足 3 秒彻底放松，防止盆底肌过度紧张。"),
                TutorialPoint("逆向凯格尔 (Reverse Kegel)", "吸气时想象盆底像降落伞一样轻轻向下沉展，避免憋气。"),
            ),
        ),
        TrainingPlan(
            id = "week_activate",
            tabLabel = "7天激活",
            badgeTitle = "7天激活 · Day 4/7",
            shortCode = "7天激活 · D4",
            progressPercent = 57,
            headline = "仰卧过渡坐姿 · 快慢肌交替",
            scheduleSummary = "今日课表：5s 慢肌耐力 + 1s 快肌爆发 · 3 组 (约 4 分 50 秒)",
            detailLine = "3 组 · 预计 4 分 50 秒 · 5s 耐力 + 1s 快收交替",
            totalSets = 3,
            repsPerSet = 10,
            contractSec = 5,
            relaxSec = 5,
            tutorials = listOf(
                TutorialPoint("慢肌耐力募集", "呼气匀速上提至 7 成力并保持 5 秒，小腹与臀部全程松软。"),
                TutorialPoint("快肌神经爆发", "1 秒干脆利落收紧即放，激活快缩肌纤维反应速度。"),
            ),
        ),
        TrainingPlan(
            id = "month_challenge",
            tabLabel = "1个月挑战",
            badgeTitle = "1个月挑战 · Day 8/30",
            shortCode = "1个月挑战 · D8",
            progressPercent = 27,
            headline = "阶梯超负荷综合进阶（坐姿/站姿）",
            scheduleSummary = "今日课表：快收闪击 + 慢收长憋 · 4 组 (约 6 分 20 秒)",
            detailLine = "4 组 · 预计 6 分 20 秒 · 3次快闪 + 5~7s 长憋",
            totalSets = 4,
            repsPerSet = 10,
            contractSec = 5,
            relaxSec = 5,
            tutorials = listOf(
                TutorialPoint("阶梯组合 (The Ladder)", "3 次快收闪击后紧接 1 次 5~7 秒长憋。"),
                TutorialPoint("腹压反射 (The Knack)", "咳嗽或搬重物前先瞬间预收 PC 肌。"),
            ),
        ),
        TrainingPlan(
            id = "long_term",
            tabLabel = "长期巩固",
            badgeTitle = "长期巩固 · 第 9 周",
            shortCode = "长期巩固 · W9",
            progressPercent = 82,
            headline = "站姿抗重力巅峰耐力与金字塔组",
            scheduleSummary = "今日课表：金字塔递增组 (2s-10s) · 4 组 (约 8 分 00 秒)",
            detailLine = "4 组 · 预计 8 分钟 · 站姿 10s 巅峰保持 + 2分钟逆向放松",
            totalSets = 4,
            repsPerSet = 10,
            contractSec = 8,
            relaxSec = 6,
            tutorials = listOf(
                TutorialPoint("金字塔递增组", "按 2s-4s-6s-8s-10s 逐级递进保持时长，突破力量平台。"),
                TutorialPoint("练后逆向放松", "完成后务必进行 2 分钟深腹式呼吸，彻底释放盆底张力。"),
            ),
        ),
        TrainingPlan(
            id = "custom",
            tabLabel = "自定义",
            badgeTitle = "自定义节拍 · 个性化方案",
            shortCode = "自定义 · 节拍器",
            progressPercent = 50,
            headline = "自由编排收缩/放松秒数与组数",
            scheduleSummary = "今日课表：自定义节拍 · 自由组合",
            detailLine = "按个人体感自由调整负荷，练后支持 RPE 自适应微调",
            totalSets = 3,
            repsPerSet = 10,
            contractSec = 5,
            relaxSec = 5,
            tutorials = listOf(
                TutorialPoint("RPE 自适应法则", "练后反馈「太轻松」自动 +1s，「有点吃力」自动降载保护。"),
                TutorialPoint("防代偿铁律", "任何强度下都不可屏气、不可收紧腹肌或夹紧臀部。"),
            ),
        ),
    )

    val state: Flow<PcTrainerState> = context.pcTrainerDataStore.data.map { prefs ->
        PcTrainerState(
            activePlanId = prefs[keyPlanId] ?: "month_challenge",
            customContractSec = prefs[keyCustomContract] ?: 5,
            customRelaxSec = prefs[keyCustomRelax] ?: 5,
            customSets = prefs[keyCustomSets] ?: 3,
            completedSetsToday = prefs[keyCompletedToday] ?: 0,
            morningReminderEnabled = prefs[keyMorning] ?: true,
            noonReminderEnabled = prefs[keyNoon] ?: true,
            nightReminderEnabled = prefs[keyNight] ?: true,
            customReminderTime = prefs[keyCustomTime],
        )
    }

    fun resolvePlan(state: PcTrainerState, planId: String = state.activePlanId): TrainingPlan {
        val base = allPlans.firstOrNull { it.id == planId } ?: allPlans[2]
        return if (base.id == "custom") {
            base.copy(
                totalSets = state.customSets,
                contractSec = state.customContractSec,
                relaxSec = state.customRelaxSec,
                scheduleSummary = "今日课表：收缩 ${state.customContractSec}s / 放松 ${state.customRelaxSec}s · ${state.customSets} 组",
                detailLine = "${state.customSets} 组 · 收缩 ${state.customContractSec}s / 放松 ${state.customRelaxSec}s · 自定义节拍",
            )
        } else {
            base
        }
    }

    suspend fun setActivePlan(planId: String) {
        context.pcTrainerDataStore.edit { it[keyPlanId] = planId }
    }

    suspend fun updateCustomPlan(contractSec: Int, relaxSec: Int, sets: Int) {
        context.pcTrainerDataStore.edit {
            it[keyCustomContract] = contractSec.coerceIn(2, 12)
            it[keyCustomRelax] = relaxSec.coerceIn(2, 12)
            it[keyCustomSets] = sets.coerceIn(1, 6)
        }
    }

    suspend fun recordSessionCompleted(rpeLevel: Int) {
        context.pcTrainerDataStore.edit { prefs ->
            val current = prefs[keyCompletedToday] ?: 0
            prefs[keyCompletedToday] = current + 1
            // Adaptive adjustment for custom plan based on RPE feedback
            val contract = prefs[keyCustomContract] ?: 5
            if (rpeLevel == 0) prefs[keyCustomContract] = (contract + 1).coerceAtMost(12)
            if (rpeLevel == 2) prefs[keyCustomContract] = (contract - 1).coerceAtLeast(3)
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

    suspend fun setCustomReminderTime(timeText: String?) {
        context.pcTrainerDataStore.edit {
            if (timeText == null) it.remove(keyCustomTime) else it[keyCustomTime] = timeText
        }
    }
}
