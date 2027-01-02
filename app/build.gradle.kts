plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

// Values injected by CI (GitHub secrets / run metadata). All optional for local IDE sync.
fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }

val keystoreFile = env("FILUM_KEYSTORE_FILE")
val ciVersionCode = (env("FILUM_VERSION_CODE") ?: env("GITHUB_RUN_NUMBER"))?.toIntOrNull() ?: 1
val ciVersionName = env("FILUM_VERSION_NAME") ?: env("GITHUB_REF_NAME")
    ?.takeIf { env("GITHUB_REF_TYPE") == "tag" }
    ?.removePrefix("v")
    ?: "0.1.0-dev"

android {
    namespace = "pt.aguiarvieira.filum"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "pt.aguiarvieira.filum"
        minSdk = 31
        targetSdk = 37
        versionCode = ciVersionCode
        versionName = ciVersionName

        // Reddit API credentials are NOT baked into public builds (the repo and its APKs are
        // public): the user enters their own client ID / secret on first launch, stored encrypted
        // on device. Only the personal-build workflow sets these, from repository secrets, and
        // ships that APK in an encrypted zip. Empty means "ask on first launch".
        buildConfigField("String", "REDDIT_REDIRECT_URI", "\"pt.aguiarvieira.filum://oauth\"")
        buildConfigField("String", "DEFAULT_CLIENT_ID", "\"${env("FILUM_DEFAULT_CLIENT_ID").orEmpty()}\"")
        buildConfigField("String", "DEFAULT_CLIENT_SECRET", "\"${env("FILUM_DEFAULT_CLIENT_SECRET").orEmpty()}\"")
        manifestPlaceholders["redirectScheme"] = "pt.aguiarvieira.filum"
    }

    signingConfigs {
        create("release") {
            if (keystoreFile != null) {
                storeFile = file(keystoreFile)
                storePassword = env("FILUM_KEYSTORE_PASSWORD")
                keyAlias = env("FILUM_KEY_ALIAS")
                keyPassword = env("FILUM_KEY_PASSWORD") ?: env("FILUM_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (keystoreFile != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.maxHeapSize = "4g" }
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi",
            "androidx.compose.animation.ExperimentalSharedTransitionApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "androidx.media3.common.util.UnstableApi",
        )
    }
}

// CI's plain unit-test step skips the (slow) Roborazzi screenshot tests.
tasks.withType<Test>().configureEach {
    if (providers.gradleProperty("filum.skipScreenshots").isPresent) exclude("**/screenshots/**")
}

roborazzi {
    outputDir.set(file("screenshots"))
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.adaptive)
    implementation(libs.compose.material3.adaptive.layout)
    implementation(libs.compose.material3.adaptive.navigation)
    implementation(libs.compose.material3.adaptive.navigation3)
    implementation(libs.compose.material.icons.extended)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.coil.compose)
    implementation(libs.material.color.utilities)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.gif)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.paging.compose)
    implementation(libs.markdown.renderer.m3)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.ui.compose.material3)
    implementation(libs.telephoto.zoomable.image.coil3)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.androidx.paging.testing)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
}
