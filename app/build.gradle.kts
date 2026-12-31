import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val externalSigningFile = providers.environmentVariable("LIFETOOLS_SIGNING_PROPERTIES")
    .map { path ->
        rootProject.file(path).also { file ->
            require(file.isFile) { "LIFETOOLS_SIGNING_PROPERTIES must point to a signing properties file." }
        }
    }
val releaseSigningFile = externalSigningFile.orElse(rootProject.file("signing.properties")).get()

// 仅在本机私有 ~/.android/lifetools/flirt.properties 明确 enabled=true 时，才将已生成的 *_flirt_v6 音频打入 APK assets；
// 外发 APK（未开启时）目录保持为空，确保零挑逗音频泄漏。
val flirtPropsFile = File(System.getProperty("user.home"), ".android/lifetools/flirt.properties")
val flirtPrivateEnabled = flirtPropsFile.isFile && Properties().apply {
    flirtPropsFile.inputStream().use { load(it) }
}.getProperty("enabled")?.trim().equals("true", ignoreCase = true)
val privateFlirtAssetsDir = layout.buildDirectory.dir("generated/privateFlirtAssets").get().asFile
val syncPrivateFlirtAssets = tasks.register("syncPrivateFlirtAssets") {
    doLast {
        val targetVoiceDir = File(privateFlirtAssetsDir, "voice_packs")
        if (targetVoiceDir.exists()) targetVoiceDir.deleteRecursively()
        if (flirtPrivateEnabled) {
            val sourcePacksDir = rootProject.file("assets-src/voice-packs/packs")
            sourcePacksDir.listFiles()
                ?.filter { it.isDirectory && it.name.endsWith("_flirt_v6") && File(it, "preview.mp3").isFile }
                ?.forEach { packDir ->
                    val dest = File(targetVoiceDir, packDir.name)
                    dest.mkdirs()
                    packDir.listFiles()?.filter { it.extension == "mp3" }?.forEach { mp3 ->
                        mp3.copyTo(File(dest, mp3.name), overwrite = true)
                    }
                }
        }
    }
}
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Assets") }.configureEach {
    dependsOn(syncPrivateFlirtAssets)
}

android {
    namespace = "com.lifeassistance.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.wj.personalAssistance"
        minSdk = 28
        targetSdk = 35
        versionCode = 11
        versionName = "1.2.3.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseSigning = releaseSigningFile.takeIf { it.isFile }?.let { file ->
        val properties = Properties().apply { file.inputStream().use { load(it) } }
        fun required(name: String): String =
            requireNotNull(properties.getProperty(name)?.takeIf { it.isNotBlank() }) {
                "Release signing properties must define $name."
            }

        signingConfigs.create("production") {
            storeFile = file.parentFile.resolve(required("storeFile"))
            storeType = properties.getProperty("storeType", "PKCS12")
            storePassword = required("storePassword")
            keyAlias = required("keyAlias")
            keyPassword = properties.getProperty("keyPassword", storePassword)
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            signingConfig = releaseSigning
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
    }

    sourceSets {
        getByName("main").assets.srcDir(privateFlirtAssetsDir)
    }
}

dependencies {
    implementation(project(":core:core-tool-api"))
    implementation(project(":core:core-ui"))
    implementation(project(":core:core-audio"))
    implementation(project(":core:core-notify"))
    implementation(project(":core:core-security"))
    implementation(project(":core:core-backup"))
    implementation(project(":feature:feature-pc-trainer"))
    implementation(project(":feature:feature-daily-briefing"))
    implementation(project(":feature:feature-shoulder-care"))
    implementation(project(":feature:feature-knowledge-base"))
    implementation(project(":feature:feature-diet-guide"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.compose.ui.tooling)
}

// 直接调用 assembleRelease 也必须经过与打包脚本相同的归集校验。
val checkReleaseScope by tasks.registering(Exec::class) {
    workingDir(rootProject.projectDir)
    commandLine("python3", "scripts/交付检查.py", "构建前检查")
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn(checkReleaseScope)
}

val checkDebugBaseline by tasks.registering(Exec::class) {
    workingDir(rootProject.projectDir)
    commandLine("python3", "scripts/交付检查.py", "基线")
}
tasks.matching { it.name == "preDebugBuild" }.configureEach {
    dependsOn(checkDebugBaseline)
}
