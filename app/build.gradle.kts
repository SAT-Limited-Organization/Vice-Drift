import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.zip.ZipFile

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.vicedrift.xkrpmz"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "1.2"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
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
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

val natives by configurations.creating

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.play.services.games.v2)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.androidx.fragment.ktx)
  implementation(libs.gdx.core)
  implementation(libs.gdx.backend.android)
  implementation(libs.gdx.box2d)
  val gdxVer = libs.versions.gdx.get()
  natives("com.badlogicgames.gdx:gdx-platform:$gdxVer:natives-arm64-v8a")
  natives("com.badlogicgames.gdx:gdx-platform:$gdxVer:natives-armeabi-v7a")
  natives("com.badlogicgames.gdx:gdx-platform:$gdxVer:natives-x86")
  natives("com.badlogicgames.gdx:gdx-platform:$gdxVer:natives-x86_64")
  natives("com.badlogicgames.gdx:gdx-box2d-platform:$gdxVer:natives-arm64-v8a")
  natives("com.badlogicgames.gdx:gdx-box2d-platform:$gdxVer:natives-armeabi-v7a")
  natives("com.badlogicgames.gdx:gdx-box2d-platform:$gdxVer:natives-x86")
  natives("com.badlogicgames.gdx:gdx-box2d-platform:$gdxVer:natives-x86_64")
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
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
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

abstract class CopyNativesTask : DefaultTask() {
  @get:InputFiles abstract val nativeJars: ConfigurableFileCollection
  @get:OutputDirectory abstract val outputDir: DirectoryProperty

  @TaskAction
  fun extract() {
    val abis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
    val outRoot = outputDir.get().asFile
    abis.forEach { abi -> outRoot.resolve(abi).mkdirs() }
    nativeJars.files.forEach { jar ->
      val abi = abis.firstOrNull { jar.name.endsWith("natives-$it.jar") }
      if (abi != null) {
        val targetDir = outRoot.resolve(abi)
        ZipFile(jar).use { zip ->
          zip.entries().asSequence()
            .filter { !it.isDirectory && it.name.endsWith(".so") }
            .forEach { entry ->
              val fileName = entry.name.substringAfterLast('/')
              zip.getInputStream(entry).use { input ->
                targetDir.resolve(fileName).outputStream().use { output ->
                  input.copyTo(output)
                }
              }
            }
        }
      }
    }
  }
}

val copyAndroidNatives by tasks.registering(CopyNativesTask::class) {
  nativeJars.from(natives.incoming.artifactView { }.files)
  outputDir.set(layout.projectDirectory.dir("src/main/jniLibs"))
}

tasks.named("preBuild") {
  dependsOn(copyAndroidNatives)
}

