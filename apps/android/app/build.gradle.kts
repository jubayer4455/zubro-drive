plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val zubroVersionCode: Int = (project.findProperty("zubroVersionCode") as? String)?.toIntOrNull() ?: 1
val zubroVersionName: String = (project.findProperty("zubroVersionName") as? String)?.takeIf { it.isNotBlank() } ?: "1.0.0"
val zubroTgApiId: Int = (System.getenv("ZUBRO_TG_API_ID") ?: project.findProperty("ZUBRO_TG_API_ID") as? String ?: "0").toIntOrNull() ?: 0
val zubroTgApiHash: String = (System.getenv("ZUBRO_TG_API_HASH") ?: project.findProperty("ZUBRO_TG_API_HASH") as? String ?: "")

android {
  namespace = "com.zubro.drive"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.zubro.drive"
    minSdk = 26
    targetSdk = 36
    versionCode = zubroVersionCode
    versionName = zubroVersionName

    buildConfigField("int", "DEFAULT_TG_API_ID", "$zubroTgApiId")
    buildConfigField("String", "DEFAULT_TG_API_HASH", "\"${zubroTgApiHash.replace("\"", "")}\"")
  }

  splits {
    abi {
      isEnable = true
      reset()
      include("arm64-v8a", "armeabi-v7a")
      isUniversalApk = true
    }
  }

  signingConfigs {
    val storeFileProp = project.findProperty("zubroStoreFile") as? String
    if (!storeFileProp.isNullOrBlank()) {
      create("release") {
        storeFile = file(storeFileProp)
        storePassword = (project.findProperty("zubroStorePassword") as? String) ?: ""
        keyAlias = (project.findProperty("zubroKeyAlias") as? String) ?: "zubrodrive"
        keyPassword = (project.findProperty("zubroKeyPassword") as? String) ?: ""
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      val releaseSigning = signingConfigs.findByName("release")
      if (releaseSigning != null) {
        signingConfig = releaseSigning
      }
    }
    debug {
      isMinifyEnabled = false
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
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

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.process)
  implementation(libs.androidx.activity.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  debugImplementation(libs.androidx.compose.ui.tooling)

  implementation(libs.androidx.biometric)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.ui)
  implementation(libs.coil.compose)
  implementation(libs.mlkit.text.recognition)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.tdlib.core)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
