import java.util.Properties
import java.io.FileInputStream
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  namespace = "com.flixvora"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  val keystorePropertiesFile = rootProject.file("key.properties")
  val keystoreProperties = Properties()
  if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(FileInputStream(keystorePropertiesFile))
  }
  // A release build without a complete key set used to fail deep inside the
  // packaging step with an unreadable error. Check the four values up front and
  // say exactly what is missing; see key.properties.example.
  // The one certificate Android will accept as an update for an installed Flixvora. Every
  // release since v14.0 carries it; a build signed with anything else installs as a new app
  // and fails with INSTALL_FAILED_UPDATE_INCOMPATIBLE, so a mismatch is a hard build error.
  val pinnedSignerSha256 = "b7cfa373245020e02865de4de476f40c5d661d367854e7de3e4a7961ae1f7833"

  fun certificateSha256(file: java.io.File, storePassword: String, alias: String): String? =
    runCatching {
      val store = KeyStore.getInstance(file, storePassword.toCharArray())
      file.inputStream().use { store.load(it, storePassword.toCharArray()) }
      val cert = store.getCertificate(alias) ?: return@runCatching null
      MessageDigest.getInstance("SHA-256").digest(cert.encoded)
        .joinToString("") { "%02x".format(it) }
    }.getOrNull()

  val requiredKeyProps = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
  val missingKeyProps = requiredKeyProps.filter { keystoreProperties.getProperty(it).isNullOrBlank() }
  val hasReleaseKey = missingKeyProps.isEmpty() &&
    rootProject.file(keystoreProperties.getProperty("storeFile") ?: "").exists()
  if (!hasReleaseKey) {
    logger.lifecycle(
      "Release signing disabled: key.properties is missing or incomplete (" +
        (missingKeyProps.ifEmpty { listOf("storeFile not found on disk") }.joinToString(", ")) +
        "). Release APKs will be unsigned; CI signs with the pinned key."
    )
  } else {
    val keyFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
    val actual = certificateSha256(
      keyFile,
      keystoreProperties.getProperty("storePassword"),
      keystoreProperties.getProperty("keyAlias"),
    )
    if (actual != null && actual != pinnedSignerSha256) {
      throw GradleException(
        "Signing key mismatch: ${keyFile.name} signs with $actual but every installed Flixvora " +
          "accepts only $pinnedSignerSha256. Shipping this build would break in-place updates. " +
          "Use the pinned keystore (CI secret store) or unset key.properties to build unsigned."
      )
    }
  }

  // Third-party API credentials are never hardcoded here: a literal ends up in
  // BuildConfig, which is trivially extractable from the APK and was committed to
  // this public repository (so those values must be treated as leaked and
  // rotated). Supply them at build time either with -PtmdbApiKey1=... or by
  // putting them in gradle.properties on the build machine (gitignored). A
  // missing key yields an empty BuildConfig field and the feature that needs it
  // degrades instead of shipping a credential.
  val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
  }

  fun credential(name: String): String =
    ((project.findProperty(name) as String?) ?: localProperties.getProperty(name))?.trim().orEmpty()

  if (credential("tmdbApiKey1").isEmpty()) {
    logger.lifecycle("TMDB API key not configured (tmdbApiKey1); OTT/TMDB discovery is disabled in this build.")
  }
  if (credential("openSubtitlesApiKey").isEmpty()) {
    logger.lifecycle("OpenSubtitles API key not configured (openSubtitlesApiKey); OpenSubtitles fallback is disabled.")
  }
  val tmdbApiKey1 = credential("tmdbApiKey1")
  val tmdbApiKey2 = credential("tmdbApiKey2")
  val openSubtitlesApiKey = credential("openSubtitlesApiKey")
  // MovieBox request signing key. Never commit it: pass -PmovieBoxSigningKey=...
  // or put movieBoxSigningKey in local.properties / the CI secret store.
  val movieBoxSigningKey = credential("movieBoxSigningKey")
  if (movieBoxSigningKey.isEmpty()) {
    logger.lifecycle("MovieBox signing key not configured (movieBoxSigningKey); upstream requests will be unsigned.")
  }

  // Self-hosted (non-GitHub) endpoint that serves the update manifest. Override
  // with -PupdateManifestUrl=https://... at build time; no code change needed.
  val updateManifestUrl = (project.findProperty("updateManifestUrl") as String?) ?: "https://api.github.com/repos/netodev333/Flixvora-/releases/latest"
  // Fallback: GitHub releases list endpoint
  val updateManifestUrl2 = (project.findProperty("updateManifestUrl2") as String?) ?: "https://api.github.com/repos/netodev333/Flixvora-/releases"
  // Preferred: the dist manifest the release job rewrites after every build. It is the only
  // endpoint that publishes a versionCode, and versionCode is the only monotonic field: without it
  // "1.0.1" looked older than "15.20" and the app offered a downgrade as an update.
  val distManifestUrl = (project.findProperty("distManifestUrl") as String?)
    ?: "https://raw.githubusercontent.com/netodev333/Flixvora-/main/dist/flixvora/version.json"

  // Single source of truth for the version. GitHub Actions reads the same
  // file to tag the release, so the APK, the release tag and the Me tab can
  // never drift apart again.
  val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) file.inputStream().use { load(it) }
  }
  val appVersionName = (project.findProperty("versionName") as String?)
    ?: versionProps.getProperty("versionName", "11.9")
  val appVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull()
    ?: versionProps.getProperty("versionCode", "68").toIntOrNull()
    ?: 68

  defaultConfig {
    applicationId = "com.flixvora.app"
    minSdk = 24
    targetSdk = 36
    versionCode = appVersionCode
    versionName = appVersionName

    buildConfigField("String", "TMDB_API_KEY_1", "\"$tmdbApiKey1\"")
    buildConfigField("String", "TMDB_API_KEY_2", "\"$tmdbApiKey2\"")
    buildConfigField("String", "OPENSUBTITLES_API_KEY", "\"$openSubtitlesApiKey\"")
    buildConfigField("String", "MOVIEBOX_SIGNING_KEY", "\"$movieBoxSigningKey\"")
    // GitHub Releases API for update manifest
    buildConfigField("String", "UPDATE_MANIFEST_URL", "\"$updateManifestUrl\"")
    buildConfigField("String", "UPDATE_MANIFEST_URL_2", "\"$updateManifestUrl2\"")
    buildConfigField("String", "UPDATE_MANIFEST_URL_DIST", "\"$distManifestUrl\"")
  }

  signingConfigs {
    if (hasReleaseKey) {
      create("release") {
        val keyStorePath = keystoreProperties.getProperty("storeFile") ?: "release-key.jks"
        val resolvedFile = File(keyStorePath)
        storeFile = if (resolvedFile.isAbsolute) resolvedFile else rootProject.file(keyStorePath)
        storePassword = keystoreProperties.getProperty("storePassword")
        keyAlias = keystoreProperties.getProperty("keyAlias")
        keyPassword = keystoreProperties.getProperty("keyPassword")
      }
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
      isCrunchPngs = true
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.findByName("release")
    }
    debug {
    }
  }
  lint {
    checkReleaseBuilds = false
    abortOnError = false
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        it.systemProperty("robolectric.graphicsMode", "NATIVE")
        it.systemProperty("roborazzi.test.record", "true")
      }
    }
  }

  buildFeatures {
    compose = true
    buildConfig = true
  }
}



// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation("androidx.appcompat:appcompat:1.6.1")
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
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.haze)
  implementation(libs.coil.svg)
  implementation(libs.converter.moshi)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.session)
  implementation("androidx.work:work-runtime-ktx:2.10.0")
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.media3.exoplayer.dash)
  implementation(libs.androidx.media3.exoplayer.hls)
  implementation("com.google.android.gms:play-services-cast-framework:21.4.0")
  implementation("androidx.mediarouter:mediarouter:1.7.0")
  // Installs the baseline profile shipped in the APK, so release builds start and scroll on the
  // AOT-compiled paths instead of the interpreter (only Play installs it automatically).
  implementation("androidx.profileinstaller:profileinstaller:1.4.0")

  constraints {
    // cast-framework 21.4.0 pins play-services-base 18.0.1 / basement 18.0.0. Those builds
    // construct a FLAG_MUTABLE PendingIntent in GoogleApiAvailability and kill the process on
    // targetSdk 34+ devices without working Play Services (bug-audit F-10).
    implementation("com.google.android.gms:play-services-base:18.11.1") {
      because("18.0.1 builds a mutable PendingIntent and crashes the app on targetSdk 34")
    }
  }

  testImplementation("junit:junit:4.13.2")
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation("androidx.test.ext:junit:1.2.1")
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  testImplementation(libs.converter.moshi)
  testImplementation(libs.okhttp)
}
