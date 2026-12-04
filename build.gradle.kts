plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "dev.circuit.tools"
    compileSdk = 34
    defaultConfig {
        applicationId = "dev.circuit.tools"
        minSdk = 23
        targetSdk = 34
        versionCode = 2
        versionName = "1.1-rc6"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
