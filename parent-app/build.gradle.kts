import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// 비밀값은 저장소에 넣지 않습니다. CI 에서는 GitHub Secrets 가 환경변수로, 내 컴퓨터에서는 local.properties 로 들어옵니다.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun secret(name: String): String = System.getenv(name) ?: localProps.getProperty(name) ?: ""

val appVersion = providers.gradleProperty("appVersion").get()
val appVersionCode = appVersion.split(".").map { it.toIntOrNull() ?: 0 }
    .let { (it + listOf(0, 0, 0)).take(3) }.let { (a, b, c) -> a * 10000 + b * 100 + c }.coerceAtLeast(1)

android {
    namespace = "kr.sunb.anbu.parent"
    compileSdk = 36

    defaultConfig {
        applicationId = "kr.sunb.anbu.parent"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion
        buildConfigField("String", "SUPABASE_URL", "\"${secret("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${secret("SUPABASE_ANON_KEY")}\"")
        buildConfigField("String", "GITHUB_REPO", "\"${providers.gradleProperty("githubRepo").get()}\"")
        buildConfigField("String", "APK_ASSET", "\"anbu-parent.apk\"")
    }

    signingConfigs {
        create("release") {
            val ks = secret("ANBU_KEYSTORE_PATH")
            if (ks.isNotBlank()) {
                storeFile = file(ks)
                storePassword = secret("ANBU_KEYSTORE_PASSWORD")
                keyAlias = secret("ANBU_KEY_ALIAS")
                keyPassword = secret("ANBU_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (secret("ANBU_KEYSTORE_PATH").isNotBlank()) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions { optIn.add("kotlin.time.ExperimentalTime") }
}

dependencies {
    implementation(project(":android-common"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.play.services)
}
