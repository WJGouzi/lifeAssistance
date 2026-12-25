import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// 私有挑逗模式构建门控（默认关闭，仅本机私有配置文件启用；公开/外发 APK 绝不开启）
val flirtPropsFile = File(System.getProperty("user.home"), ".android/lifetools/flirt.properties")
val flirtProps = Properties().apply {
    if (flirtPropsFile.isFile) {
        flirtPropsFile.inputStream().use { load(it) }
    }
}
val flirtPrivateEnabled = flirtProps.getProperty("enabled")?.trim().equals("true", ignoreCase = true)
val flirtAllowedDeviceSha256 = flirtProps.getProperty("allowedAndroidIdSha256")?.trim().orEmpty()
    .lowercase()
    .replace("\"", "")

android {
    namespace = "com.lifeassistance.core.audio"
    compileSdk = 35

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        minSdk = 28
        buildConfigField("boolean", "FLIRT_PRIVATE_ENABLED", flirtPrivateEnabled.toString())
        buildConfigField("String", "FLIRT_ALLOWED_DEVICE_SHA256", "\"$flirtAllowedDeviceSha256\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.common)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
