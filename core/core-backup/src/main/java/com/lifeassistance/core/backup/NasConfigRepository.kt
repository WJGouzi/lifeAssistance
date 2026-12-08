package com.lifeassistance.core.backup

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Xml
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

private val Context.backupDataStore: DataStore<Preferences> by preferencesDataStore(name = "backup_prefs")

data class NasConfig(
    val webDavUrl: String = "",
    val username: String = "",
    val password: String = "",
    val verified: Boolean = false,
    val lastSyncEpochMs: Long? = null,
) {
    val isConfigured: Boolean
        get() = verified && webDavUrl.isNotBlank()
}

enum class NasBackupOutcome {
    SAVED,
    SAVED_WITH_HISTORY,
}

enum class NasReachability {
    NOT_CONFIGURED,
    WIFI_REQUIRED,
    CHECKING,
    REACHABLE,
    UNREACHABLE,
}

@Singleton
class NasConfigRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyUrl = stringPreferencesKey("nas_webdav_url")
    private val keyUser = stringPreferencesKey("nas_username")
    private val keyPass = stringPreferencesKey("nas_password")
    private val keyVerified = booleanPreferencesKey("nas_verified")
    private val keyLastSync = longPreferencesKey("nas_last_sync_ms")

    private val httpClient = OkHttpClient.Builder().followRedirects(false).build()
    private val backupTimestamp = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss XXX", Locale.ROOT)
    private val datedBackupFile = Regex("""\d{4}-\d{2}-\d{2} \d{2}([:：])\d{2}\1\d{2}_backup\.(json|md)""")
    private val temporaryBackupFile = Regex("""\.(upload|previous)-[0-9a-f-]{36}\.(json|md)""")

    val config: Flow<NasConfig> = context.backupDataStore.data.map { prefs ->
        NasConfig(
            webDavUrl = prefs[keyUrl].orEmpty(),
            username = prefs[keyUser].orEmpty(),
            password = prefs[keyPass].orEmpty(),
            verified = prefs[keyVerified] ?: false,
            lastSyncEpochMs = prefs[keyLastSync],
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeReachability(): Flow<NasReachability> = config
        .distinctUntilChanged { old, new ->
            old.copy(lastSyncEpochMs = null) == new.copy(lastSyncEpochMs = null)
        }
        .flatMapLatest { target ->
            if (!target.isConfigured) {
                flowOf(NasReachability.NOT_CONFIGURED)
            } else {
                wifiNetworkChanges().transformLatest { network ->
                    if (network == null) {
                        emit(NasReachability.WIFI_REQUIRED)
                    } else {
                        emit(NasReachability.CHECKING)
                        emit(
                            if (probeDirectory(target, network)) NasReachability.REACHABLE
                            else NasReachability.UNREACHABLE,
                        )
                    }
                }
            }
        }

    private fun wifiNetworkChanges(): Flow<Network?> = callbackFlow {
        val connectivity = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
        val networks = linkedSetOf<Network>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                networks.add(network)
                trySend(networks.firstOrNull())
            }

            override fun onLost(network: Network) {
                networks.remove(network)
                trySend(networks.firstOrNull())
            }
        }
        // LAN-only Wi-Fi can reach the NAS while mobile data is the default internet route.
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        trySend(null)
        connectivity.registerNetworkCallback(request, callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private suspend fun probeDirectory(target: NasConfig, network: Network): Boolean {
        val url = runCatching { directoryUrl(target.webDavUrl) }.getOrNull() ?: return false
        val client = httpClient.newBuilder()
            .socketFactory(network.socketFactory)
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> = network.getAllByName(hostname).toList()
            })
            .proxy(Proxy.NO_PROXY)
            .retryOnConnectionFailure(false)
            .callTimeout(4, TimeUnit.SECONDS)
            .build()
        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(target.directoryProbeRequest(url))
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(false)
                }

                override fun onResponse(call: Call, response: Response) {
                    continuation.resume(response.use { it.code == 207 })
                }
            })
        }
    }

    suspend fun verifyAndSave(
        webDavUrl: String,
        username: String,
        password: String,
    ): Result<Unit> = runNasOperation {
        val url = directoryUrl(webDavUrl)
        val target = NasConfig(url.toString(), username.trim(), password, verified = true)
        httpClient.newCall(target.directoryProbeRequest(url)).execute().use { response ->
            check(response.code == 207) { "WebDAV 目录验证失败 (HTTP ${response.code})" }
        }
        context.backupDataStore.edit { prefs ->
            if (!target.matches(prefs)) prefs.remove(keyLastSync)
            prefs[keyUrl] = target.webDavUrl
            prefs[keyUser] = target.username
            prefs[keyPass] = target.password
            prefs[keyVerified] = true
        }
    }

    suspend fun uploadBackup(backup: NasBackup): Result<NasBackupOutcome> = runNasOperation {
        val target = config.first()
        check(target.isConfigured) { "请先验证并保存 WebDAV 目录" }
        check(backup.tools.isNotEmpty()) { "没有可备份的工具数据" }
        val toolNames = backup.tools.map { it.folderName }
        check(toolNames.toSet().size == toolNames.size) { "备份工具目录重名" }

        val appName = context.applicationInfo.loadLabel(context.packageManager).toString()
        val appDirectory = childDirectory(directoryUrl(target.webDavUrl), appName)
        val timestamp = backupTimestamp.format(backup.exportedAt.atZone(ZoneId.systemDefault()))
        val uploadId = UUID.randomUUID()
        val toolDirectories = backup.tools.associateWith { childDirectory(appDirectory, it.folderName) }
        val locks = mutableMapOf<HttpUrl, String>()
        val oldFiles = mutableMapOf<HttpUrl, Set<HttpUrl>>()
        val changes = mutableListOf<BackupFileChange>()
        val published = mutableListOf<BackupFileChange>()
        var inFlight: BackupFileChange? = null

        try {
            ensureCollection(target, appDirectory)
            for (directory in toolDirectories.values.sortedBy { it.toString() }) {
                currentCoroutineContext().ensureActive()
                ensureCollection(target, directory)
                locks[directory] = lockCollection(target, directory)
            }
            try {
                for ((tool, directory) in toolDirectories) {
                    currentCoroutineContext().ensureActive()
                    val token = locks.getValue(directory)
                    val existing = listBackupFiles(target, directory)
                        ?: error("无法读取 NAS 备份目录")
                    oldFiles[directory] = existing
                    val markdown = "# ${tool.folderName}备份\n\n备份时间：$timestamp\n\n${tool.markdown}"
                    val files = listOf(
                        Triple("json", "application/json", tool.json),
                        Triple("md", "text/markdown", markdown),
                    )
                    for ((extension, type, content) in files) {
                        val destination = directory.file("backup.$extension")
                        val previous = directory.file(".previous-$uploadId.$extension").takeIf { destination in existing }
                        val change = BackupFileChange(
                            directory.file(".upload-$uploadId.$extension"), destination, previous, token,
                        )
                        changes += change
                        putFile(target, change.temporary, type, content, token)
                        if (previous != null) transferFile(target, "COPY", destination, previous, token, overwrite = false)
                    }
                }
                // Keep the previous files on the server until every replacement has succeeded.
                for (change in changes) {
                    currentCoroutineContext().ensureActive()
                    inFlight = change
                    transferFile(
                        target, "MOVE", change.temporary, change.destination, change.token,
                        overwrite = change.previous != null,
                    )
                    published += change
                    inFlight = null
                }
            } catch (error: Exception) {
                withContext(NonCancellable) {
                    val uncertain = inFlight.takeIf { error is IOException }
                    val restored = restorePublished(target, published.asReversed(), uncertain)
                    if (restored) deleteTemporaryFiles(target, changes)
                    if (!restored && error !is CancellationException) {
                        throw IllegalStateException("备份失败，NAS 上可能保留了用于恢复的旧文件", error)
                    }
                }
                if (error is XmlPullParserException) throw IOException("无法读取 NAS 备份目录", error)
                throw error
            }

            val completedAt = System.currentTimeMillis()
            return@runNasOperation withContext(NonCancellable) {
                var cleanupComplete = deleteTemporaryFiles(target, changes)
                for ((directory, existing) in oldFiles) {
                    val obsolete = existing.filter { url ->
                        val name = url.pathSegments.last()
                        datedBackupFile.matches(name) || temporaryBackupFile.matches(name)
                    }
                    if (!deleteFiles(target, obsolete, locks.getValue(directory))) cleanupComplete = false
                }
                context.backupDataStore.edit { prefs ->
                    if (target.matches(prefs) && prefs[keyVerified] == true) {
                        prefs[keyLastSync] = maxOf(prefs[keyLastSync] ?: 0L, completedAt)
                    }
                }
                if (cleanupComplete) NasBackupOutcome.SAVED else NasBackupOutcome.SAVED_WITH_HISTORY
            }
        } finally {
            withContext(NonCancellable) {
                for ((directory, token) in locks) unlockCollection(target, directory, token)
            }
        }
    }

    private data class BackupFileChange(
        val temporary: HttpUrl,
        val destination: HttpUrl,
        val previous: HttpUrl?,
        val token: String,
    )

    private fun restorePublished(
        target: NasConfig,
        published: List<BackupFileChange>,
        uncertain: BackupFileChange?,
    ): Boolean {
        var restored = true
        for (change in listOfNotNull(uncertain) + published) {
            try {
                if (change.previous != null) {
                    transferFile(target, "COPY", change.previous, change.destination, change.token, overwrite = true)
                } else if (change != uncertain || stagingFileWasMoved(target, change.temporary)) {
                    if (!deleteFiles(target, listOf(change.destination), change.token)) restored = false
                }
            } catch (_: IOException) {
                restored = false
            } catch (_: IllegalStateException) {
                restored = false
            }
        }
        return restored
    }

    private fun stagingFileWasMoved(target: NasConfig, temporary: HttpUrl): Boolean {
        val request = target.request(temporary).head().build()
        httpClient.newCall(request).execute().use { response ->
            check(response.isSuccessful || response.code == 404) { "无法确认 NAS 临时文件状态" }
            return response.code == 404
        }
    }

    private fun deleteTemporaryFiles(target: NasConfig, changes: List<BackupFileChange>): Boolean {
        return changes.map { change ->
            deleteFiles(target, listOfNotNull(change.temporary, change.previous), change.token)
        }.all { it }
    }

    private fun HttpUrl.file(name: String): HttpUrl = newBuilder().addPathSegment(name).build()

    private fun listBackupFiles(target: NasConfig, directory: HttpUrl): Set<HttpUrl>? {
        val body = """<propfind xmlns="DAV:"><prop><resourcetype/></prop></propfind>"""
            .toRequestBody("application/xml; charset=utf-8".toMediaType())
        val request = target.request(directory).header("Depth", "1").method("PROPFIND", body).build()
        httpClient.newCall(request).execute().use { response ->
            if (response.code != 207) return null
            val stream = response.body?.byteStream() ?: return null
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(stream, null)
            return readBackupFiles(parser, directory)
        }
    }

    private fun readBackupFiles(parser: XmlPullParser, directory: HttpUrl): Set<HttpUrl> {
        val files = mutableSetOf<HttpUrl>()
        var href: String? = null
        var isFile = false
        var fileProperty = false
        var propertySucceeded = false
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.namespace != "DAV:") continue
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.depth to parser.name) {
                    2 to "response" -> {
                        href = null
                        isFile = false
                    }
                    3 to "href" -> href = parser.nextText()
                    3 to "propstat" -> {
                        fileProperty = false
                        propertySucceeded = false
                    }
                    4 to "status" -> propertySucceeded = parser.nextText().trim().split(' ').getOrNull(1) == "200"
                    5 to "resourcetype" -> fileProperty = parser.nextTag() == XmlPullParser.END_TAG
                }
                XmlPullParser.END_TAG -> when (parser.depth to parser.name) {
                    3 to "propstat" -> isFile = isFile || (fileProperty && propertySucceeded)
                    2 to "response" -> {
                        if (!isFile) continue
                        val url = href?.let { directory.resolve(it) } ?: continue
                        val name = url.pathSegments.last()
                        if ((name == "backup.json" || name == "backup.md" ||
                                datedBackupFile.matches(name) || temporaryBackupFile.matches(name)) &&
                            url.scheme == directory.scheme && url.host == directory.host && url.port == directory.port &&
                            url.pathSegments.dropLast(1) == directory.pathSegments.dropLast(1)
                        ) {
                            files += directory.newBuilder().addPathSegment(name).build()
                        }
                    }
                }
            }
        }
        return files
    }

    private fun childDirectory(parent: HttpUrl, name: String): HttpUrl {
        require(name.isNotBlank() && name != "." && name != ".." && name.none { it == '/' || it == '\\' }) {
            "备份文件夹名称无效"
        }
        return parent.newBuilder().addPathSegment(name).addPathSegment("").build()
    }

    private fun ensureCollection(target: NasConfig, directory: HttpUrl) {
        val create = target.request(directory).method("MKCOL", null).build()
        httpClient.newCall(create).execute().use { response ->
            if (response.code == 201) return
            check(response.code == 405) { "无法创建 NAS 备份目录 (HTTP ${response.code})" }
        }
        val list = target.request(directory).header("Depth", "0").method("PROPFIND", null).build()
        httpClient.newCall(list).execute().use { response ->
            check(response.code == 207) { "无法访问 NAS 备份目录 (HTTP ${response.code})" }
        }
    }

    private fun lockCollection(target: NasConfig, directory: HttpUrl): String {
        val body = """
            <lockinfo xmlns="DAV:">
                <lockscope><exclusive/></lockscope>
                <locktype><write/></locktype>
            </lockinfo>
        """.trimIndent().toRequestBody("application/xml; charset=utf-8".toMediaType())
        val request = target.request(directory)
            .header("Depth", "infinity")
            .header("Timeout", "Second-300")
            .method("LOCK", body)
            .build()
        httpClient.newCall(request).execute().use { response ->
            check(response.code != 423) { "该备份目录正在更新，请稍后重试" }
            check(response.isSuccessful) { "无法锁定 NAS 备份目录 (HTTP ${response.code})" }
            return checkNotNull(response.header("Lock-Token")) { "NAS 未返回备份锁定凭证" }
        }
    }

    private fun unlockCollection(target: NasConfig, directory: HttpUrl, token: String) {
        try {
            val request = target.request(directory)
                .header("Lock-Token", token)
                .method("UNLOCK", null)
                .build()
            httpClient.newCall(request).execute().close()
        } catch (_: IOException) {
            // The WebDAV server releases the lock when the lease expires.
        }
    }

    private fun putFile(target: NasConfig, url: HttpUrl, type: String, content: String, token: String) {
        val request = target.request(url)
            .header("If", "($token)")
            .header("If-None-Match", "*")
            .put(content.toRequestBody("$type; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(request).execute().use { response ->
            check(response.code in listOf(200, 201, 204)) { "WebDAV 写入失败 (HTTP ${response.code})" }
        }
    }

    private fun transferFile(
        target: NasConfig,
        method: String,
        source: HttpUrl,
        destination: HttpUrl,
        token: String,
        overwrite: Boolean,
    ) {
        val request = target.request(source)
            .header("Destination", destination.toString())
            .header("If", "<$source> ($token) <$destination> ($token)")
            .header("Overwrite", if (overwrite) "T" else "F")
            .apply { if (method == "COPY") header("Depth", "0") }
            .method(method, null)
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (response.code >= 500 || (method == "MOVE" && response.code == 404)) {
                throw IOException("WebDAV $method 失败 (HTTP ${response.code})")
            }
            check(response.code in listOf(201, 204)) { "无法保存 NAS 备份文件 (HTTP ${response.code})" }
        }
    }

    private fun deleteFiles(target: NasConfig, files: List<HttpUrl>, token: String): Boolean {
        return files.map { url ->
            try {
                val request = target.request(url).header("If", "($token)").delete().build()
                httpClient.newCall(request).execute().use { it.isSuccessful || it.code == 404 }
            } catch (_: IOException) {
                false
            }
        }.all { it }
    }

    private fun directoryUrl(raw: String): HttpUrl {
        val url = requireNotNull(raw.trim().toHttpUrlOrNull()) { "请输入完整的 http:// 或 https:// WebDAV 地址" }
        require(url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null) {
            "请输入 WebDAV 目录地址，账号和密码请单独填写"
        }
        return url.newBuilder().encodedPath(url.encodedPath.trimEnd('/') + "/").build()
    }

    private fun NasConfig.directoryProbeRequest(url: HttpUrl): Request = request(url)
        .header("Depth", "0")
        .method("PROPFIND", null)
        .build()

    private fun NasConfig.request(url: HttpUrl): Request.Builder =
        Request.Builder().url(url).apply {
            if (username.isNotBlank()) header("Authorization", Credentials.basic(username, password))
        }

    private fun NasConfig.matches(prefs: Preferences): Boolean =
        webDavUrl == prefs[keyUrl] && username == prefs[keyUser] && password == prefs[keyPass]

    private suspend fun <T> runNasOperation(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (error: IOException) {
            Result.failure(IOException("无法完成 WebDAV 请求，请检查网络和 NAS 设置", error))
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        }
    }

    suspend fun clearConfig() {
        context.backupDataStore.edit { it.clear() }
    }
}
