package com.lifeassistance.feature.dietguide

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun DietGuideScreen(
    onExit: () -> Unit,
    viewModel: DietGuideViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRerollConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // 每次进入工具时按当前时间重新对齐默认餐次（如 14:00 后切到晚餐）
        viewModel.syncDefaultMealByClock()
    }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    val handleBack = {
        when {
            state.drawerOpen -> viewModel.toggleDrawer(false)
            state.detailRecipeId != null -> viewModel.openDetail(null)
            state.showProfile -> viewModel.openProfile(false)
            else -> onExit()
        }
    }

    BackHandler(onBack = handleBack)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = handleBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                        }
                        Text(
                            text = when {
                                state.showProfile -> "膳食档案"
                                state.detailRecipeId != null -> "详尽做法"
                                else -> "膳食指南"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        // 顶栏不放置搜索按钮，仅保留纯图标膳食档案入口
                        if (!state.showProfile && state.detailRecipeId == null) {
                            IconButton(onClick = { viewModel.openProfile(true) }) {
                                Icon(Icons.Rounded.Settings, contentDescription = "膳食档案")
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!state.showProfile && state.detailRecipeId == null) {
                    NavigationBar {
                        DietGuideTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                DietGuideTab.BOX -> Icons.Rounded.CardGiftcard
                                DietGuideTab.KNOWLEDGE -> Icons.Rounded.AutoStories
                                DietGuideTab.HISTORY -> Icons.Rounded.History
                            }
                            NavigationBarItem(
                                selected = state.activeTab == tab,
                                onClick = { viewModel.setTab(tab) },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = { Text(tab.label, fontSize = 11.sp) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                when {
                    state.showProfile -> DietProfileView(
                        profile = state.payload.profile,
                        onToggleOption = viewModel::selectProfileOption,
                        onAddCustom = viewModel::addCustomOption,
                        onDeleteOption = viewModel::deleteProfileOption,
                        onDone = { viewModel.openProfile(false) },
                    )
                    state.detailRecipeId != null -> {
                        val recipe = state.findRecipe(state.detailRecipeId!!)
                        if (recipe != null) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                item {
                                    DietRecipeFullContent(
                                        recipe = recipe,
                                        profile = state.payload.profile,
                                        servingsLabel = state.payload.profile.servings,
                                        isFavorite = recipe.id in state.payload.favorites,
                                        checkedSteps = state.checkedSteps,
                                        imageLoader = viewModel.imageLoader,
                                        onSwap = null,
                                        onToggleFav = { viewModel.toggleFavorite(recipe.id) },
                                        onToggleStep = { idx -> viewModel.toggleStep(recipe.id, idx) },
                                        onCitationClick = viewModel::openCitation,
                                    )
                                }
                            }
                        }
                    }
                    state.activeTab == DietGuideTab.BOX -> DietBoxTab(
                        state = state,
                        imageLoader = viewModel.imageLoader,
                        onOpenBox = viewModel::openTodayBlindBox,
                        onSelectMeal = viewModel::selectMeal,
                        onSwapDish = viewModel::swapDish,
                        onToggleFav = viewModel::toggleFavorite,
                        onToggleStep = viewModel::toggleStep,
                        onCitationClick = viewModel::openCitation,
                        onRequestReroll = { showRerollConfirm = true },
                    )
                    state.activeTab == DietGuideTab.KNOWLEDGE -> DietKnowledgeTab(
                        state = state,
                        onOpenDrawer = { viewModel.toggleDrawer(true) },
                        onCitationClick = viewModel::openCitation,
                    )
                    else -> DietHistoryTab(
                        state = state,
                        onOpenDetail = viewModel::openDetail,
                        onToggleFav = viewModel::toggleFavorite,
                        onResetCooldown = viewModel::resetCooldown,
                    )
                }
            }
        }

        // 仿「知序」左侧抽屉：切换健康常识类别 + 抽屉内联网搜类别并保存本地
        if (state.drawerOpen && state.activeTab == DietGuideTab.KNOWLEDGE) {
            DietKnowledgeDrawer(
                items = state.allKnowledge,
                selectedTopic = state.knowledgeFilter,
                onDismiss = { viewModel.toggleDrawer(false) },
                onSelectTopic = viewModel::selectKnowledgeTopic,
                onSearchAndSave = viewModel::searchAndSaveKnowledgeCategory,
            )
        }
    }

    state.activeCitation?.let { cite ->
        AlertDialog(
            onDismissRequest = viewModel::closeCitation,
            title = { Text("权威来源 [${cite.id}]") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(cite.title, fontWeight = FontWeight.Bold)
                    Text("${cite.org} · ${cite.year}", style = MaterialTheme.typography.bodySmall)
                    Text(cite.summary, style = MaterialTheme.typography.bodyMedium)
                    Text("参考链接：${cite.url}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::closeCitation) { Text("知道了") }
            },
        )
    }

    if (showRerollConfirm) {
        AlertDialog(
            onDismissRequest = { showRerollConfirm = false },
            title = { Text("重新抽取今日三餐？") },
            text = { Text("将按当前档案重新抽取今日三餐，并避开近 ${DietGuideCatalog.COOLDOWN_DAYS} 天刚吃过的菜品。") },
            dismissButton = {
                TextButton(onClick = { showRerollConfirm = false }) { Text("取消") }
            },
            confirmButton = {
                TextButton(onClick = {
                    showRerollConfirm = false
                    viewModel.rerollToday()
                }) { Text("确认重抽") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DietBoxTab(
    state: DietGuideUiState,
    imageLoader: DietImageLoader,
    onOpenBox: () -> Unit,
    onSelectMeal: (DietMealType) -> Unit,
    onSwapDish: (DietMealType, Int) -> Unit,
    onToggleFav: (String) -> Unit,
    onToggleStep: (String, Int) -> Unit,
    onCitationClick: (Int) -> Unit,
    onRequestReroll: () -> Unit,
) {
    // 直接进入推荐界面，取消慢速「开盲盒」拦截页
    val todayPlan = state.todayPlan ?: remember(state.todayKey, state.allRecipes, state.payload.profile) {
        DietRuleEngine.buildDayPlan(
            today = java.time.LocalDate.now(),
            recipes = state.allRecipes,
            profile = state.payload.profile,
            recentDishDates = state.payload.recentDishDates,
        )
    }

    val dishIds = todayPlan.idsFor(state.activeMeal)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { dishIds.size.coerceAtLeast(1) })
    LaunchedEffect(state.activeMeal) {
        pagerState.scrollToPage(0)
    }
    val (tipText, tipCite) = DietGuideCatalog.pickTip(state.payload.profile.goals)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DietMealType.entries.forEach { meal ->
                    val selected = state.activeMeal == meal
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectMeal(meal) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                meal.label,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                if (meal == DietMealType.BREAKFAST) "组合" else "${todayPlan.idsFor(meal).size} 道",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            val mealRecipes = dishIds.mapNotNull { state.findRecipe(it) }
            val balance = FoodNutrientTable.evaluateMealBalance(mealRecipes, state.payload.profile)
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("本餐膳食核验", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        DietCiteBadge(2, onCitationClick)
                    }
                    Text(
                        text = if (balance.coveredCategories.isNotEmpty()) {
                            "已覆盖：${balance.coveredCategories.joinToString(" · ") { it.label }}"
                        } else {
                            "暂未识别到食材大类"
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    balance.missingHint?.let { hint ->
                        Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DietGuideCatalog.goalFocusSummary(state.payload.profile.goals)?.let { focus ->
                        Text(
                            "诉求重点：$focus",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text("今日健康小贴士", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        DietCiteBadge(tipCite, onCitationClick)
                    }
                    Text(tipText, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            if (dishIds.isNotEmpty()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    pageSpacing = 12.dp,
                    verticalAlignment = Alignment.Top,
                    key = { page -> dishIds[page] },
                ) { page ->
                    val recipe = state.findRecipe(dishIds[page])
                    if (recipe != null) {
                        DietRecipeFullContent(
                            recipe = recipe,
                            profile = state.payload.profile,
                            servingsLabel = state.payload.profile.servings,
                            isFavorite = recipe.id in state.payload.favorites,
                            checkedSteps = state.checkedSteps,
                            imageLoader = imageLoader,
                            onSwap = { onSwapDish(state.activeMeal, page) },
                            onToggleFav = { onToggleFav(recipe.id) },
                            onToggleStep = { idx -> onToggleStep(recipe.id, idx) },
                            onCitationClick = onCitationClick,
                        )
                    }
                }
            }
        }

        if (dishIds.size > 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(dishIds.size) { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(if (active) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "每日 0 点刷新 · 近 ${DietGuideCatalog.COOLDOWN_DAYS} 天防重复 · 左右滑切菜",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onRequestReroll) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "整套重抽")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DietRecipeFullContent(
    recipe: DietRecipe,
    profile: DietProfile,
    servingsLabel: String,
    isFavorite: Boolean,
    checkedSteps: Set<String>,
    imageLoader: DietImageLoader,
    onSwap: (() -> Unit)?,
    onToggleFav: () -> Unit,
    onToggleStep: (Int) -> Unit,
    onCitationClick: (Int) -> Unit,
) {
    val audit = remember(recipe, profile) { FoodNutrientTable.evaluateRecipe(recipe, profile) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(shape = RoundedCornerShape(18.dp)) {
            Column {
                DietRecipePhoto(recipe = recipe, imageLoader = imageLoader)
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(recipe.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "$servingsLabel · ${recipe.minutes} 分钟 · ${recipe.region}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (onSwap != null) {
                            IconButton(onClick = onSwap) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "换这道菜")
                            }
                        }
                        IconButton(onClick = onToggleFav) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isFavorite) "取消收藏" else "收藏做法",
                                tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                audit.statusBadge,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        recipe.tags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    tag,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    if (recipe.nutritionSummary.isNotBlank()) {
                        Text(
                            recipe.nutritionSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    audit.warnings.forEach { warn ->
                        Text(
                            "提醒：$warn",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(recipe.reason, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        recipe.cites.forEach { DietCiteBadge(it, onCitationClick) }
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("食材清单（$servingsLabel）", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                recipe.ingredients.forEach { ing ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ing.name, style = MaterialTheme.typography.bodySmall)
                        Text(ing.amount, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("详尽步骤（轻点打勾）", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                recipe.steps.forEachIndexed { idx, step ->
                    val done = "${recipe.id}-$idx" in checkedSteps
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (done) 0.4f else 0.8f))
                            .clickable { onToggleStep(idx) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                            } else {
                                Text("${idx + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Text(
            "提示：以上营养建议基于公开权威食养指南，仅供参考，不能替代临床医生诊断与治疗。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DietRecipePhoto(
    recipe: DietRecipe,
    imageLoader: DietImageLoader,
) {
    val bundledRes = when (recipe.id) {
        "b-sc-1" -> R.drawable.dish_breakfast_pumpkin_porridge
        "m-sc-1" -> R.drawable.dish_lunch_garlic_sprout_pork
        "v-sc-1" -> R.drawable.dish_lunch_blanched_lettuce
        else -> null
    }
    var retryTick by remember(recipe.imageUrl) { mutableStateOf(0) }
    val bitmap by produceState<Bitmap?>(initialValue = null, recipe.imageUrl, retryTick) {
        value = if (bundledRes == null && recipe.imageUrl.isNotBlank()) imageLoader.loadBitmap(recipe.imageUrl) else null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when {
            bundledRes != null -> {
                Image(
                    painter = painterResource(id = bundledRes),
                    contentDescription = recipe.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            bitmap != null -> {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = recipe.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                    Text(
                        if (recipe.imageUrl.isBlank()) "待接入该菜品实拍图" else "配图加载失败",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (recipe.imageUrl.isNotBlank()) {
                        IconButton(onClick = { retryTick++ }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "重试加载图片")
                        }
                    }
                }
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
        ) {
            Text(
                recipe.sourceLabel,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.inverseOnSurface,
            )
        }
    }
}

@Composable
private fun DietCiteBadge(id: Int, onClick: (Int) -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick(id) },
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            "[$id]",
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun DietKnowledgeTab(
    state: DietGuideUiState,
    onOpenDrawer: () -> Unit,
    onCitationClick: (Int) -> Unit,
) {
    val allItems = state.allKnowledge
    val filtered = if (state.knowledgeFilter == "全部") allItems else allItems.filter { it.topic == state.knowledgeFilter }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(Icons.Rounded.Menu, contentDescription = "切换常识类别")
                }
                Text(
                    "${state.knowledgeFilter} (${filtered.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        items(filtered) { item ->
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(item.topic, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 10.sp)
                        }
                        if (item.localSaved) {
                            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                Text("已存本地", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text(item.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(item.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        item.cites.forEach { DietCiteBadge(it, onCitationClick) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DietKnowledgeDrawer(
    items: List<DietKnowledgeItem>,
    selectedTopic: String,
    onDismiss: () -> Unit,
    onSelectTopic: (String) -> Unit,
    onSearchAndSave: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val topics = remember(items) { listOf("全部") + items.map { it.topic }.distinct() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f))
            .clickable(onClick = onDismiss),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxHeight()
                .width(268.dp)
                .clickable(enabled = false) {},
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("常识类别", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭抽屉")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { if (it.length <= 10) query = it },
                        placeholder = { Text("搜类别，如：痛风", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        onSearchAndSave(query)
                        query = ""
                    }) {
                        Icon(Icons.Rounded.Search, contentDescription = "在线搜索并保存类别")
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(topics) { topic ->
                        val count = if (topic == "全部") items.size else items.count { it.topic == topic }
                        val selected = topic == selectedTopic
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTopic(topic) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(topic, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DietHistoryTab(
    state: DietGuideUiState,
    onOpenDetail: (String) -> Unit,
    onToggleFav: (String) -> Unit,
    onResetCooldown: () -> Unit,
) {
    var mode by remember { mutableStateOf(0) } // 0: 往日盲盒, 1: 我的收藏
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
            ) {
                listOf("往日盲盒", "我的收藏 (${state.payload.favorites.size})").forEachIndexed { idx, label ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { mode = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (mode == idx) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        if (mode == 0) {
            item {
                Card(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("防重复冷却：近 ${DietGuideCatalog.COOLDOWN_DAYS} 天", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("过冷却期的家常菜可自然回归推荐池", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onResetCooldown) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "重置冷却")
                        }
                    }
                }
            }
            items(state.payload.savedDays) { day ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(day.dateKey, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        day.allIds().forEach { id ->
                            val r = state.findRecipe(id) ?: return@forEach
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenDetail(r.id) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(r.title, style = MaterialTheme.typography.bodySmall)
                                Text("${r.minutes} 分", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            val favs = state.payload.favorites.mapNotNull { state.findRecipe(it) }
            items(favs) { r ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDetail(r.id) },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.title, fontWeight = FontWeight.Bold)
                            Text("${r.region} · ${r.minutes} 分钟", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onToggleFav(r.id) }) {
                            Icon(Icons.Rounded.Favorite, contentDescription = "取消收藏", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun DietProfileView(
    profile: DietProfile,
    onToggleOption: (DietProfileGroup, String) -> Unit,
    onAddCustom: (DietProfileGroup, String) -> Unit,
    onDeleteOption: (DietProfileGroup, String) -> Unit,
    onDone: () -> Unit,
) {
    var addDialogGroup by remember { mutableStateOf<DietProfileGroup?>(null) }
    var addText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Pair<DietProfileGroup, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "轻点选中/取消 · 长按任意标签可删除 · 新增限 ${DietGuideCatalog.MAX_CUSTOM_LABEL_LEN} 字",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(DietProfileGroup.entries) { group ->
            val options = DietGuideCatalog.optionsFor(group, profile)
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(group.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        // 烹饪难度不提供新增按钮；其他新增按钮纯图标无文字
                        if (group.allowAdd) {
                            IconButton(onClick = {
                                addText = ""
                                addDialogGroup = group
                            }) {
                                Icon(Icons.Rounded.Add, contentDescription = "新增${group.title}")
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { option ->
                            val selected = when (group) {
                                DietProfileGroup.REGION -> profile.region == option
                                DietProfileGroup.GOALS -> option in profile.goals
                                DietProfileGroup.RESTRICTIONS -> option in profile.restrictions
                                DietProfileGroup.SERVINGS -> profile.servings == option
                                DietProfileGroup.DIFFICULTIES -> profile.difficulty == option
                            }
                            Surface(
                                modifier = Modifier.combinedClickable(
                                    onClick = { onToggleOption(group, option) },
                                    onLongClick = { deleteTarget = group to option },
                                ),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            ) {
                                Text(
                                    text = option,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("保存并返回")
            }
        }
    }

    addDialogGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { addDialogGroup = null },
            title = { Text("新增${group.title}") },
            text = {
                OutlinedTextField(
                    value = addText,
                    onValueChange = { if (it.length <= DietGuideCatalog.MAX_CUSTOM_LABEL_LEN) addText = it },
                    placeholder = { Text("不超过 ${DietGuideCatalog.MAX_CUSTOM_LABEL_LEN} 字") },
                    singleLine = true,
                )
            },
            dismissButton = {
                TextButton(onClick = { addDialogGroup = null }) { Text("取消") }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddCustom(group, addText)
                    addDialogGroup = null
                }) { Text("确认新增") }
            },
        )
    }

    deleteTarget?.let { (group, value) ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除该设置标签？") },
            text = { Text("确认移除「$value」吗？删除后会保持记忆。") },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteOption(group, value)
                    deleteTarget = null
                }) { Text("确认删除") }
            },
        )
    }
}
