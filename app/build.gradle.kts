plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing comes only from outside version control (~/.gradle/gradle.properties or -P).
val keystore = providers.gradleProperty("WE49_STORE_FILE").orNull

android {
    namespace = "com.we49.android"
    compileSdk = 35
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "com.we49.android"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=c++_static", "-DANDROID_ARM_NEON=TRUE")
                cppFlags += listOf("-frtti", "-fexceptions")
                targets += "we49"
            }
        }
    }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.31.1" } }

    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = file(keystore)
            storePassword = providers.gradleProperty("WE49_STORE_PASSWORD").get()
            keyAlias = providers.gradleProperty("WE49_KEY_ALIAS").get()
            keyPassword = providers.gradleProperty("WE49_KEY_PASSWORD").get()
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystore != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("coreAssets"))
}

// The core reads per-game fixes from GameConfig.xml at boot.
val copyCoreAssets = tasks.register<Copy>("copyCoreAssets") {
    from(rootProject.file("engine/ps2_core/play/GameConfig.xml"))
    from(rootProject.file("engine/ps2_core/play/License.txt")) { rename { "LICENSE-Play.txt" } }
    into(layout.buildDirectory.dir("coreAssets"))
}
tasks.named("preBuild") { dependsOn(copyCoreAssets) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.3")
    testImplementation("junit:junit:4.13.2")
}
