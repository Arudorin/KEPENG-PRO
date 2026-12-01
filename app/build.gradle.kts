import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.kapt)
  alias(libs.plugins.google.services)
}

// The repository intentionally ships without google-services.json (it is
// gitignored). Warn instead of failing so local unit tests and debug builds
// still work; release builds provide their own Firebase config.
googleServices {
  missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN
}

android {
  namespace = "com.arudorin.kepengpro"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.arudorin.kepengpro"
    minSdk = 26
    targetSdk = 36
    versionCode = 2
    versionName = "2.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    create("release") {
      // Only use a release keystore when KEYSTORE_PATH is explicitly provided.
      // Never fall back to a keystore checked into the repository.
      System.getenv("KEYSTORE_PATH")?.takeIf { it.isNotBlank() }?.let { storeFile = file(it) }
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
      isMinifyEnabled = false
      isShrinkResources = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      isMinifyEnabled = false
      isShrinkResources = false
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
  }
  tasks.withType(org.jetbrains.kotlin.gradle.tasks.KotlinCompile::class.java).configureEach {
    kotlinOptions {
      jvmTarget = "1.8"
      freeCompilerArgs += "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api"
    }
  }
  buildFeatures {
    compose = true
    // ExampleInstrumentedTest compares BuildConfig.APPLICATION_ID to the
    // context package name, so the generated BuildConfig is required.
    buildConfig = true
  }
  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
  testOptions {
    unitTests {
      // Robolectric needs the merged resources/assets to resolve R.string etc.
      isIncludeAndroidResources = true
    }
  }
}

dependencies {
  // Core Android
  implementation(libs.androidx.activity)
  implementation(libs.androidx.appcompat)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.fragment.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.material3.window.size)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.paging.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  kapt(libs.androidx.room.compiler)
  implementation(libs.androidx.window)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.datastore)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)

  // Compose
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.text)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)

  // Datastore
  implementation(libs.androidx.datastore.preferences)

  // Lifecycle
  implementation(libs.androidx.lifecycle.runtime.compose)

  // Kotlin
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.play.services)
  implementation(libs.kotlinx.datetime)
  implementation(libs.kotlin.serialization)

  // Firebase
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.auth)
  implementation(libs.firebase.firestore)
  implementation(libs.google.play.services.auth)

  // MPAndroidChart
  implementation(libs.mpAndroidChart)

  // WorkManager
  implementation(libs.androidxWorkRuntimeKtx)

  // Testing
  testImplementation(libs.androidx.junit)
  testImplementation(libs.robolectric)
  // Robolectric needs the AndroidX test core artifact (ApplicationProvider) and
  // the Compose test harness on the unit-test classpath, not just androidTest.
  testImplementation("androidx.test:core-ktx:1.5.0")
  testImplementation(libs.androidx.compose.ui.test.junit4)
  // Merges the Compose test ComponentActivity into the debug manifest so
  // createComposeRule() can launch an activity under Robolectric.
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.test.espresso.core)
  androidTestImplementation(libs.androidx.test.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.compose.ui.test.manifest)
}

// kapt is configured in root build.gradle.kts
