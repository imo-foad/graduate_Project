plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

fun String.asBuildConfigString(): String {
    val escaped = replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
    return "\"$escaped\""
}

val supabaseUrl = providers.gradleProperty("SUPABASE_URL")
    .orElse(providers.environmentVariable("SUPABASE_URL"))
    .getOrElse("")

val supabaseAnonKey = providers.gradleProperty("SUPABASE_ANON_KEY")
    .orElse(providers.environmentVariable("SUPABASE_ANON_KEY"))
    .getOrElse("")

// Optional only: never synthesize an app callback URL. Keep blank until the exact
// redirect is approved in Supabase and an exact Android intent filter is configured.
val supabaseAuthRedirectUrl = providers.gradleProperty("SUPABASE_AUTH_REDIRECT_URL")
    .orElse(providers.environmentVariable("SUPABASE_AUTH_REDIRECT_URL"))
    .getOrElse("")

// Instrumentation normally targets Debug. CI can select Release to verify that
// BuildConfig.DEBUG actually removes development-only navigation destinations.
val androidTestBuildType = providers.gradleProperty("ANDROID_TEST_BUILD_TYPE")
    .orElse("debug")
    .get()
require(androidTestBuildType in setOf("debug", "release")) {
    "ANDROID_TEST_BUILD_TYPE must be either 'debug' or 'release'"
}

android {
    testBuildType = androidTestBuildType
    namespace = "com.alumniconnect.ai"

    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.alumniconnect.ai"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", supabaseUrl.asBuildConfigString())
        buildConfigField("String", "SUPABASE_ANON_KEY", supabaseAnonKey.asBuildConfigString())
        buildConfigField(
            "String",
            "SUPABASE_AUTH_REDIRECT_URL",
            supabaseAuthRedirectUrl.asBuildConfigString()
        )
    }

    buildTypes {
        getByName("release") {
            // A CI-only signing config is required to install the non-debuggable
            // Release APK for instrumentation. It is never used for distribution.
            if (androidTestBuildType == "release") {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // التطبيق بيغيّر اللغة وقت التشغيل، فلازم نمنع تقسيم الحزمة حسب اللغة،
    // وإلا موارد العربية ممكن ما تكونش موجودة على جهاز المستخدم.
    bundle {
        language {
            enableSplit = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    androidTestImplementation(platform(libs.compose.bom))

    implementation(libs.activity.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)

    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.navigation.testing)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showCauses = true
        showExceptions = true
        showStackTraces = true
    }
}
