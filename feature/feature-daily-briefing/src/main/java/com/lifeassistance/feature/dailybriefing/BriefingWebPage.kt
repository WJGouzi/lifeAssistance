package com.lifeassistance.feature.dailybriefing

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.JsPromptResult
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dagger.hilt.android.EntryPointAccessors
import java.time.LocalTime

internal class BriefingPageState(initialUrl: String? = null) {
    var url by mutableStateOf(initialUrl)
    var issue by mutableStateOf<BriefingIssue?>(null)
    var title by mutableStateOf<String?>(null)
    var progress by mutableIntStateOf(0)
    var failed by mutableStateOf(false)
    var showWebContent by mutableStateOf(false)
    var webView: WebView? = null

    var timeRequest by mutableStateOf<BriefingTimeRequest?>(null)
        private set
    private var timeResult: JsPromptResult? = null

    fun showTimePicker(request: BriefingTimeRequest, result: JsPromptResult) {
        finishTimePicker()
        timeRequest = request
        timeResult = result
    }

    fun finishTimePicker(time: LocalTime? = null) {
        val result = timeResult ?: return
        timeRequest = null
        timeResult = null
        if (time == null) result.cancel() else result.confirm(time.toString())
    }

    fun start(url: String) {
        finishTimePicker()
        issue = null
        this.url = url
        title = null
        progress = 0
        failed = false
    }

    fun fail(url: String) {
        if (isCurrentPage(url)) {
            finishTimePicker()
            issue = null
            failed = true
            progress = 100
            showWebContent = false
        }
    }

    fun isCurrentPage(url: String): Boolean = this.url?.substringBefore('#') == url.substringBefore('#')

    fun load(url: String) {
        start(url)
        webView?.loadUrl(url)
    }

    fun reload() {
        val url = url ?: return
        val view = webView ?: return
        if (view.url == url) {
            start(url)
            view.reload()
        } else {
            load(url)
        }
    }

    fun goBack(): Boolean {
        val view = webView ?: return false
        if (!view.canGoBack()) return false
        view.goBack()
        return true
    }
}

@Composable
internal fun BriefingWebPage(
    state: BriefingPageState,
    isMain: Boolean,
    allowNavigation: (String) -> Boolean,
    visible: Boolean = true,
    takePreparedView: (() -> WebView?)? = null,
    popup: Message? = null,
    openPopup: ((Message) -> Boolean)? = null,
    closePopup: (() -> Unit)? = null,
    openInBrowser: (() -> Unit)? = null,
) {
    var mountWebView by remember { mutableStateOf(!isMain) }
    if (!mountWebView) {
        LaunchedEffect(Unit) {
            // Give the native loading UI a frame before cold WebView initialization.
            withFrameNanos { }
            withFrameNanos { }
            mountWebView = true
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (mountWebView) {
            AndroidView(
                factory = { context ->
                    val view = takePreparedView?.invoke() ?: WebView(context)
                    view.layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    view.configureForBriefing(state, isMain, allowNavigation, openPopup, closePopup)
                    state.webView = view
                    val transport = popup?.obj as? WebView.WebViewTransport
                    if (transport != null) {
                        transport.webView = view
                        popup.sendToTarget()
                    } else {
                        state.url?.let(view::loadUrl)
                    }
                    view
                },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    view.visibility = if (visible && state.showWebContent) View.VISIBLE else View.INVISIBLE
                },
                onRelease = { view ->
                    state.finishTimePicker()
                    state.webView = null
                    view.stopLoading()
                    view.webChromeClient = null
                    view.webViewClient = WebViewClient()
                    view.destroy()
                },
            )
        }

        if (visible && state.failed) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (isMain) "暂时无法连接简报源站" else "暂时无法加载文章",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (isMain) "请检查网络连接，或稍后重试。" else "请检查网络连接，或尝试用浏览器打开。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = state::reload) { Text("重新加载") }
                if (openInBrowser != null) {
                    TextButton(onClick = openInBrowser) { Text("用浏览器打开") }
                }
            }
        } else if (visible) {
            if (!state.showWebContent) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    Text(
                        text = if (isMain) "正在加载简报…" else "正在加载文章…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val progressModifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp)
            if (state.progress in 1..99) {
                LinearProgressIndicator(progress = { state.progress / 100f }, modifier = progressModifier)
            } else if (state.showWebContent && state.progress == 0) {
                LinearProgressIndicator(modifier = progressModifier)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.configureForBriefing(
    state: BriefingPageState,
    isMain: Boolean,
    allowNavigation: (String) -> Boolean,
    openPopup: ((Message) -> Boolean)?,
    closePopup: (() -> Unit)?,
) {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportMultipleWindows(openPopup != null)
    }

    val scheduleScript by lazy {
        resources.openRawResource(R.raw.briefing_schedule).bufferedReader().use { it.readText() }
    }
    val issueScript by lazy {
        resources.openRawResource(R.raw.briefing_issue).bufferedReader().use { it.readText() }
    }

    fun onBriefingVisible(view: WebView, url: String) {
        if (!isMain || !isBriefingOrigin(url) || !state.isCurrentPage(url) || state.failed) return
        view.evaluateJavascript(scheduleScript, null)
        // 正文能读时即可确认版次，无须等下方图片全部下载完成。
        if (state.issue != null) return
        view.evaluateJavascript(issueScript) { key ->
            if (state.webView === view && state.isCurrentPage(url) && !state.failed &&
                state.isCurrentPage(view.url.orEmpty())
            ) {
                BriefingIssue.parse(key?.removeSurrounding("\""))?.let { state.issue = it }
            }
        }
    }

    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            return request.isForMainFrame && !allowNavigation(request.url.toString())
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            if (url == "about:blank") return
            // Some navigations (such as POST) bypass shouldOverrideUrlLoading.
            if (!allowNavigation(url)) {
                view.stopLoading()
                return
            }
            state.start(url)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            if (webUri(url) != null) state.url = url
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) state.fail(request.url.toString())
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
            if (request.isForMainFrame) state.fail(request.url.toString())
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()
            state.fail(error.url)
        }

        override fun onPageCommitVisible(view: WebView, url: String) {
            onBriefingVisible(view, url)
            if (state.isCurrentPage(url) && !state.failed) state.showWebContent = true
        }

        override fun onPageFinished(view: WebView, url: String) {
            onBriefingVisible(view, url)
            if (state.isCurrentPage(url) && !state.failed) {
                state.title = view.title?.takeIf { it.isNotBlank() }
                state.progress = 100
                state.showWebContent = true
            }
        }
    }

    webChromeClient = object : WebChromeClient() {
        // 通过 WebView 自带的同步输入回调返回时分，不向网页暴露通用原生接口。
        override fun onJsPrompt(
            view: WebView,
            url: String,
            message: String,
            defaultValue: String?,
            result: JsPromptResult,
        ): Boolean {
            if (!isMain || !isBriefingOrigin(url) || !isBriefingOrigin(view.url.orEmpty()) ||
                state.failed || !view.isShown
            ) return false
            if (message == "briefing:settingsSaved") {
                EntryPointAccessors.fromApplication(view.context.applicationContext, BriefingWorkEntry::class.java)
                    .coordinator().refresh()
                result.confirm("")
                return true
            }
            val request = briefingTimeRequest(message, defaultValue) ?: return false
            state.showTimePicker(request, result)
            return true
        }

        override fun onProgressChanged(view: WebView, newProgress: Int) {
            if (!state.failed) state.progress = newProgress
        }

        override fun onReceivedTitle(view: WebView, title: String) {
            if (view.url == state.url && !state.failed) state.title = title.takeIf { it.isNotBlank() }
        }

        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            return isUserGesture && openPopup?.invoke(resultMsg) == true
        }

        override fun onCloseWindow(window: WebView) {
            closePopup?.invoke()
        }
    }
}
