import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}

val preview = providers.gradleProperty("offlinePreview").orNull == "true"
val arm64Only = providers.gradleProperty("arm64Only").orNull == "true"
val privateDeveloperTest = providers.gradleProperty("cloudDeveloperTest").orNull == "true"
val playLicenseKey = providers.gradleProperty("cloudPlayLicenseKey").orNull.orEmpty().trim()
val requestedCheckout = providers.gradleProperty("premiumCheckout").orNull == "true"
require(!privateDeveloperTest || !requestedCheckout) { "A private Cloud test cannot enable Play checkout" }
val playCheckout = !preview && requestedCheckout
if (playCheckout || playLicenseKey.isNotEmpty()) {
    val parsed = runCatching {
        val der = Base64.getDecoder().decode(playLicenseKey)
        val spec = X509EncodedKeySpec(der)
        KeyFactory.getInstance("RSA").generatePublic(spec) as RSAPublicKey
    }.getOrNull()
    require(parsed != null && parsed.modulus.bitLength() >= 2048) {
        "Set cloudPlayLicenseKey to the Cloud Play Console Base64 RSA public key (at least 2048 bits)"
    }
}
val productionAds = !preview && !privateDeveloperTest && providers.gradleProperty("productionAds").orNull == "true"
val playProductionRelease = providers.gradleProperty("playProductionRelease").orNull == "true"
require(!playProductionRelease || (!preview && !privateDeveloperTest && !arm64Only && productionAds && playCheckout)) {
    "Play production requires checkout, production ads, all ABIs, and no QA or preview flags"
}

val cloudKeystorePath = System.getenv("CLOUD_KEYSTORE_PATH")
val cloudKeystorePassword = System.getenv("CLOUD_KEYSTORE_PASSWORD")
val cloudKeyAlias = System.getenv("CLOUD_KEY_ALIAS")

android {
    namespace = "fi.vladi.valvontapoytakirja"
    compileSdk = 36

    defaultConfig {
        applicationId = "fi.vladi.tarkastuscloud"
        if (arm64Only) ndk { abiFilters.add("arm64-v8a") }
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        targetSdk = 36
        versionCode = 19
        versionName = if (preview) "0.1.18-preview" else "0.1.18"
        buildConfigField("boolean", "OFFLINE_PREVIEW", preview.toString())
        buildConfigField("boolean", "PREMIUM_CHECKOUT_ENABLED", playCheckout.toString())
        buildConfigField("boolean", "PLAY_REVIEW_ENABLED", playProductionRelease.toString())
        buildConfigField("boolean", "CLOUD_DEVELOPER_TEST", "false")
        buildConfigField("String", "CLOUD_PLAY_LICENSE_KEY", "\"$playLicenseKey\"")
        manifestPlaceholders["cloudAdMobAppId"] = if (!preview && !privateDeveloperTest) "ca-app-pub-5274592019802045~8397178305" else "ca-app-pub-3940256099942544~3347511713"
        buildConfigField("String", "CLOUD_BANNER_ID", if (productionAds) "\"ca-app-pub-5274592019802045/9861021951\"" else "\"ca-app-pub-3940256099942544/6300978111\"")
        buildConfigField("String", "PDF_INTERSTITIAL_ID", if (productionAds) "\"ca-app-pub-5274592019802045/8565581148\"" else "\"ca-app-pub-3940256099942544/1033173712\"")
    }

    // The Settings picker can switch independently of the phone's Play languages.
    // Keep every translation installed; locale changes must also work offline.
    bundle {
        language {
            enableSplit = false
        }
    }

    buildTypes.getByName("debug") {
        buildConfigField("boolean", "CLOUD_DEVELOPER_TEST", (!preview && privateDeveloperTest).toString())
    }

    buildTypes.getByName("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        // Google sample ad units belong only to debug fixtures.
        if (!productionAds) {
            buildConfigField("String", "CLOUD_BANNER_ID", "\"\"")
            buildConfigField("String", "PDF_INTERSTITIAL_ID", "\"\"")
        }
    }

    if (!cloudKeystorePath.isNullOrBlank() &&
        !cloudKeystorePassword.isNullOrBlank() &&
        !cloudKeyAlias.isNullOrBlank()
    ) {
        signingConfigs.create("cloud") {
            storeFile = file(cloudKeystorePath)
            storePassword = cloudKeystorePassword
            keyAlias = cloudKeyAlias
            keyPassword = cloudKeystorePassword
        }
        buildTypes.getByName("debug").signingConfig = signingConfigs.getByName("cloud")
    }

    testOptions {
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    implementation(project(":tarkastus"))
    implementation("com.android.billingclient:billing:8.1.0")
    implementation("com.google.android.gms:play-services-ads:24.7.0")
    implementation("com.google.android.ump:user-messaging-platform:3.2.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.biometric:biometric:1.1.0")
    // Biometric still requires FragmentActivity, but its transitive Fragment 1.2.5
    // rejects the 32-bit request codes from ComponentActivity's result registry.
    implementation("androidx.fragment:fragment:1.5.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}
