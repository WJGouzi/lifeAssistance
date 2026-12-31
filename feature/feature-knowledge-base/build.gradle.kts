import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val secretsFile = rootProject.file("secrets.properties")
val secrets = Properties().apply {
    if (secretsFile.isFile) {
        secretsFile.inputStream().use { load(it) }
    }
}

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

// Worktrees share the device credential unless a local value explicitly overrides it.
val kbToken = secrets.getProperty("KB_MOBILE_TOKEN")?.trim() ?: run {
    val shared = File(System.getProperty("user.home"), ".android/lifetools/knowledgebase.properties")
    val properties = Properties()
    if (shared.isFile) shared.inputStream().use { properties.load(it) }
    properties.getProperty("KB_MOBILE_TOKEN", "").trim()
}

if (!kbToken.matches(Regex("[A-Za-z0-9._~+/=-]{20,256}"))) {
    tasks.matching { it.name == "preReleaseBuild" }.configureEach {
        doFirst {
            throw GradleException(
                "知序缺少有效的 KB_MOBILE_TOKEN，请配置 secrets.properties 或 ~/.android/lifetools/knowledgebase.properties 后重新构建。",
            )
        }
    }
}

val kbDebugBaseUrl = secrets.getProperty("KB_DEBUG_BASE_URL", "https://kb.wjlhm.top").trim()
    .ifEmpty { "https://kb.wjlhm.top" }
val kbLanUrl = secrets.getProperty("KB_LAN_URL", "").trim()

android {
    namespace = "com.lifeassistance.feature.knowledgebase"
    compileSdk = 35

    defaultConfig {
        minSdk = 28
        buildConfigField("String", "KB_MOBILE_TOKEN", buildConfigString(kbToken))
        buildConfigField("String", "KB_LAN_URL", buildConfigString(kbLanUrl))
    }

    buildTypes {
        debug {
            buildConfigField("String", "KB_BASE_URL", buildConfigString(kbDebugBaseUrl))
        }
        release {
            buildConfigField("String", "KB_BASE_URL", buildConfigString("https://kb.wjlhm.top"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:core-tool-api"))
    implementation(project(":core:core-ui"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
}
