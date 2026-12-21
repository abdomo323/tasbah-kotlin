plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.habit.app"
    compileSdk = 35
    defaultConfig { applicationId = "com.habit.tasbih"; minSdk = 26; targetSdk = 34; versionCode = 4; versionName = "4.0" }
    // مفتاح توقيع ثابت: كل نسخة جديدة تتثبّت فوق القديمة بدون ما تمسح التطبيق
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.webkit:webkit:1.11.0")
    implementation("androidx.core:core-ktx:1.13.1")
}
