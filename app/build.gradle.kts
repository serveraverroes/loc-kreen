import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Versi: -PappVersionName=1.4 dari workflow Release. versionCode diturunkan dari nama
// (1.4 → 10400, 1.4.2 → 10402) dengan rumus yang sama dengan UpdateInfo.codeFor().
val appVersionName = (findProperty("appVersionName") as String?) ?: "1.3.1"
val appVersionCode = run {
    require(Regex("""^\d{1,2}\.\d{1,2}(\.\d{1,2})?$""").matches(appVersionName)) {
        "appVersionName harus berformat 1.4 atau 1.4.2, bukan '$appVersionName'"
    }
    val p = appVersionName.split(".").map { it.toInt() }
    p[0] * 10000 + p[1] * 100 + p.getOrElse(2) { 0 }
}

// Kunci tanda tangan rilis: keystore.properties (TIDAK pernah di-commit).
// Workflow Release membuatnya dari GitHub Secrets.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "id.kuncimatematika"
    compileSdk = 35

    defaultConfig {
        // ID baru sejak 1.3: versi 1.0–1.2 (id.kuncimatematika) ditandatangani kunci sementara, dan
        // sisa instalasinya (mis. di Ruang kedua Xiaomi) membuat pemasangan gagal dengan
        // "App not installed". Dengan ID baru, 1.3 selalu bisa dipasang; aplikasi menawarkan
        // penghapusan versi lama bila masih ada.
        applicationId = "id.lockreen"
        minSdk = 27
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField(
            "String", "UPDATE_URL",
            "\"https://github.com/serveraverroes/loc-kreen/releases/latest/download/update.json\""
        )
    }

    buildFeatures { buildConfig = true }

    signingConfigs {
        if (keystoreProps.containsKey("storeFile")) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
                // Semua skema tanda tangan: v1 (JAR) untuk penginstal/pemindai MIUI yang lebih lama.
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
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
    // org.json asli untuk unit test (android.jar hanya berisi stub).
    testImplementation("org.json:json:20240303")
}
