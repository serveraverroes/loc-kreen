plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Versi bisa diberikan dari workflow: ./gradlew assembleRelease -PappVersion=1.4
val appVersion = (project.findProperty("appVersion") as String?) ?: "1.3"

fun codeFor(version: String): Int {
    val parts = version.split(".")
    require(parts.size in 2..3) { "Format versi: 1.4 atau 1.4.2" }
    val nums = parts.map { it.toIntOrNull() ?: error("Versi tidak sah: $version") }
    require(nums.all { it in 0..99 }) { "Bagian versi harus 0–99: $version" }
    return nums[0] * 10_000 + nums[1] * 100 + (nums.getOrNull(2) ?: 0)
}

// Kunci rilis dibaca dari environment supaya tidak pernah masuk repo.
val releaseKeystore = System.getenv("LOC_KREEN_KEYSTORE")

android {
    namespace = "id.kuncimatematika"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.kuncimatematika"
        minSdk = 27
        targetSdk = 35
        versionCode = codeFor(appVersion)
        versionName = appVersion
        buildConfigField(
            "String",
            "UPDATE_URL",
            "\"https://github.com/serveraverroes/loc-kreen/releases/latest/download/update.json\""
        )
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("LOC_KREEN_STORE_PASSWORD")
                keyAlias = System.getenv("LOC_KREEN_KEY_ALIAS")
                keyPassword = System.getenv("LOC_KREEN_KEY_PASSWORD")
            }
        }
    }

    buildFeatures { buildConfig = true }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    // org.json asli untuk unit test; android.jar hanya menyediakan stub.
    testImplementation("org.json:json:20240303")
}
