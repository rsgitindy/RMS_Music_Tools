plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace = "com.rsgitindy.rmstuner"
 compileSdk = 35
 defaultConfig { applicationId = "com.rsgitindy.rmstuner"; minSdk = 26; targetSdk = 34; versionCode = 6; versionName = "0.4.1-dev" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies { testImplementation("junit:junit:4.13.2") }
