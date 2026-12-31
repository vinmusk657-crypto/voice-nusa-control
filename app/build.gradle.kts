plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
    namespace = "id.voicenusa.app"
    compileSdk = 35
    defaultConfig { applicationId = "id.voicenusa.control"; minSdk = 30; targetSdk = 35; versionCode = 1; versionName = "0.1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}
dependencies {
    listOf("presentation", "voice-engine", "speech-recognition", "intent-engine", "command-manager", "android-accessibility",
        "app-controller", "text-controller", "feedback-engine", "security-manager", "data-storage")
        .forEach { implementation(project(":$it")) }
}
