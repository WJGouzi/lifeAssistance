package com.lifeassistance.feature.shouldercare

import android.annotation.SuppressLint
import android.content.Context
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import kotlin.math.abs

private const val ASSET_PREFIX = "/assets/shoulder-care/"
private val STAGE_BG = AndroidColor.parseColor("#090E1E")

/**
 * Allows horizontal 360-degree drag inside the 3D anatomy stage while yielding vertical swipes
 * back to the parent scrollable container.
 */
private class HorizontalOrbitWebView(context: Context) : WebView(context) {
    private var downX = 0f
    private var downY = 0f
    private var axisLocked: Char? = null

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                axisLocked = null
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(event.x - downX)
                val dy = abs(event.y - downY)
                if (axisLocked == null && (dx > 12f || dy > 12f)) {
                    axisLocked = if (dx >= dy) 'x' else 'y'
                }
                if (axisLocked == 'y') {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return false
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                axisLocked = null
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(event)
    }
}

data class ShoulderPoseCommand(
    val lessonId: String,
    val fraction: Float = 0f,
    val side: Int = 1,
    val phase: String = "move",
    val beat: Float = 0f,
    val angleMix: Float = 0f,
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ShoulderAnatomyWebView(
    pose: ShoulderPoseCommand,
    showShell: Boolean,
    workoutMode: Boolean,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageReady by remember { mutableStateOf(false) }
    val currentOnReady by rememberUpdatedState(onReady)

    LaunchedEffect(pageReady) {
        if (pageReady) currentOnReady()
    }

    LaunchedEffect(pose, pageReady) {
        if (!pageReady) return@LaunchedEffect
        val js = "window.shoulderViewer&&window.shoulderViewer.pose('${pose.lessonId}',${pose.fraction},${pose.side},'${pose.phase}',${pose.beat},${pose.angleMix});"
        webViewRef?.evaluateJavascript(js, null)
    }

    LaunchedEffect(showShell, pageReady) {
        if (!pageReady) return@LaunchedEffect
        webViewRef?.evaluateJavascript("window.shoulderViewer&&window.shoulderViewer.setShellVisible($showShell);", null)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                wv.stopLoading()
                wv.destroy()
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val host = WebViewAssetLoader.DEFAULT_DOMAIN
            val loader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
                .build()
            HorizontalOrbitWebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(STAGE_BG)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest,
                    ): WebResourceResponse? {
                        val uri: Uri = request.url
                        val allowed = uri.scheme == "https" &&
                            uri.host == host &&
                            uri.path?.startsWith(ASSET_PREFIX) == true
                        return if (allowed) {
                            loader.shouldInterceptRequest(uri)
                        } else {
                            WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", emptyMap(), ByteArrayInputStream(byteArrayOf()))
                        }
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        pageReady = true
                    }
                }
                val wFlag = if (workoutMode) "1" else "0"
                loadUrl("https://$host${ASSET_PREFIX}viewer.html?lesson=${pose.lessonId}&workout=$wFlag")
                webViewRef = this
            }
        },
    )
}
