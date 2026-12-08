package com.lifeassistance.feature.pctrainer.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream

enum class PelvicFloorPage(val fileName: String) {
    HOME("index.html"),
    TRAINING("pelvic-floor-training.html"),
    COMPENSATION("compensation.html"),
    BREATHING("breathing.html"),
    EARLY_DEMO("pelvic-floor-motion.html"),
}

private const val PELVIC_ASSET_PREFIX = "/assets/pelvic-floor/"
private val STAGE_BG_COLOR = AndroidColor.parseColor("#090E1E")

private class OrbitFriendlyWebView(
    context: Context,
    private val passThroughTouches: Boolean = false,
) : WebView(context) {
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (passThroughTouches) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(event)
    }
}

private fun pelvicFloorUrl(
    page: PelvicFloorPage,
    embed: Boolean,
    isMale: Boolean,
    mini: Boolean = false,
): String {
    val host = WebViewAssetLoader.DEFAULT_DOMAIN
    val base = "https://$host$PELVIC_ASSET_PREFIX${page.fileName}"
    if (!embed) return base
    val body = if (isMale) "male" else "female"
    val miniSuffix = if (mini) "&mini=1" else ""
    return "$base?embed=1$miniSuffix&body=$body"
}

/** Configures a dedicated WebView to serve the bundled offline 3D pelvic floor trainer. */
@SuppressLint("SetJavaScriptEnabled")
fun WebView.configurePelvicFloorWebView(
    onPageReady: () -> Unit = {},
) {
    val host = WebViewAssetLoader.DEFAULT_DOMAIN
    val loader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .build()

    setBackgroundColor(STAGE_BG_COLOR)
    isVerticalScrollBarEnabled = false
    isHorizontalScrollBarEnabled = false
    overScrollMode = View.OVER_SCROLL_NEVER

    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false

    fun isTrainerAsset(uri: Uri) =
        uri.scheme == "https" &&
            uri.host == host &&
            uri.path?.startsWith(PELVIC_ASSET_PREFIX) == true

    fun emptyResponse(code: Int, reason: String) = WebResourceResponse(
        "text/plain",
        "UTF-8",
        code,
        reason,
        emptyMap(),
        ByteArrayInputStream(byteArrayOf()),
    )

    fun openSourceLink(view: WebView, uri: Uri) {
        if (uri.scheme != "https" || uri.host == host) return
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            view.context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Keep the bundled viewer active when no external browser is available.
        }
    }

    webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(
            view: WebView,
            request: WebResourceRequest,
        ): WebResourceResponse {
            if (!isTrainerAsset(request.url)) return emptyResponse(403, "Forbidden")
            return loader.shouldInterceptRequest(request.url) ?: emptyResponse(404, "Not Found")
        }

        override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
        ): Boolean {
            if (isTrainerAsset(request.url)) return false
            if (request.isForMainFrame && request.hasGesture()) openSourceLink(view, request.url)
            return true
        }

        @Deprecated("For Android versions that use the String overload")
        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
            val uri = Uri.parse(url)
            if (isTrainerAsset(uri)) return false
            openSourceLink(view, uri)
            return true
        }

        override fun onPageFinished(view: WebView, url: String?) {
            super.onPageFinished(view, url)
            onPageReady()
        }
    }
}

@Composable
fun PelvicFloor3DWebView(
    page: PelvicFloorPage,
    isMale: Boolean,
    resetTrigger: Int,
    modifier: Modifier = Modifier,
    mini: Boolean = false,
    interactive: Boolean = true,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestIsMale by rememberUpdatedState(isMale)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadedPage by remember { mutableStateOf<PelvicFloorPage?>(null) }
    var appliedIsMale by remember { mutableStateOf(isMale) }
    var appliedResetTrigger by remember { mutableIntStateOf(resetTrigger) }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.destroy()
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            OrbitFriendlyWebView(context, passThroughTouches = !interactive).apply {
                if (!interactive) importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                configurePelvicFloorWebView(
                    onPageReady = {
                        val body = if (latestIsMale) "male" else "female"
                        evaluateJavascript("window.pelvicApp?.setBody('$body');", null)
                    },
                )
                loadUrl(pelvicFloorUrl(page = page, embed = true, isMale = isMale, mini = mini))
                loadedPage = page
                appliedIsMale = isMale
                webViewRef = this
            }
        },
        update = { webView ->
            if (loadedPage != page) {
                loadedPage = page
                appliedIsMale = isMale
                appliedResetTrigger = resetTrigger
                webView.loadUrl(pelvicFloorUrl(page = page, embed = true, isMale = isMale, mini = mini))
            } else {
                if (appliedIsMale != isMale) {
                    appliedIsMale = isMale
                    val body = if (isMale) "male" else "female"
                    webView.evaluateJavascript("window.pelvicApp?.setBody('$body');", null)
                }
                if (appliedResetTrigger != resetTrigger) {
                    appliedResetTrigger = resetTrigger
                    webView.evaluateJavascript("window.pelvicApp?.resetCamera();", null)
                }
            }
        },
    )
}
