import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.aboutlibraries)
    alias(libs.plugins.sentry.android.gradle)
}

val sentryAuthToken: String? =
    rootProject.file("sentry.properties").takeIf { it.exists() }?.let { file ->
        Properties().apply { file.inputStream().use { load(it) } }
            .getProperty("auth.token")
            ?.takeIf { it.isNotBlank() }
    } ?: System.getenv("SENTRY_AUTH_TOKEN")

sentry {
    org.set("655085")
    projectName.set("2978356")
    url.set("https://ap-sng-8-sourcemaps.betterstackdata.com")
    authToken.set(sentryAuthToken)

    ignoredBuildTypes.set(setOf("debug"))
    includeProguardMapping.set(true)
    autoUploadProguardMapping.set(sentryAuthToken != null)
    includeSourceContext.set(false)
    includeNativeSources.set(false)
    uploadNativeSymbols.set(false)

    autoInstallation.enabled.set(false)
    tracingInstrumentation.enabled.set(false)
    includeDependenciesReport.set(false)
    telemetry.set(false)
}

composeCompiler {
    if (providers.gradleProperty("composeReports").isPresent) {
        reportsDestination.set(layout.buildDirectory.dir("compose_reports"))
        metricsDestination.set(layout.buildDirectory.dir("compose_reports"))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.ui.text.ExperimentalTextApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}

android {
    namespace = "com.sameerasw.essentials"
    compileSdk = 37
    compileSdkMinor = 1

    androidResources {
        localeFilters +=
            listOf(
                "en",
                "ach",
                "af",
                "ar",
                "bn",
                "bn-rBD",
                "ca",
                "cs",
                "da",
                "de",
                "el",
                "es",
                "fi",
                "fil",
                "fil-rPH",
                "fr",
                "he",
                "hi",
                "hi-rIN",
                "hu",
                "id",
                "in",
                "in-rID",
                "it",
                "iw",
                "ja",
                "kk",
                "kk-rKZ",
                "ko",
                "ml",
                "ml-rIN",
                "ne",
                "ne-rNP",
                "nl",
                "no",
                "pl",
                "pt",
                "pt-rBR",
                "pt-rPT",
                "ro",
                "ru",
                "si",
                "sk",
                "sk-rSK",
                "sr",
                "sv",
                "ta",
                "ta-rIN",
                "tr",
                "uk",
                "vi",
                "zh",
                "zh-rCN",
                "zh-rTW",
            )
    }

    defaultConfig {
        applicationId = "com.sameerasw.essentials"
        minSdk = 26
        targetSdk = 37
        versionCode = 81
        versionName = "23.3-beta.1"

        val whatsNewCounter = 11
        buildConfigField("int", "WHATS_NEW_COUNTER", whatsNewCounter.toString())
        buildConfigField("int", "REQUIRED_WEAR_VERSION_CODE", "10")
        buildConfigField("boolean", "DEV_BUILD", "false")
        buildConfigField("boolean", "LINK_SHORTENER_ENABLED", "true")

        manifestPlaceholders["airsyncBridgePermission"] = "com.sameerasw.permission.ESSENTIALS_AIRSYNC_BRIDGE"
        manifestPlaceholders["externalControlPermissionGroup"] = "com.sameerasw.essentials.permission-group.EXTERNAL_CONTROL"
        manifestPlaceholders["externalControlPermission"] = "com.sameerasw.essentials.permission.EXTERNAL_CONTROL"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "island"
    productFlavors {
        create("full") {
            isDefault = true
            buildConfigField("boolean", "BUILT_IN_ISLAND", "true")
            buildConfigField("String", "UPDATE_ASSET", "\"app-release.apk\"")
        }

        // For the separate Island app
        create("lite") {
            buildConfigField("boolean", "BUILT_IN_ISLAND", "false")
            buildConfigField("String", "UPDATE_ASSET", "\"app-lite-release.apk\"")
        }
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "DEV_BUILD", "true")
        }

        create("sideBySide") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".debug"
            matchingFallbacks += listOf("debug")
            manifestPlaceholders["airsyncBridgePermission"] =
                "com.sameerasw.essentials.debug.permission.ESSENTIALS_AIRSYNC_BRIDGE"
            manifestPlaceholders["externalControlPermissionGroup"] =
                "com.sameerasw.essentials.debug.permission-group.EXTERNAL_CONTROL"
            manifestPlaceholders["externalControlPermission"] =
                "com.sameerasw.essentials.debug.permission.EXTERNAL_CONTROL"
        }

//        optimized dev build
//           debug {
//              isMinifyEnabled = true
//              isShrinkResources = true
//              isDebuggable = false
//              buildConfigField("boolean", "DEV_BUILD", "false")
//              proguardFiles(
//                  getDefaultProguardFile("proguard-android-optimize.txt"),
//                  "proguard-rules.pro"
//              )
//           }
//        end

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

androidComponents {
    // Installed versions update to the release asset with exactly this name
    onVariants(selector().withFlavor("island" to "full")) { variant ->
        variant.outputs.forEach { it.outputFileName.set("app-${variant.buildType}.apk") }
    }
}

tasks.register("testDebugUnitTest") {
    group = "verification"
    description = "Runs the unit tests of both flavors"
    dependsOn("testFullDebugUnitTest", "testLiteDebugUnitTest")
}

dependencies {
    compileOnly(project(":stub"))
    implementation(libs.aboutlibraries.core)
    implementation(libs.aboutlibraries.compose.m3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigationevent)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.material3.adaptive)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(platform(libs.androidx.compose.bom))

    // Android 12+ SplashScreen API with backward compatibility attributes
    implementation(libs.androidx.core.splashscreen)

    // Force latest Material3 1.5.0-alpha17 for new MaterialShapes
    implementation(libs.androidx.compose.material3.v150alpha24)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)

    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.genai.schema)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.foundation.layout)
    implementation(libs.androidx.foundation)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Shizuku
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation("com.github.d4rken-org.porter-api:shizuku-bridge:0.9.0")
    implementation(libs.androidx.car.app)

    // Hidden API Bypass
    implementation(libs.hiddenapibypass)
    implementation(libs.libsu.service)

    implementation(libs.androidx.palette)
    implementation(libs.material.kolor)

    // Reorderable library
    implementation(libs.reorderable)

    // Volume Long Press
    implementation(libs.kotlinx.coroutines.android)

    // Google Maps & Location
    implementation(libs.play.services.location)
    implementation(libs.play.services.wearable)
    implementation(libs.androidx.wear.remote.interactions)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.gson)
    implementation(project(":island-core"))
    implementation(project(":island-sdk"))
    implementation(project(":island-sdk-compose"))
    implementation(project(":island-bridge"))

    // Kotlin Reflect for dynamic sealed class serialization
    implementation(kotlin("reflect"))

    // SymSpell for word suggestions
    implementation(libs.symspellkt)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // Watermark dependencies
    implementation(libs.androidx.exifinterface)

    implementation(libs.sentry.android)
    implementation(libs.androidx.graphics.shapes)

    // AutoUpdater
    implementation(libs.autoupdater)

    // Media3 for Live Wallpaper & Online Help Media
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.ui)

    // Lottie for animations
    implementation(libs.lottie.compose)

    // ML Kit GenAI Prompt API & Structured Output Compiler
    implementation(libs.mlkit.genai.prompt)
    ksp(libs.mlkit.genai.schema.compiler)

    // AppFunctions API
    implementation(libs.androidx.appfunctions)
    ksp(libs.androidx.appfunctions.compiler)

    // QR Code Engine
    implementation(libs.zxing.core)
    implementation(libs.play.services.code.scanner)

    implementation(libs.play.services.base)
    implementation(libs.play.services.mlkit.subject.segmentation)
}
