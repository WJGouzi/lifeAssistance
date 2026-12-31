package com.lifeassistance.feature.dietguide

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 轻量真实成品菜图片加载与磁盘缓存（不引入额外三方图片库依赖）。
 */
@Singleton
class DietImageLoader @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val cacheDir = File(context.cacheDir, "diet_images").apply { mkdirs() }
    private val memoryCache = ConcurrentHashMap<String, Bitmap>()
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun loadBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        memoryCache[url]?.let { return@withContext it }

        val file = File(cacheDir, "${sha256(url)}.img")
        if (file.isFile && file.length() > 0L) {
            val cached = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            if (cached != null) {
                memoryCache[url] = cached
                return@withContext cached
            }
        }

        val request = Request.Builder().url(url).build()
        val bytes = runCatching {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.bytes()
            }
        }.getOrNull() ?: return@withContext null

        runCatching { file.writeBytes(bytes) }
        val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        if (bitmap != null) {
            memoryCache[url] = bitmap
        }
        bitmap
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
