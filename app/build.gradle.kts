import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Supabase 的地址与 anon key 只放 local.properties（不进版本库），代码里通过 BuildConfig 读。
// 留空时 App 的多设备同步整块灰掉，行为与纯本地版完全一致。
// 出「纯本地公开版」时加 -PnoSync=true：不带任何云端配置，发给别人也不会用掉你的 Supabase 额度。
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val noSync: Boolean = (findProperty("noSync") as String?)?.toBoolean() == true
val supabaseUrl: String = if (noSync) "" else localProps.getProperty("SUPABASE_URL")?.trim().orEmpty()
val supabaseKey: String = if (noSync) "" else localProps.getProperty("SUPABASE_ANON_KEY")?.trim().orEmpty()

// 正式签名：keystore 放工程外（用户目录），密码只存在本机的 local.properties 里，不进版本库
val storeFilePath: String = localProps.getProperty("JINGJIE_STORE_FILE")?.trim().orEmpty()
val storePass: String = localProps.getProperty("JINGJIE_STORE_PASSWORD")?.trim().orEmpty()
val keyAliasName: String = localProps.getProperty("JINGJIE_KEY_ALIAS")?.trim().orEmpty()
val keyPass: String = localProps.getProperty("JINGJIE_KEY_PASSWORD")?.trim().orEmpty()
val hasReleaseKey: Boolean = storeFilePath.isNotEmpty() && rootProject.file(storeFilePath).exists() && storePass.isNotEmpty()

android {
    namespace = "com.yinzijun.focusguard"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.yinzijun.focusguard"
        minSdk = 33
        targetSdk = 36
        versionCode = 5
        versionName = "0.7.1"

        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseKey\"")
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(storeFilePath)
                storePassword = storePass
                keyAlias = keyAliasName
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseKey) signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-process:2.11.1")

    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}