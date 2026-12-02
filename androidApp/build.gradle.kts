import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

val appVersion: String by rootProject.extra
val appVersionCode = appVersion.split(".").fold(0) { acc, part -> acc * 100 + part.toInt() }

val keyStoreFile = rootProject.file("key.jks")
val keyConfFile = rootProject.file("keyconf.txt")

/** 从 keyconf.txt 的「密钥库密码：xxx」这类行里取值 */
fun keyConfValue(label: String): String? {
    if (!keyConfFile.isFile) return null
    return Regex("${Regex.escape(label)}\\s*[：:]\\s*(\\S+)")
        .find(keyConfFile.readText(Charsets.UTF_8))
        ?.groupValues
        ?.get(1)
}

// 优先环境变量 / signing.properties，否则直接用根目录的 key.jks + keyconf.txt
val signingPropsFile = rootProject.file("androidApp/signing.properties")
val signingProps = Properties()
if (signingPropsFile.isFile) {
    signingPropsFile.inputStream().use { signingProps.load(it) }
}
fun signingValue(name: String, envName: String): String? =
    System.getenv(envName)
        ?: signingProps.getProperty(name)
        ?: when (name) {
            "storeFile" -> if (keyStoreFile.isFile) "key.jks" else null
            "storePassword" -> keyConfValue("密钥库密码")
            "keyAlias" -> keyConfValue("密钥别名")
            "keyPassword" -> keyConfValue("密钥密码")
            else -> null
        }

val signingValues = mapOf(
    "storeFile" to signingValue("storeFile", "KEYSTORE_FILE"),
    "storePassword" to signingValue("storePassword", "KEYSTORE_PASSWORD"),
    "keyAlias" to signingValue("keyAlias", "KEY_ALIAS"),
    "keyPassword" to signingValue("keyPassword", "KEY_PASSWORD"),
)
if (signingValues.values.any { it == null }) {
    error("签名信息不完整：需要根目录 key.jks + keyconf.txt，或设置环境变量 / androidApp/signing.properties")
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(project(":oink"))
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.androidx.lifecycle.viewmodelCompose)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "zhiqiu.kongkim"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "zhiqiu.kongkim"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = appVersionCode
        versionName = appVersion
    }
    signingConfigs {
        create("appKey") {
            storeFile = rootProject.file(signingValues["storeFile"]!!)
            storePassword = signingValues["storePassword"]
            keyAlias = signingValues["keyAlias"]
            keyPassword = signingValues["keyPassword"]
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("appKey")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("appKey")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    sourceSets {
        getByName("main").assets.directories.add(rootProject.file("media").absolutePath)
    }
}
