package com.lifeassistance.feature.knowledgebase

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
import okhttp3.Response
import java.io.IOException
import java.net.Inet4Address
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

sealed class KbApiException(message: String) : Exception(message) {
    class ServiceOffline(message: String) : KbApiException(message)
    class Unauthorized(message: String) : KbApiException(message)
    class Conflict(message: String) : KbApiException(message)
    class ServerError(message: String) : KbApiException(message)
}

internal fun mobileAuthorization(token: String): String {
    if (token.isBlank()) {
        throw KbApiException.Unauthorized("此安装包缺少知序设备令牌，请更新到已配置令牌的版本。")
    }
    return "Bearer $token"
}

@Singleton
class KnowledgeBaseApi @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: KnowledgeBasePreferences,
) {
    private data class ResolvedRoute(
        val baseUrl: String,
        val mode: KbRouteMode,
        val resolvedAtMs: Long,
    )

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

    private val probeClient = client.newBuilder()
        .connectTimeout(850, TimeUnit.MILLISECONDS)
        .readTimeout(850, TimeUnit.MILLISECONDS)
        .build()

    private val publicUrl = BuildConfig.KB_BASE_URL.trimEnd('/')
    private val builtInLanUrl = BuildConfig.KB_LAN_URL.trimEnd('/')
    private val token = BuildConfig.KB_MOBILE_TOKEN.trim()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val routeMutex = Mutex()

    @Volatile
    private var cachedRoute: ResolvedRoute? = null

    val currentRouteMode: KbRouteMode
        get() = cachedRoute?.mode ?: KbRouteMode.PUBLIC_TUNNEL

    private fun normalizeLanUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val parsed = withScheme.toHttpUrlOrNull() ?: return ""
        val hasExplicitPort = withScheme.substringAfter("://").substringBefore('/').contains(':')
        return if (!hasExplicitPort && parsed.scheme == "http") {
            "${parsed.scheme}://${parsed.host}:5174"
        } else {
            "${parsed.scheme}://${parsed.host}:${parsed.port}"
        }
    }

    private fun isOnLocalNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    @Suppress("DEPRECATION")
    private suspend fun discoverMdnsLanUrl(): String? = withTimeoutOrNull(750L) {
        suspendCancellableCoroutine { cont ->
            val nsdManager = runCatching {
                context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            }.getOrNull()
            if (nsdManager == null) {
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }

            val finished = AtomicBoolean(false)
            lateinit var discoveryListener: NsdManager.DiscoveryListener

            fun finish(url: String?) {
                if (finished.compareAndSet(false, true)) {
                    runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }
                    if (cont.isActive) cont.resume(url)
                }
            }

            discoveryListener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}

                override fun onServiceFound(service: NsdServiceInfo) {
                    if (finished.get()) return
                    if (!service.serviceType.contains("_zhixu-kb._tcp")) return
                    runCatching {
                        nsdManager.resolveService(
                            service,
                            object : NsdManager.ResolveListener {
                                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                                override fun onServiceResolved(info: NsdServiceInfo) {
                                    val host = info.host
                                    val addr = if (host is Inet4Address) {
                                        host.hostAddress
                                    } else {
                                        host?.hostAddress?.takeIf { !it.contains(':') }
                                    }
                                    if (!addr.isNullOrBlank() && info.port > 0) {
                                        finish("http://$addr:${info.port}")
                                    }
                                }
                            },
                        )
                    }
                }

                override fun onServiceLost(service: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    finish(null)
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }

            cont.invokeOnCancellation {
                if (finished.compareAndSet(false, true)) {
                    runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }
                }
            }

            runCatching {
                nsdManager.discoverServices("_zhixu-kb._tcp.", NsdManager.PROTOCOL_DNS_SD, discoveryListener)
            }.onFailure {
                finish(null)
            }
        }
    }

    private fun probeHealthSync(candidateUrl: String): Boolean {
        val request = Request.Builder()
            .url("$candidateUrl/health")
            .get()
            .withAuthHeaders(candidateUrl)
            .build()
        return runCatching {
            probeClient.newCall(request).execute().use { res ->
                res.isSuccessful && (res.body?.string()?.contains("ok") == true)
            }
        }.getOrDefault(false)
    }

    private suspend fun resolveRoute(forceReprobe: Boolean = false): ResolvedRoute = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = cachedRoute
        if (!forceReprobe && existing != null && (now - existing.resolvedAtMs) < 25_000L) {
            if (existing.mode != KbRouteMode.LAN_DIRECT || isOnLocalNetwork()) {
                return@withContext existing
            }
        }

        routeMutex.withLock {
            val recheck = cachedRoute
            val lockNow = System.currentTimeMillis()
            if (!forceReprobe && recheck != null && (lockNow - recheck.resolvedAtMs) < 25_000L) {
                if (recheck.mode != KbRouteMode.LAN_DIRECT || isOnLocalNetwork()) {
                    return@withLock recheck
                }
            }

            if (token.isNotEmpty() && isOnLocalNetwork()) {
                val mdnsDeferred = async { discoverMdnsLanUrl() }
                val staticCandidates = listOf(
                    normalizeLanUrl(prefs.getCustomLanUrl()),
                    normalizeLanUrl(builtInLanUrl),
                ).filter { it.isNotEmpty() }

                val fastHit = coroutineScope {
                    staticCandidates.map { candidate ->
                        async { if (probeHealthSync(candidate)) candidate else null }
                    }.firstNotNullOfOrNull { it.await() }
                }
                val selectedLan = fastHit ?: run {
                    val mdnsUrl = mdnsDeferred.await()?.let(::normalizeLanUrl).orEmpty()
                    if (mdnsUrl.isNotEmpty() && mdnsUrl !in staticCandidates && probeHealthSync(mdnsUrl)) {
                        mdnsUrl
                    } else {
                        null
                    }
                }
                if (selectedLan != null) {
                    return@withLock ResolvedRoute(selectedLan, KbRouteMode.LAN_DIRECT, System.currentTimeMillis()).also {
                        cachedRoute = it
                    }
                }
            }

            ResolvedRoute(publicUrl, KbRouteMode.PUBLIC_TUNNEL, System.currentTimeMillis()).also {
                cachedRoute = it
            }
        }
    }

    suspend fun reselectRoute(): KbRouteMode = resolveRoute(forceReprobe = true).mode

    private fun Request.Builder.withAuthHeaders(targetBaseUrl: String): Request.Builder {
        header("Authorization", mobileAuthorization(token))
        val parsed = targetBaseUrl.toHttpUrlOrNull()
        if (parsed != null && parsed.host in setOf("127.0.0.1", "10.0.2.2", "localhost") &&
            publicUrl.toHttpUrlOrNull()?.host == "kb.wjlhm.top"
        ) {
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

    private fun handleErrorResponse(res: Response, bodyText: String): Nothing {
        when {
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

    private suspend fun executeWithFailover(buildRequest: (baseUrl: String) -> Request): String = withContext(Dispatchers.IO) {
        val primaryRoute = resolveRoute()
        val response = try {
            client.newCall(buildRequest(primaryRoute.baseUrl)).execute()
        } catch (e: IOException) {
            if (primaryRoute.mode == KbRouteMode.LAN_DIRECT && publicUrl.isNotEmpty() && primaryRoute.baseUrl != publicUrl) {
                cachedRoute = ResolvedRoute(publicUrl, KbRouteMode.PUBLIC_TUNNEL, System.currentTimeMillis())
                try {
                    client.newCall(buildRequest(publicUrl)).execute()
                } catch (_: IOException) {
                    throw KbApiException.ServiceOffline("知序 Mac 服务当前不可用，请确认 Mac 已开机并联网。")
                }
            } else {
                throw KbApiException.ServiceOffline("知序 Mac 服务当前不可用，请确认 Mac 已开机并联网。")
            }
        }
        response.use { res ->
            val bodyText = res.body?.string().orEmpty()
            if (res.isSuccessful) bodyText else handleErrorResponse(res, bodyText)
        }
    }

    private suspend inline fun <reified T> get(path: String): T =
        json.decodeFromString(
            executeWithFailover { baseUrl ->
                Request.Builder()
                    .url("$baseUrl$path")
                    .get()
                    .withAuthHeaders(baseUrl)
                    .build()
            },
        )

    private suspend inline fun <reified B, reified T> sendJson(
        method: String,
        path: String,
        body: B,
    ): T {
        val payloadText = json.encodeToString(body)
        return json.decodeFromString(
            executeWithFailover { baseUrl ->
                Request.Builder()
                    .url("$baseUrl$path")
                    .method(method, payloadText.toRequestBody(jsonMediaType))
                    .withAuthHeaders(baseUrl)
                    .build()
            },
        )
    }

    suspend fun checkHealth(): Boolean {
        val raw = executeWithFailover { baseUrl ->
            Request.Builder()
                .url("$baseUrl/health")
                .get()
                .withAuthHeaders(baseUrl)
                .build()
        }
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
        executeWithFailover { baseUrl ->
            Request.Builder()
                .url("$baseUrl/api/categories/$categoryId")
                .delete()
                .withAuthHeaders(baseUrl)
                .build()
        }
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

    suspend fun answers(): List<KbAnswer> = get("/api/answers")

    suspend fun globalSearch(query: String): KbGlobalSearchResult {
        return json.decodeFromString(
            executeWithFailover { baseUrl ->
                val url = "$baseUrl/api/global-search".toHttpUrlOrNull()!!
                    .newBuilder()
                    .addQueryParameter("q", query)
                    .addQueryParameter("kind", "all")
                    .build()
                Request.Builder()
                    .url(url)
                    .get()
                    .withAuthHeaders(baseUrl)
                    .build()
            },
        )
    }

    suspend fun askStream(
        query: String,
        categoryId: String?,
        onProgress: (String) -> Unit,
    ): KbAnswer = withContext(Dispatchers.IO) {
        val payloadText = json.encodeToString(KbAskRequest(query = query, categoryId = categoryId))
        fun buildAskRequest(baseUrl: String): Request = Request.Builder()
            .url("$baseUrl/api/ask/stream")
            .post(payloadText.toRequestBody(jsonMediaType))
            .withAuthHeaders(baseUrl)
            .build()

        val route = resolveRoute()
        val response = try {
            client.newCall(buildAskRequest(route.baseUrl)).execute()
        } catch (_: IOException) {
            if (route.mode == KbRouteMode.LAN_DIRECT && publicUrl.isNotEmpty() && route.baseUrl != publicUrl) {
                cachedRoute = ResolvedRoute(publicUrl, KbRouteMode.PUBLIC_TUNNEL, System.currentTimeMillis())
                try {
                    client.newCall(buildAskRequest(publicUrl)).execute()
                } catch (_: IOException) {
                    throw KbApiException.ServiceOffline("知序 Mac 服务当前不可用，无法发起提问。")
                }
            } else {
                throw KbApiException.ServiceOffline("知序 Mac 服务当前不可用，无法发起提问。")
            }
        }

        response.use { res ->
            if (!res.isSuccessful) {
                val raw = res.body?.string().orEmpty()
                handleErrorResponse(res, raw)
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
        executeWithFailover { baseUrl ->
            Request.Builder()
                .url("$baseUrl/api/wiki/file-imports/${item.wikiId}/decide")
                .post(
                    """{"sha256":"${item.diskSha256}","revision":${item.revision},"status":"${if (accept) "accepted" else "rejected"}"}"""
                        .toRequestBody(jsonMediaType),
                )
                .withAuthHeaders(baseUrl)
                .build()
        }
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
        json.decodeFromString(
            executeWithFailover { baseUrl ->
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("category_id", categoryId)
                    .addFormDataPart("file", filename, bytes.toRequestBody(mediaType))
                    .build()
                Request.Builder()
                    .url("$baseUrl/api/sources/upload")
                    .post(multipart)
                    .withAuthHeaders(baseUrl)
                    .build()
            },
        )
    }
}
