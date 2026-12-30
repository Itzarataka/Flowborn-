plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
}

fun oauthBuildValue(name: String, default: String = ""): String {
  val value = System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() } ?: default
  return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }
  ndkVersion = "27.3.13750724"

  defaultConfig {
    applicationId = "com.aistudio.flowborn.k9xmq"
    minSdk = 24
    targetSdk = 36
    versionCode = 12
    versionName = "1.2.0-beta-5"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // Public OAuth client identifiers (never secrets). They can also be entered
    // in-app when connecting an account if a build was not configured with them.
    buildConfigField("String", "MAL_CLIENT_ID", oauthBuildValue("MAL_CLIENT_ID", "d918f223b1f902dbbd9067d983bfac79"))
    buildConfigField("String", "ANILIST_CLIENT_ID", oauthBuildValue("ANILIST_CLIENT_ID", "59370"))
    buildConfigField(
      "String",
      "DISCORD_CLIENT_ID",
      oauthBuildValue("DISCORD_CLIENT_ID", "1579747890220498996"),
    )
    buildConfigField("String", "KITSU_CLIENT_ID", oauthBuildValue("KITSU_CLIENT_ID"))
    buildConfigField("String", "KITSU_CLIENT_SECRET", oauthBuildValue("KITSU_CLIENT_SECRET"))
  }

  // Keep the signing configurations available for local and CI builds.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/release-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Use the local debug signing key.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  externalNativeBuild {
    cmake {
      path = file("src/main/cpp/CMakeLists.txt")
      version = "3.31.5"
    }
  }
  buildFeatures {
    compose = true
    buildConfig = true
    prefab = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.browser)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation("com.discord:discord_partner_sdk:1.0@aar")
  // implementation(libs.converter.moshi)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.androidx.media3.exoplayer)
  // implementation(libs.androidx.media3.exoplayer.hls)
  // implementation(libs.androidx.media3.ui)
  // implementation(libs.androidx.media3.datasource.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
