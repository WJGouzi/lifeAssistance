package com.lifeassistance.feature.dietguide

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 统一多数据源菜谱适配接口（纯非 AI）。
 */
interface RecipeDataSource {
    val label: String
    suspend fun fetchRecipes(region: String): List<DietRecipe>
}

@Serializable
private data class RemoteRecipeEnvelope(
    val recipes: List<DietRecipe> = emptyList(),
)

/**
 * 数据源 1：结构化静态 JSON 菜谱包（可指向自托管 Cloudflare Pages / 静态站点）。
 */
class RemoteJsonRecipeSource(
    private val client: OkHttpClient,
    private val json: Json,
    private val endpointUrl: String,
    override val label: String = "静态权威库",
) : RecipeDataSource {
    override suspend fun fetchRecipes(region: String): List<DietRecipe> = withContext(Dispatchers.IO) {
        if (endpointUrl.isBlank()) return@withContext emptyList()
        val request = Request.Builder().url(endpointUrl).build()
        val body = runCatching {
            client.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull() ?: return@withContext emptyList()
        parseRemoteJson(body, json, label)
    }

    companion object {
        fun parseRemoteJson(raw: String, json: Json, fallbackLabel: String): List<DietRecipe> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return emptyList()
            val list = if (trimmed.startsWith("[")) {
                runCatching { json.decodeFromString<List<DietRecipe>>(trimmed) }.getOrDefault(emptyList())
            } else {
                runCatching { json.decodeFromString<RemoteRecipeEnvelope>(trimmed).recipes }.getOrDefault(emptyList())
            }
            return list.map { r ->
                if (r.sourceLabel.isBlank()) r.copy(sourceLabel = fallbackLabel) else r
            }
        }
    }
}

/**
 * 数据源 2：公开合规菜谱 API（TheMealDB 免密钥中餐列表 + 详情实拍图）。
 */
class TheMealDbChineseSource(
    private val client: OkHttpClient,
    private val json: Json,
    private val maxDetails: Int = 8,
) : RecipeDataSource {
    override val label: String = "公开菜谱 API"

    override suspend fun fetchRecipes(region: String): List<DietRecipe> = withContext(Dispatchers.IO) {
        val listUrl = "https://www.themealdb.com/api/json/v1/1/filter.php?a=Chinese"
        val listBody = httpGet(listUrl) ?: return@withContext emptyList()
        val ids = runCatching {
            json.parseToJsonElement(listBody).jsonObject["meals"]?.jsonArray
                ?.mapNotNull { it.jsonObject["idMeal"]?.jsonPrimitive?.content }
                ?.take(maxDetails)
                .orEmpty()
        }.getOrDefault(emptyList())

        coroutineScope {
            ids.map { id ->
                async {
                    val detailBody = httpGet("https://www.themealdb.com/api/json/v1/1/lookup.php?i=$id")
                        ?: return@async null
                    parseMealDetail(detailBody, json, label)
                }
            }.awaitAll().filterNotNull()
        }
    }

    private fun httpGet(url: String): String? = runCatching {
        val req = Request.Builder().url(url).build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }.getOrNull()

    companion object {
        fun parseMealDetail(raw: String, json: Json, sourceLabel: String): DietRecipe? {
            val meal = runCatching {
                json.parseToJsonElement(raw).jsonObject["meals"]?.jsonArray?.firstOrNull()?.jsonObject
            }.getOrNull() ?: return null
            return mapMealObject(meal, sourceLabel)
        }

        private fun mapMealObject(meal: JsonObject, sourceLabel: String): DietRecipe? {
            val id = meal["idMeal"]?.jsonPrimitive?.content ?: return null
            val title = meal["strMeal"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (title.isEmpty()) return null
            val thumb = meal["strMealThumb"]?.jsonPrimitive?.content?.trim().orEmpty()
            val instructions = meal["strInstructions"]?.jsonPrimitive?.content.orEmpty()
            val steps = instructions
                .split(Regex("\\r?\\n+"))
                .map { it.trim() }
                .filter { it.length >= 4 }
                .ifEmpty { listOf("参考原菜谱步骤依次备料与烹调。") }

            val ingredients = (1..20).mapNotNull { i ->
                val name = meal["strIngredient$i"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (name.isEmpty() || name.equals("null", ignoreCase = true)) return@mapNotNull null
                val amount = meal["strMeasure$i"]?.jsonPrimitive?.content?.trim().orEmpty()
                    .takeUnless { it.equals("null", ignoreCase = true) }
                    .orEmpty()
                    .ifBlank { "适量" }
                DietIngredient(name = name, amount = amount, group = "食材")
            }

            val isBreakfast = title.contains("congee", ignoreCase = true) ||
                title.contains("porridge", ignoreCase = true) ||
                title.contains("egg", ignoreCase = true)

            return DietRecipe(
                id = "mealdb-$id",
                mealScope = if (isBreakfast) "breakfast" else "main",
                region = "全国均衡",
                title = title,
                minutes = 25,
                difficulty = "家常30–40分",
                sourceLabel = sourceLabel,
                imageUrl = thumb,
                tags = listOf("在线实拍", "家常"),
                goals = listOf("均衡养生"),
                cites = listOf(1, 2),
                reason = "来自公开合规菜谱接口并附真实成品菜实拍图，可结合本地食养指南按需减油减盐。",
                ingredients = ingredients,
                steps = steps,
            )
        }
    }
}

/**
 * 多数据源编排仓库：并行尝试远端源，按菜品 ID/名称去重后交由 [DietRuleEngine] 筛选。
 */
@Singleton
class DietOnlineRepository @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val defaultSources: List<RecipeDataSource> = listOf(
        TheMealDbChineseSource(client = client, json = json),
    )

    suspend fun fetchOnlineRecipes(region: String, extraJsonUrl: String = ""): List<DietRecipe> {
        val sources = if (extraJsonUrl.isNotBlank()) {
            listOf(RemoteJsonRecipeSource(client, json, extraJsonUrl)) + defaultSources
        } else {
            defaultSources
        }
        val merged = linkedMapOf<String, DietRecipe>()
        for (source in sources) {
            val fetched = runCatching { source.fetchRecipes(region) }.getOrDefault(emptyList())
            for (recipe in fetched) {
                merged.putIfAbsent(recipe.id, recipe)
            }
        }
        return merged.values.toList()
    }
}
