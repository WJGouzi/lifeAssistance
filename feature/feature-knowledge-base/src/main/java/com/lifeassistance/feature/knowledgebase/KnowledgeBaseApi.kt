package com.lifeassistance.feature.knowledgebase

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed class KbApiException(message: String) : Exception(message) {
    class ServiceOffline(message: String) : KbApiException(message)
    class Unauthorized(message: String) : KbApiException(message)
    class Conflict(message: String) : KbApiException(message)
    class ServerError(message: String) : KbApiException(message)
}

@Singleton
class KnowledgeBaseApi @Inject constructor() {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val baseUrl = BuildConfig.KB_BASE_URL.trimEnd('/')
    private val token = BuildConfig.KB_MOBILE_TOKEN.trim()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun Request.Builder.withAuthHeaders(): Request.Builder {
        if (token.isNotEmpty()) {
            header("Authorization", "Bearer $token")
        }
        val parsed = baseUrl.toHttpUrlOrNull()
        if (parsed != null && parsed.host in setOf("127.0.0.1", "10.0.2.2", "localhost")) {
            header("Host", "kb.wjlhm.top")
        }
        return this
    }

    private fun extractDetail(raw: String, fallback: String): String {
        if (raw.isBlank()) return fallback
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["detail"]?.jsonPrimitive?.content ?: fallback
        }.getOrElse { fallback }
    }

    private suspend fun executeRaw(request: Request): String = withContext(Dispatchers.IO) {
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw KbApiException.ServiceOffline("知序 Mac 服务当前不可用，请确认 Mac 已开机并联网。")
        }
        response.use { res ->
            val bodyText = res.body?.string().orEmpty()
            when {
                res.isSuccessful -> bodyText
                res.code == 401 -> throw KbApiException.Unauthorized(
                    extractDetail(bodyText, "移动端设备令牌无效，请更新构建配置后重装。"),
                )
                res.code == 403 -> throw KbApiException.Unauthorized(
                    extractDetail(bodyText, "访问被知序网关拒绝（403）。"),
                )
                res.code == 409 -> throw KbApiException.Conflict(
                    extractDetail(bodyText, "数据版本已变化或存在依赖冲突，请刷新后重试。"),
                )
                res.code in setOf(502, 503, 504) -> throw KbApiException.ServiceOffline(
                    "Mac 后端服务暂未就绪（HTTP ${res.code}），请稍候重试。",
                )
                else -> throw KbApiException.ServerError(
                    extractDetail(bodyText, "请求失败（HTTP ${res.code}）"),
                )
            }
        }
    }

    private suspend inline fun <reified T> get(path: String): T {
        val request = Request.Builder()
            .url("$baseUrl$path")
            .get()
            .withAuthHeaders()
            .build()
        return json.decodeFromString(executeRaw(request))
    }

    private suspend inline fun <reified B, reified T> sendJson(
        method: String,
        path: String,
        body: B,
    ): T {
        val payload = json.encodeToString(body).toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url("$baseUrl$path")
            .method(method, payload)
            .withAuthHeaders()
            .build()
        return json.decodeFromString(executeRaw(request))
    }

    suspend fun checkHealth(): Boolean {
        val raw = executeRaw(
            Request.Builder()
                .url("$baseUrl/health")
                .get()
                .withAuthHeaders()
                .build(),
        )
        return raw.contains("ok")
    }

    suspend fun overview(): KbOverview = get("/api/overview")

    suspend fun categories(): List<KbCategory> = get("/api/categories")

    suspend fun createCategory(body: KbCategoryBody): String {
        val obj: JsonObject = sendJson("POST", "/api/categories", body)
        return obj["category_id"]?.jsonPrimitive?.content.orEmpty()
    }

    suspend fun updateCategory(categoryId: String, body: KbCategoryBody) {
        sendJson<KbCategoryBody, JsonObject>("PUT", "/api/categories/$categoryId", body)
    }

    suspend fun deleteCategory(categoryId: String) {
        val request = Request.Builder()
            .url("$baseUrl/api/categories/$categoryId")
            .delete()
            .withAuthHeaders()
            .build()
        executeRaw(request)
    }

    suspend fun wikis(): List<KbWiki> = get("/api/wiki?compact=true")

    suspend fun wiki(wikiId: String): KbWiki = get("/api/wiki/$wikiId")

    suspend fun updateWiki(wikiId: String, body: KbWikiUpdate): KbWiki =
        sendJson("PATCH", "/api/wiki/$wikiId", body)

    suspend fun decideSuggestion(wikiId: String, position: Int, revision: Int, accept: Boolean): KbWiki {
        val action = if (accept) "apply" else "dismiss"
        return sendJson("POST", "/api/wiki/$wikiId/suggestions/$position/$action", mapOf("revision" to revision))
    }

    suspend fun sources(): List<KbSource> = get("/api/sources")

    suspend fun globalSearch(query: String): KbGlobalSearchResult {
        val url = "$baseUrl/api/global-search".toHttpUrlOrNull()!!
            .newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("kind", "all")
            .build()
        val request = Request.Builder()
            .url(url)
            .get()
            .withAuthHeaders()
            .build()
        return json.decodeFromString(executeRaw(request))
    }

    suspend fun askStream(
        query: String,
        categoryId: String?,
        onProgress: (String) -> Unit,
    ): KbAnswer = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(KbAskRequest(query = query, categoryId = categoryId))
            .toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url("$baseUrl/api/ask/stream")
            .post(payload)
            .withAuthHeaders()
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (_: IOException) {
            throw KbApiException.ServiceOffline("知序 Mac 服务当前不可用，无法发起提问。")
        }

        response.use { res ->
            if (!res.isSuccessful) {
                val raw = res.body?.string().orEmpty()
                if (res.code == 401 || res.code == 403) {
                    throw KbApiException.Unauthorized(extractDetail(raw, "访问令牌无效"))
                }
                if (res.code in setOf(502, 503, 504)) {
                    throw KbApiException.ServiceOffline("Mac 后端服务暂未就绪（HTTP ${res.code}）")
                }
                throw KbApiException.ServerError(extractDetail(raw, "问答请求失败（HTTP ${res.code}）"))
            }
            val body = res.body ?: throw KbApiException.ServerError("服务端未返回流式响应")
            var finalAnswer: KbAnswer? = null
            body.charStream().buffered().useLines { lines ->
                for (line in lines) {
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) continue
                    val event = json.parseToJsonElement(trimmed).jsonObject
                    when (event["type"]?.jsonPrimitive?.content) {
                        "progress" -> {
                            val label = event["label"]?.jsonPrimitive?.content.orEmpty()
                            val detail = event["detail"]?.jsonPrimitive?.content.orEmpty()
                            onProgress(if (detail.isNotBlank()) "$label · $detail" else label)
                        }
                        "result" -> {
                            val data = event["data"] ?: continue
                            finalAnswer = json.decodeFromJsonElement<KbAnswer>(data)
                        }
                        "error" -> {
                            val message = event["message"]?.jsonPrimitive?.content ?: "问答未完成"
                            throw KbApiException.ServerError(message)
                        }
                    }
                }
            }
            finalAnswer ?: throw KbApiException.ServerError("连接已结束，但未收到问答结果")
        }
    }

    suspend fun jobs(): List<KbJob> = get("/api/jobs")

    suspend fun retryJob(jobId: String): KbJob =
        sendJson("POST", "/api/jobs/$jobId/retry", emptyMap<String, String>())

    suspend fun reviews(): List<KbReview> = get("/api/reviews?compact=true")

    suspend fun decideReview(reviewId: String, accept: Boolean) {
        val status = if (accept) "accepted" else "rejected"
        val decision = if (accept) "手机端核对后已确认" else "手机端核对后已忽略"
        sendJson<Map<String, String>, JsonObject>(
            "PATCH",
            "/api/reviews/$reviewId",
            mapOf("status" to status, "decision" to decision),
        )
    }

    suspend fun relations(): KbRelationList = get("/api/knowledge/relations")

    suspend fun decideRelation(item: KbRelationReview, accept: Boolean) {
        val payload = mapOf(
            "card_id" to item.cardId,
            "source_id" to item.sourceId,
            "card_version_id" to item.cardVersionId,
            "source_version_id" to item.sourceVersionId,
            "status" to if (accept) "accepted" else "rejected",
            "decision" to if (accept) "手机端核对后已确认" else "手机端核对后已驳回",
        )
        sendJson<Map<String, String>, JsonObject>("PATCH", "/api/knowledge/relations", payload)
    }

    suspend fun fileImports(): List<KbWikiFileImport> = get("/api/wiki/file-imports")

    suspend fun decideFileImport(item: KbWikiFileImport, accept: Boolean) {
        val payload = mapOf(
            "sha256" to item.diskSha256,
            "revision" to item.revision.toString(),
            "status" to if (accept) "accepted" else "rejected",
        )
        // revision must be integer in WikiFileImportDecision
        val request = Request.Builder()
            .url("$baseUrl/api/wiki/file-imports/${item.wikiId}/decide")
            .post(
                """{"sha256":"${item.diskSha256}","revision":${item.revision},"status":"${if (accept) "accepted" else "rejected"}"}"""
                    .toRequestBody(jsonMediaType),
            )
            .withAuthHeaders()
            .build()
        executeRaw(request)
    }

    suspend fun uploadUrl(url: String, categoryId: String): KbUploadReceipt =
        sendJson("POST", "/api/sources/url", mapOf("url" to url, "category_id" to categoryId))

    suspend fun uploadFile(
        filename: String,
        contentType: String,
        bytes: ByteArray,
        categoryId: String,
    ): KbUploadReceipt = withContext(Dispatchers.IO) {
        val mediaType = contentType.toMediaType()
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("category_id", categoryId)
            .addFormDataPart("file", filename, bytes.toRequestBody(mediaType))
            .build()
        val request = Request.Builder()
            .url("$baseUrl/api/sources/upload")
            .post(multipart)
            .withAuthHeaders()
            .build()
        json.decodeFromString(executeRaw(request))
    }
}
