package com.lifeassistance.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.lifeassistance.core.ui.BackNavigationHeader

private const val APP_INTRO = "内置 PC 肌训练、每日简报和肩颈保健，支持角色与工具管理、主题、隐私保护、定时提醒和数据备份。"

// Release runtime versions, plus the revision of the bundled Three.js script.
private val openSourceTechnologies = listOf(
    "Kotlin" to "2.1.0",
    "Jetpack Compose" to "1.7.6",
    "Material 3" to "1.3.1",
    "AndroidX Activity Compose" to "1.9.3",
    "AndroidX AppCompat" to "1.7.0",
    "AndroidX Biometric" to "1.1.0",
    "AndroidX Core KTX" to "1.15.0",
    "AndroidX DataStore" to "1.1.1",
    "AndroidX Lifecycle" to "2.8.7",
    "AndroidX Navigation Compose" to "2.8.5",
    "AndroidX WebKit" to "1.12.1",
    "AndroidX WorkManager" to "2.10.0",
    "Hilt" to "2.54",
    "Hilt Navigation Compose" to "1.2.0",
    "Kotlin Coroutines" to "1.9.0",
    "Kotlin Serialization" to "1.7.3",
    "Media3" to "1.5.1",
    "OkHttp" to "4.12.0",
    "Three.js" to "r179",
)

@Composable
internal fun AboutAppScreen(onBack: () -> Unit, onOpenSource: () -> Unit) {
    val context = LocalContext.current
    val version = remember(context) {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    val appIcon = remember(context) { context.applicationInfo.loadIcon(context.packageManager).toBitmap(192, 192).asImageBitmap() }
    AboutPage("关于生活助手", onBack) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(appIcon, contentDescription = null, modifier = Modifier.size(64.dp))
            Text("生活助手", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("版本 $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(APP_INTRO, modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Center)
        }
        SettingsNavigationCard(title = "开源技术", onClick = onOpenSource)
    }
}

@Composable
internal fun OpenSourceScreen(onBack: () -> Unit) {
    AboutPage("开源技术", onBack) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                openSourceTechnologies.forEachIndexed { index, (name, version) ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, modifier = Modifier.weight(1f))
                        Text(version, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0), containerColor = MaterialTheme.colorScheme.background) { _ ->
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackNavigationHeader(title, onBack)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content()
            }
        }
    }
}

@Composable
internal fun SettingsNavigationCard(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    leading: ImageVector? = null,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                Surface(Modifier.size(40.dp), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(leading, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
