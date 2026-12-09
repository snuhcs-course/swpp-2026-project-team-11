import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Firebase (client/README.md, "Telemetry") only with the team project's app/google-services.json,
// which stays out of Git: without it the app builds as before and reports nothing.
if (file("google-services.json").isFile) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

// Per-developer settings live in the untracked client/local.properties.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.example.metchu"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.metchu"
        minSdk = 26
        targetSdk = 36
        // ONE Store takes a binary only with a higher versionCode than the last one uploaded.
        // 1 = the no-location build (2026-11-21), 2 = location kept on the phone.
        versionCode = 2
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Default to the team's mini PC. Developers can override this in local.properties.
        val baseUrl = localProperties.getProperty("metchu.baseUrl") ?: "https://theology-panning-custody.ngrok-free.dev/"
        buildConfigField("String", "BASE_URL", "\"$baseUrl\"")

        // A NAVER Cloud Platform Maps client ID (local.properties, else the environment, as on CI).
        // Without one the app draws no map: grey areas where the maps would be.
        val naverMapClientId = localProperties.getProperty("metchu.naverMapClientId")
            ?: System.getenv("METCHU_NAVER_MAP_CLIENT_ID").orEmpty()
        manifestPlaceholders["naverMapClientId"] = naverMapClientId
        buildConfigField("boolean", "HAS_NAVER_MAP_KEY", naverMapClientId.isNotBlank().toString())

        // The Kakao Developers app's native app key: an invite then goes as a KakaoTalk message whose
        // button opens this app on the room. Without one the share sheet sends the code alone.
        val kakaoNativeAppKey = localProperties.getProperty("metchu.kakaoNativeAppKey")
            ?: System.getenv("METCHU_KAKAO_NATIVE_APP_KEY").orEmpty()
        manifestPlaceholders["kakaoNativeAppKey"] = kakaoNativeAppKey
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoNativeAppKey\"")

        // The client ID of the team's web OAuth client (the server's METCHU_GOOGLE_CLIENT_ID).
        // Google addresses the sign-in token to it. Without one the app hides Google sign-in.
        val googleWebClientId = localProperties.getProperty("metchu.googleWebClientId").orEmpty()
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        buildConfigField("boolean", "HAS_GOOGLE_SIGN_IN", googleWebClientId.isNotBlank().toString())
    }

    // Telemetry (client/README.md, "Telemetry") is on in release builds. A debug build reports
    // nothing unless it is one for testers: metchu.telemetry=on in local.properties or
    // -Pmetchu.telemetry=on. So developers' runs and UI tests stay out of the beta's numbers.
    val debugTelemetry = (localProperties.getProperty("metchu.telemetry")
        ?: findProperty("metchu.telemetry")?.toString()) == "on"
    buildTypes {
        debug {
            buildConfigField("boolean", "TELEMETRY", debugTelemetry.toString())
            manifestPlaceholders["telemetry"] = debugTelemetry.toString()
        }
        release {
            buildConfigField("boolean", "TELEMETRY", "true")
            manifestPlaceholders["telemetry"] = "true"
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    // Fixtures and fakes used by both the JVM unit tests and the on-device UI tests.
    sourceSets {
        getByName("test") {
            java.srcDir("src/sharedTest/java")
            resources.srcDir("src/sharedTest/resources")
        }
        getByName("androidTest") {
            java.srcDir("src/sharedTest/java")
            // Java resources are not packaged into a test APK; assets are.
            assets.srcDir("src/sharedTest/resources")
        }
    }
    testOptions {
        // android.util.Log is a stub in JVM unit tests; let it return defaults.
        unitTests.isReturnDefaultValues = true
        animationsDisabled = true
    }
}

dependencies {

    // Telemetry: crashes and ANRs, feature use, response times (data/telemetry).
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.perf)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.runtime.livedata)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.naver.map.sdk)
    implementation(libs.kakao.share)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.11.0")

    // AndroidX Lifecycle
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.8.7")
    // Retrofit & Gson
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.11.0")
}
