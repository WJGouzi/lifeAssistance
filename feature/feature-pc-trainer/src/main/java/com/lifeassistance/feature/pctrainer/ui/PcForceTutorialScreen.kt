package com.lifeassistance.feature.pctrainer.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.VibrationEffect
import android.os.Vibrator
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.VoiceCue
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.audio.VoicePreviewPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class PcForceTutorialViewModel @Inject constructor(
    voicePackRepository: VoicePackRepository,
    val voicePlayer: VoicePreviewPlayer,
) : ViewModel() {
    val selectedVoiceId = voicePackRepository.selectedVoiceId.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = "yujie_v1",
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PcForceTutorialScreen(
    onBack: () -> Unit,
    viewModel: PcForceTutorialViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val voiceId by viewModel.selectedVoiceId.collectAsStateWithLifecycle()

    var selectedGender by remember { mutableStateOf("male") } // "male" | "female"
    var selectedTab by remember { mutableIntStateOf(0) }
    var trialRunning by remember { mutableStateOf(false) }
    var trialSecondsLeft by remember { mutableIntStateOf(5) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.voicePlayer.stop()
            webViewRef?.destroy()
        }
    }

    LaunchedEffect(selectedGender, selectedTab, trialRunning, pageLoaded) {
        if (pageLoaded) {
            webViewRef?.evaluateJavascript(
                "window.setAnatomyState('$selectedGender', $selectedTab, $trialRunning);",
                null,
            )
        }
    }

    LaunchedEffect(trialRunning) {
        if (trialRunning) {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.vibrate(VibrationEffect.createOneShot(45, 220))
            viewModel.voicePlayer.playCue(VoiceCue.CONTRACT, voiceId)
            for (sec in 5 downTo 1) {
                trialSecondsLeft = sec
                delay(1000L)
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(80, 90))
            viewModel.voicePlayer.playCue(VoiceCue.RELAX, voiceId)
            trialRunning = false
            trialSecondsLeft = 5
        }
    }

    val tabHeaders = listOf("1. 找准发力感", "2. 防代偿自检", "3. 呼吸配合")
    val primary = MaterialTheme.colorScheme.primary
    val accentCyan = Color(0xFF38BDF8)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Top bar + Male / Female switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onBack),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "返回",
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        Text(
                            text = "3D 发力解剖指南",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    // Male / Female Segmented Switcher
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            listOf("male" to "♂ 男生", "female" to "♀ 女生").forEach { (key, label) ->
                                val active = selectedGender == key
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) primary else Color.Transparent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { selectedGender = key },
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // 3 compact pill tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabHeaders.forEachIndexed { idx, label ->
                        val selected = idx == selectedTab
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedTab = idx },
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                // Real Three.js 3D WebGL Anatomical Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (selectedGender == "male") {
                                    "Three.js 3D 解剖 · 男生盆底模型"
                                } else {
                                    "Three.js 3D 解剖 · 女生盆底模型"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentCyan,
                            )
                            Text(
                                text = "双指/单指可拖动旋转",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(275.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0B111A)),
                        ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        setBackgroundColor(AndroidColor.parseColor("#0B111A"))
                                        settings.javaScriptEnabled = true
                                        settings.allowFileAccess = true
                                        settings.allowFileAccessFromFileURLs = true
                                        settings.domStorageEnabled = true
                                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                        webViewClient = object : WebViewClient() {
                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                pageLoaded = true
                                                view?.evaluateJavascript(
                                                    "window.setAnatomyState('$selectedGender', $selectedTab, $trialRunning);",
                                                    null,
                                                )
                                            }
                                        }
                                        loadUrl("file:///android_asset/anatomy3d/pelvic_3d.html")
                                        webViewRef = this
                                    }
                                },
                            )
                        }
                    }
                }

                // Physiological cue card adapted to Male vs Female!
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = when (selectedTab) {
                                0 -> if (selectedGender == "male") "💡 男生最直白的发力感觉" else "💡 女生最直白的发力感觉"
                                1 -> "💡 3 秒防代偿自检法"
                                else -> "💡 呼吸与盆底联动口诀"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val bodyText = when (selectedTab) {
                            0 -> if (selectedGender == "male") {
                                "1. 想象小便到一半突然强行憋住、切断尿流的那股劲。\n2. 发力瞬间阴茎根部微向内抽动、睾丸微微上提、肛门同步收紧。"
                            } else {
                                "1. 想象排尿中途轻轻截断尿流、同时向上吸住一颗小蓝莓的感觉。\n2. 发力瞬间阴道口与肛门向内向上轻微收拢，托起盆腔核心。"
                            }

                            1 -> "1. 一手轻放小腹，一手轻触臀部：发力时两处必须保持完全松软。\n2. 大腿内侧不要夹紧，若觉得憋气或发硬说明借力过猛，降至 5 成力。"
                            else -> "1. 呼气发力：嘴唇微张缓慢吐气，3D 横膈膜上升，同步把 PC 肌向上提拉。\n2. 吸气放松：鼻子深吸气，横膈膜与盆底同步下沉彻底放松。"
                        }
                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 22.sp,
                        )
                    }
                }
            }

            Button(
                onClick = { if (!trialRunning) trialRunning = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .height(50.dp),
            ) {
                Text(
                    text = if (trialRunning) {
                        "▲ 保持夹紧 · 还剩 ${trialSecondsLeft} 秒"
                    } else {
                        "🖐 跟着 3D 动画试练 1 次 (5秒)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
