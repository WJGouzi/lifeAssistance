package com.lifeassistance.feature.knowledgebase

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeassistance.core.ui.theme.LifeAssistanceTheme
import com.lifeassistance.core.ui.theme.ThemeConfig
import com.lifeassistance.core.ui.theme.ThemeRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ShareToKnowledgeActivity : FragmentActivity() {

    @Inject
    lateinit var themeRepository: ThemeRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedPayload = parseIncomingShare(intent)
        if (sharedPayload == null) {
            Toast.makeText(this, "暂不支持该分享内容", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setContent {
            val themeConfig by themeRepository.themeConfig.collectAsStateWithLifecycle(
                initialValue = ThemeConfig(),
            )
            LifeAssistanceTheme(themeConfig = themeConfig) {
                val viewModel: KnowledgeBaseViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                var initialized by remember { mutableStateOf(false) }

                LaunchedEffect(uiState.loading, uiState.serviceOnline) {
                    if (!uiState.loading && uiState.serviceOnline && !initialized) {
                        initialized = true
                        when (sharedPayload) {
                            is SharedPayload.Url -> viewModel.openCaptureDialog(
                                source = "share",
                                mode = CaptureMode.URL,
                                initialUrl = sharedPayload.url,
                            )
                            is SharedPayload.Note -> viewModel.openCaptureDialog(
                                source = "share",
                                mode = CaptureMode.NOTE,
                                initialText = sharedPayload.text,
                            )
                            is SharedPayload.File -> viewModel.openCaptureDialog(
                                source = "share",
                                mode = CaptureMode.FILE,
                                initialFileName = sharedPayload.name,
                                initialFileMime = sharedPayload.mime,
                                initialFileBytes = sharedPayload.bytes,
                            )
                        }
                    }
                }

                LaunchedEffect(uiState.toastMessage) {
                    val msg = uiState.toastMessage
                    if (!msg.isNullOrBlank()) {
                        Toast.makeText(this@ShareToKnowledgeActivity, msg, Toast.LENGTH_SHORT).show()
                        viewModel.consumeToast()
                        if (uiState.captureDialog == null && uiState.categoryDialog == null) {
                            finish()
                        }
                    }
                }

                Box(Modifier.fillMaxSize()) {
                    val capture = uiState.captureDialog
                    val categoryDialog = uiState.categoryDialog
                    if (!uiState.loading && !uiState.serviceOnline) {
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { finish() },
                            title = {
                                androidx.compose.material3.Text(
                                    if (uiState.unauthorized) "设备令牌未配置或已失效" else "知序 Mac 服务当前不可用",
                                )
                            },
                            text = {
                                androidx.compose.material3.Text(
                                    uiState.statusMessage ?: "请确认 Mac 已开机并联网后再试。",
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = { viewModel.refreshAll() }) {
                                    androidx.compose.material3.Text("重新检测")
                                }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = { finish() }) {
                                    androidx.compose.material3.Text("关闭")
                                }
                            },
                        )
                    } else if (categoryDialog != null) {
                        CategoryEditorDialog(
                            state = categoryDialog,
                            onUpdate = viewModel::updateCategoryDialog,
                            onDismiss = viewModel::dismissCategoryDialog,
                            onSave = viewModel::saveCategory,
                        )
                    } else if (capture != null) {
                        KnowledgeCaptureDialog(
                            state = capture,
                            categories = uiState.categories,
                            onUpdate = viewModel::updateCaptureDialog,
                            onOpenNewCategory = { viewModel.openCategoryDialog(returnToCapture = true) },
                            onDismiss = {
                                viewModel.dismissCaptureDialog()
                                finish()
                            },
                            onSubmit = viewModel::submitCapture,
                        )
                    }
                }
            }
        }
    }

    private sealed interface SharedPayload {
        data class Url(val url: String) : SharedPayload
        data class Note(val text: String) : SharedPayload
        data class File(val name: String, val mime: String, val bytes: ByteArray) : SharedPayload
    }

    private fun parseIncomingShare(intent: Intent?): SharedPayload? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val sharedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (sharedUri != null) {
            val payload = readUriPayload(this, sharedUri) ?: return null
            return SharedPayload.File(payload.first, payload.second, payload.third)
        }
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isEmpty()) return null
        val url = ClipboardUrlExtractor.extractFirstHttpUrl(text)
        return if (url != null) SharedPayload.Url(url) else SharedPayload.Note(text)
    }
}
