package com.lifeassistance.feature.dailybriefing

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.os.Message
import android.os.MessageQueue
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.lifeassistance.core.ui.WheelTimePickerSheet

private class ArticlePage(url: String? = null, val popup: Message? = null) {
    val state = BriefingPageState(url)
    var awaitingPopupTarget = popup != null
}

private class ArticleWebViewSlot {
    var prepared: WebView? = null

    fun take(): WebView? = prepared.also { prepared = null }
}

@Composable
internal fun DailyBriefingScreen(
    onExit: () -> Unit,
    onViewed: suspend (BriefingIssue) -> Unit,
    initialUrl: String = latestBriefingUrl,
) {
    val context = LocalContext.current
    val main = remember { BriefingPageState(initialUrl) }
    val articleWebView = remember(context) { ArticleWebViewSlot() }
    var article by remember { mutableStateOf<ArticlePage?>(null) }

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val displayed = main.issue
    if (displayed != null && main.showWebContent && !main.failed && article == null &&
        lifecycleState == Lifecycle.State.RESUMED
    ) {
        LaunchedEffect(displayed) { onViewed(displayed) }
    }

    DisposableEffect(articleWebView) {
        onDispose { articleWebView.take()?.destroy() }
    }
    if (article == null && main.showWebContent) {
        DisposableEffect(articleWebView) {
            // Prepare one empty WebView while the reader is on the briefing page.
            val queue = Looper.myQueue()
            val prepareView = MessageQueue.IdleHandler {
                if (article == null && articleWebView.prepared == null) {
                    articleWebView.prepared = WebView(context)
                }
                false
            }
            queue.addIdleHandler(prepareView)
            onDispose { queue.removeIdleHandler(prepareView) }
        }
    }

    BackHandler {
        val current = article
        if (current != null) {
            if (!current.state.goBack()) article = null
        } else if (!main.goBack()) {
            onExit()
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            val current = article
            if (current != null) {
                ArticleTopBar(current.state, onClose = { article = null })
            }

            Box(Modifier.weight(1f)) {
                BriefingWebPage(
                    state = main,
                    isMain = true,
                    visible = current == null,
                    allowNavigation = { url ->
                        when (briefingNavigation(url)) {
                            BriefingNavigation.MAIN -> true
                            BriefingNavigation.ARTICLE -> {
                                if (article == null) article = ArticlePage(url)
                                false
                            }
                            BriefingNavigation.BLOCK -> false
                        }
                    },
                    openPopup = { message ->
                        if (article == null) {
                            article = ArticlePage(popup = message)
                            true
                        } else {
                            false
                        }
                    },
                )

                if (current != null) key(current) {
                    BriefingWebPage(
                        state = current.state,
                        isMain = false,
                        takePreparedView = articleWebView::take,
                        popup = current.popup,
                        allowNavigation = { url ->
                            if (current.awaitingPopupTarget) {
                                // Keep archive links in the briefing history even if opened in a new window.
                                when (briefingNavigation(url, opensNewWindow = true)) {
                                    BriefingNavigation.MAIN -> {
                                        if (article === current) {
                                            article = null
                                            main.load(url)
                                        }
                                        false
                                    }
                                    BriefingNavigation.ARTICLE -> {
                                        current.awaitingPopupTarget = false
                                        current.state.start(url)
                                        true
                                    }
                                    BriefingNavigation.BLOCK -> {
                                        if (url != "about:blank" && article === current) article = null
                                        url == "about:blank"
                                    }
                                }
                            } else {
                                webUri(url) != null
                            }
                        },
                        closePopup = { if (article === current) article = null },
                        openInBrowser = { current.state.url?.let { openInBrowser(context, it) } },
                    )
                }
            }
        }
        main.timeRequest?.let { request ->
            WheelTimePickerSheet(
                initialTime = request.initialTime,
                title = request.edition.label,
                editTitle = false,
                onClose = main::finishTimePicker,
                onConfirm = { _, time -> request.edition.validationError(time) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArticleTopBar(state: BriefingPageState, onClose: () -> Unit) {
    val context = LocalContext.current
    val url = state.url
    val host = url?.let(::webUri)?.host
    TopAppBar(
        title = {
            Column {
                Text(
                    text = state.title?.takeUnless { state.failed } ?: host ?: "文章阅读",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (host != null && state.title != null && !state.failed) {
                    Text(
                        text = host,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "关闭文章页")
            }
        },
        actions = {
            IconButton(enabled = url != null, onClick = { url?.let { copyLink(context, it) } }) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "复制链接")
            }
            IconButton(enabled = url != null, onClick = { url?.let { openInBrowser(context, it) } }) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "用浏览器打开")
            }
        },
        windowInsets = WindowInsets(0),
    )
}

private fun copyLink(context: Context, url: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("文章链接", url))
    if (Build.VERSION.SDK_INT < 33) {
        Toast.makeText(context, "已复制链接", Toast.LENGTH_SHORT).show()
    }
}

private fun openInBrowser(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "未找到可打开链接的浏览器", Toast.LENGTH_SHORT).show()
    }
}
