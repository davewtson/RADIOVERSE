plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
 namespace = "com.radioverse.app"
 compileSdk = 36
 defaultConfig { applicationId = "com.radioverse.app"; minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "1.0" }
 signingConfigs {
  create("radioverse") {
   storeFile = rootProject.file("radioverse-upload.jks")
   storePassword = System.getenv("RADIOVERSE_STORE_PASSWORD")
   keyAlias = System.getenv("RADIOVERSE_KEY_ALIAS")
   keyPassword = System.getenv("RADIOVERSE_KEY_PASSWORD")
  }
 }
 buildTypes { getByName("debug") { applicationIdSuffix = ".aatest"; signingConfig = signingConfigs.getByName("radioverse") } }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 buildFeatures { compose = true }
}
dependencies {
 val bom = platform("androidx.compose:compose-bom:2024.12.01"); implementation(bom); androidTestImplementation(bom)
 implementation("androidx.activity:activity-compose:1.10.0"); implementation("androidx.compose.ui:ui"); implementation("androidx.compose.ui:ui-tooling-preview"); implementation("androidx.compose.material3:material3"); implementation("androidx.compose.material:material-icons-extended")
 implementation("io.coil-kt:coil-compose:2.7.0"); implementation("androidx.media3:media3-exoplayer:1.5.1"); implementation("androidx.media3:media3-exoplayer-hls:1.5.1"); implementation("androidx.media3:media3-session:1.5.1"); implementation("com.google.android.gms:play-services-location:21.3.0"); implementation("com.squareup.okhttp3:okhttp:4.12.0"); implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
