import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
}

// Keystore de release compartit de les apps dev.lluissunol.* (fora del repositori).
// Skill: lluissunol-apk-signing.
val signingPropertiesFile =
  listOfNotNull(
      System.getenv("DEV_LLUISSUNOL_SIGNING_PROPERTIES")?.let { file(it) },
      file("${System.getProperty("user.home")}/.android-signing/dev.lluissunol/keystore.properties"),
    )
    .firstOrNull { it.exists() }
val signingProperties = Properties().apply {
  signingPropertiesFile?.inputStream()?.use { load(it) }
}

android {
  namespace = "dev.lluissunol.extratimers"
  // AGP 9.0.1 is tested up to compileSdk 36.1; API 37 (android-37.0) is not usable yet.
  compileSdk = 36
  defaultConfig {
    applicationId = "dev.lluissunol.extratimers"
    minSdk = 29
    targetSdk = 36
    versionCode = 2
    versionName = "2.0.0"
  }

  signingConfigs {
    create("release") {
      if (signingPropertiesFile != null) {
        storeFile = file(signingProperties.getProperty("storeFile"))
        storePassword = signingProperties.getProperty("storePassword")
        keyAlias = signingProperties.getProperty("keyAlias")
        keyPassword = signingProperties.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      signingConfig = signingConfigs.getByName("release")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

// Falla aviat si es demana una release sense el keystore compartit (debug segueix funcionant).
gradle.taskGraph.whenReady {
  val needsRelease = allTasks.any {
    val name = it.name.lowercase()
    (name.startsWith("assemble") || name.startsWith("package") || name.startsWith("bundle")) &&
      name.endsWith("release")
  }
  if (needsRelease && signingPropertiesFile == null) {
    throw GradleException(
      "Falta ~/.android-signing/dev.lluissunol/keystore.properties (o DEV_LLUISSUNOL_SIGNING_PROPERTIES)."
    )
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
