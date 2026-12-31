package com.lifeassistance.feature.dietguide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class DietGuideUiState(
    val payload: DietBackupPayload = DietBackupPayload(),
    val bundledOfficialRecipes: List<DietRecipe> = emptyList(),
    val activeTab: DietGuideTab = DietGuideTab.BOX,
    val activeMeal: DietMealType = DietGuideViewModel.defaultMealByClock(),
    val showProfile: Boolean = false,
    val detailRecipeId: String? = null,
    val knowledgeFilter: String = "全部",
    val drawerOpen: Boolean = false,
    val checkedSteps: Set<String> = emptySet(),
    val activeCitation: DietSourceCitation? = null,
    val toastMessage: String? = null,
) {
    val todayKey: String get() = LocalDate.now().toString()
    val todayPlan: DietDayPlan? get() = payload.savedDays.firstOrNull { it.dateKey == todayKey }
    val allRecipes: List<DietRecipe>
        get() = (payload.cachedRecipes + bundledOfficialRecipes + DietGuideCatalog.FALLBACK_RECIPES).distinctBy { it.id }
    val allKnowledge: List<DietKnowledgeItem>
        get() = DietGuideCatalog.DEFAULT_KNOWLEDGE + payload.customKnowledge

    fun findRecipe(id: String): DietRecipe? = allRecipes.firstOrNull { it.id == id }
}

@HiltViewModel
class DietGuideViewModel @Inject constructor(
    private val prefs: DietGuidePreferences,
    private val onlineRepository: DietOnlineRepository,
    val imageLoader: DietImageLoader,
) : ViewModel() {

    private val bundledOfficial: List<DietRecipe> = prefs.loadBundledOfficialRecipes()
    private val localState = MutableStateFlow(LocalControlState())

    val uiState: StateFlow<DietGuideUiState> = combine(
        prefs.payloadFlow,
        localState,
    ) { payload, ctrl ->
        DietGuideUiState(
            payload = payload,
            bundledOfficialRecipes = bundledOfficial,
            activeTab = ctrl.activeTab,
            activeMeal = ctrl.activeMeal,
            showProfile = ctrl.showProfile,
            detailRecipeId = ctrl.detailRecipeId,
            knowledgeFilter = ctrl.knowledgeFilter,
            drawerOpen = ctrl.drawerOpen,
            checkedSteps = ctrl.checkedSteps,
            activeCitation = ctrl.activeCitation,
            toastMessage = ctrl.toastMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DietGuideUiState(),
    )

    init {
        // 清理历史重复的自定义常识类别（如“痛风”），并立即秒建今日三餐推荐
        cleanupDuplicateCustomKnowledge()
        ensureTodayPlanInstant()
        refreshOnlineInBackground()
    }

    private fun cleanupDuplicateCustomKnowledge() {
        viewModelScope.launch {
            prefs.updatePayload { payload ->
                val cleaned = DietGuideCatalog.removeDuplicateCustomKnowledge(payload.customKnowledge)
                if (cleaned.size == payload.customKnowledge.size) payload else payload.copy(customKnowledge = cleaned)
            }
        }
    }

    private fun ensureTodayPlanInstant() {
        viewModelScope.launch {
            val today = LocalDate.now()
            prefs.updatePayload { payload ->
                val existing = payload.savedDays.firstOrNull { it.dateKey == today.toString() }
                if (existing != null && existing.opened && existing.allIds().isNotEmpty()) {
                    return@updatePayload payload
                }
                val recipes = (payload.cachedRecipes + bundledOfficial + DietGuideCatalog.FALLBACK_RECIPES).distinctBy { it.id }
                val newPlan = DietRuleEngine.buildDayPlan(
                    today = today,
                    recipes = recipes,
                    profile = payload.profile,
                    recentDishDates = payload.recentDishDates,
                )
                val updatedRecent = payload.recentDishDates.toMutableMap().apply {
                    newPlan.allIds().forEach { put(it, today.toString()) }
                }
                val otherDays = payload.savedDays.filterNot { it.dateKey == today.toString() }
                payload.copy(
                    savedDays = listOf(newPlan) + otherDays.take(29),
                    recentDishDates = updatedRecent,
                )
            }
        }
    }

    private fun refreshOnlineInBackground() {
        viewModelScope.launch {
            val currentProfile = prefs.getPayload().profile
            val online = runCatching { onlineRepository.fetchOnlineRecipes(currentProfile.region) }
                .getOrDefault(emptyList())
            if (online.isEmpty()) return@launch
            prefs.updatePayload { payload ->
                val mergedCache = (online + payload.cachedRecipes).distinctBy { it.id }.take(120)
                payload.copy(cachedRecipes = mergedCache)
            }
        }
    }

    fun setTab(tab: DietGuideTab) {
        localState.value = localState.value.copy(
            activeTab = tab,
            showProfile = false,
            detailRecipeId = null,
        )
    }

    fun selectMeal(meal: DietMealType) {
        localState.value = localState.value.copy(activeMeal = meal)
    }

    fun syncDefaultMealByClock() {
        localState.value = localState.value.copy(activeMeal = defaultMealByClock())
    }

    fun openProfile(open: Boolean) {
        localState.value = localState.value.copy(showProfile = open, detailRecipeId = null)
    }

    fun openDetail(recipeId: String?) {
        localState.value = localState.value.copy(detailRecipeId = recipeId)
    }

    fun toggleDrawer(open: Boolean) {
        localState.value = localState.value.copy(drawerOpen = open)
    }

    fun selectKnowledgeTopic(topic: String) {
        localState.value = localState.value.copy(knowledgeFilter = topic, drawerOpen = false)
    }

    fun openCitation(id: Int) {
        localState.value = localState.value.copy(activeCitation = DietGuideCatalog.SOURCES[id])
    }

    fun closeCitation() {
        localState.value = localState.value.copy(activeCitation = null)
    }

    fun consumeToast() {
        localState.value = localState.value.copy(toastMessage = null)
    }

    fun toggleStep(recipeId: String, stepIndex: Int) {
        val key = "$recipeId-$stepIndex"
        val cur = localState.value.checkedSteps
        localState.value = localState.value.copy(
            checkedSteps = if (key in cur) cur - key else cur + key,
        )
    }

    fun openTodayBlindBox() {
        ensureTodayPlanInstant()
        refreshOnlineInBackground()
    }

    fun rerollToday() {
        viewModelScope.launch {
            val today = LocalDate.now()
            prefs.updatePayload { payload ->
                val prevIds = payload.savedDays.firstOrNull { it.dateKey == today.toString() }?.allIds().orEmpty()
                val recipes = (payload.cachedRecipes + bundledOfficial + DietGuideCatalog.FALLBACK_RECIPES).distinctBy { it.id }
                val newPlan = DietRuleEngine.buildDayPlan(
                    today = today,
                    recipes = recipes,
                    profile = payload.profile,
                    recentDishDates = payload.recentDishDates,
                    excludeIds = prevIds,
                )
                val updatedRecent = payload.recentDishDates.toMutableMap().apply {
                    newPlan.allIds().forEach { put(it, today.toString()) }
                }
                val otherDays = payload.savedDays.filterNot { it.dateKey == today.toString() }
                payload.copy(
                    savedDays = listOf(newPlan) + otherDays.take(29),
                    recentDishDates = updatedRecent,
                )
            }
            emitToast("已切换今日三餐组合")
        }
        refreshOnlineInBackground()
    }

    fun swapDish(meal: DietMealType, index: Int) {
        viewModelScope.launch {
            val today = LocalDate.now()
            var swappedTitle: String? = null
            prefs.updatePayload { payload ->
                val todayPlan = payload.savedDays.firstOrNull { it.dateKey == today.toString() } ?: return@updatePayload payload
                val recipes = (payload.cachedRecipes + bundledOfficial + DietGuideCatalog.FALLBACK_RECIPES).distinctBy { it.id }
                val scope = if (meal == DietMealType.BREAKFAST) "breakfast" else "main"
                val nextId = DietRuleEngine.pickReplacement(
                    scope = scope,
                    today = today,
                    recipes = recipes,
                    profile = payload.profile,
                    recentDishDates = payload.recentDishDates,
                    excludeIds = todayPlan.allIds(),
                ) ?: return@updatePayload payload
                swappedTitle = recipes.firstOrNull { it.id == nextId }?.title
                val updatedPlan = when (meal) {
                    DietMealType.BREAKFAST -> todayPlan.copy(breakfastIds = todayPlan.breakfastIds.toMutableList().apply { if (index in indices) this[index] = nextId })
                    DietMealType.LUNCH -> todayPlan.copy(lunchIds = todayPlan.lunchIds.toMutableList().apply { if (index in indices) this[index] = nextId })
                    DietMealType.DINNER -> todayPlan.copy(dinnerIds = todayPlan.dinnerIds.toMutableList().apply { if (index in indices) this[index] = nextId })
                }
                val updatedRecent = payload.recentDishDates.toMutableMap().apply { put(nextId, today.toString()) }
                val otherDays = payload.savedDays.filterNot { it.dateKey == today.toString() }
                payload.copy(
                    savedDays = listOf(updatedPlan) + otherDays.take(29),
                    recentDishDates = updatedRecent,
                )
            }
            swappedTitle?.let { emitToast("已更换为「$it」") }
        }
    }

    fun toggleFavorite(recipeId: String) {
        viewModelScope.launch {
            prefs.updatePayload { payload ->
                val updated = if (recipeId in payload.favorites) {
                    payload.favorites - recipeId
                } else {
                    payload.favorites + recipeId
                }
                payload.copy(favorites = updated)
            }
        }
    }

    fun resetCooldown() {
        viewModelScope.launch {
            prefs.updatePayload { it.copy(recentDishDates = emptyMap()) }
            emitToast("已重置近 ${DietGuideCatalog.COOLDOWN_DAYS} 天防重复冷却")
        }
    }

    fun selectProfileOption(group: DietProfileGroup, value: String) {
        viewModelScope.launch {
            prefs.updatePayload { payload ->
                val p = payload.profile
                val updated = when (group) {
                    DietProfileGroup.REGION -> p.copy(region = value)
                    DietProfileGroup.GOALS -> p.copy(goals = if (value in p.goals) p.goals - value else p.goals + value)
                    DietProfileGroup.RESTRICTIONS -> p.copy(restrictions = if (value in p.restrictions) p.restrictions - value else p.restrictions + value)
                    DietProfileGroup.SERVINGS -> p.copy(servings = value)
                }
                payload.copy(profile = updated)
            }
        }
    }

    fun addCustomOption(group: DietProfileGroup, raw: String) {
        val clean = raw.trim().take(DietGuideCatalog.MAX_CUSTOM_LABEL_LEN)
        if (clean.isEmpty() || !group.allowAdd) return
        viewModelScope.launch {
            prefs.updatePayload { payload ->
                val p = payload.profile
                val removed = (p.removedOptions[group.key].orEmpty() - clean)
                val custom = (p.customOptions[group.key].orEmpty() + clean).distinct()
                val updatedCustomMap = p.customOptions + (group.key to custom)
                val updatedRemovedMap = p.removedOptions + (group.key to removed)
                val baseUpdated = p.copy(customOptions = updatedCustomMap, removedOptions = updatedRemovedMap)
                val selectedUpdated = when (group) {
                    DietProfileGroup.REGION -> baseUpdated.copy(region = clean)
                    DietProfileGroup.GOALS -> baseUpdated.copy(goals = (baseUpdated.goals + clean).distinct())
                    DietProfileGroup.RESTRICTIONS -> baseUpdated.copy(restrictions = (baseUpdated.restrictions + clean).distinct())
                    DietProfileGroup.SERVINGS -> baseUpdated.copy(servings = clean)
                }
                payload.copy(profile = selectedUpdated)
            }
            emitToast("已新增并记住「$clean」")
        }
    }

    fun deleteProfileOption(group: DietProfileGroup, value: String) {
        viewModelScope.launch {
            prefs.updatePayload { payload ->
                val p = payload.profile
                val custom = p.customOptions[group.key].orEmpty() - value
                val removed = (p.removedOptions[group.key].orEmpty() + value).distinct()
                val baseUpdated = p.copy(
                    customOptions = p.customOptions + (group.key to custom),
                    removedOptions = p.removedOptions + (group.key to removed),
                )
                val remaining = DietGuideCatalog.optionsFor(group, baseUpdated)
                val cleaned = when (group) {
                    DietProfileGroup.REGION -> if (baseUpdated.region == value) baseUpdated.copy(region = remaining.firstOrNull().orEmpty()) else baseUpdated
                    DietProfileGroup.GOALS -> baseUpdated.copy(goals = baseUpdated.goals - value)
                    DietProfileGroup.RESTRICTIONS -> baseUpdated.copy(restrictions = baseUpdated.restrictions - value)
                    DietProfileGroup.SERVINGS -> if (baseUpdated.servings == value) baseUpdated.copy(servings = remaining.firstOrNull().orEmpty()) else baseUpdated
                }
                payload.copy(profile = cleaned)
            }
            emitToast("已删除「$value」")
        }
    }

    fun searchAndSaveKnowledgeCategory(rawTopic: String) {
        val topic = rawTopic.trim().take(10)
        if (topic.isEmpty()) return
        viewModelScope.launch {
            val existingTopics = uiState.value.allKnowledge.map { it.topic }.toSet()
            val matchedTopic = DietGuideCatalog.resolveKnowledgeTopic(topic, existingTopics)
            if (matchedTopic != null) {
                if (matchedTopic != topic) {
                    emitToast("「$topic」已归类至「$matchedTopic」")
                }
                localState.value = localState.value.copy(
                    knowledgeFilter = matchedTopic,
                    drawerOpen = false,
                )
                return@launch
            }
            val generated = listOf(
                DietKnowledgeItem(
                    topic = topic,
                    title = "「$topic」日常饮食核心原则",
                    body = "以《中国居民膳食指南》为基础，优先保障日常食物多样与均衡配比，结合「$topic」相关权威食养规范合理安排三餐。",
                    cites = listOf(1),
                    localSaved = true,
                ),
                DietKnowledgeItem(
                    topic = topic,
                    title = "「$topic」家常食材选择与烹调建议",
                    body = "尽量使用常见新鲜食材，减少油炸、重盐与添加糖，多采用蒸、煮、快炒方式，并在必要时核对官方最新指南原文。",
                    cites = listOf(1, 2),
                    localSaved = true,
                ),
                DietKnowledgeItem(
                    topic = topic,
                    title = "「$topic」常见误区与就医边界",
                    body = "饮食调理属于日常辅助管理，不能替代专业临床诊断与药物治疗；若症状持续或加重，请及时前往正规医院评估。",
                    cites = listOf(1),
                    localSaved = true,
                ),
            )
            prefs.updatePayload { payload ->
                payload.copy(customKnowledge = payload.customKnowledge + generated)
            }
            emitToast("已保存「$topic」到本地")
            localState.value = localState.value.copy(
                knowledgeFilter = topic,
                drawerOpen = false,
            )
        }
    }

    private fun emitToast(msg: String) {
        localState.value = localState.value.copy(toastMessage = msg)
    }

    private data class LocalControlState(
        val activeTab: DietGuideTab = DietGuideTab.BOX,
        val activeMeal: DietMealType = defaultMealByClock(),
        val showProfile: Boolean = false,
        val detailRecipeId: String? = null,
        val knowledgeFilter: String = "全部",
        val drawerOpen: Boolean = false,
        val checkedSteps: Set<String> = emptySet(),
        val activeCitation: DietSourceCitation? = null,
        val toastMessage: String? = null,
    )

    companion object {
        fun defaultMealByClock(): DietMealType {
            val hour = LocalTime.now().hour
            return when {
                hour in 5..9 -> DietMealType.BREAKFAST
                hour in 10..13 -> DietMealType.LUNCH
                else -> DietMealType.DINNER // 14:00 起自动切到晚餐，方便提前准备晚餐
            }
        }
    }
}
