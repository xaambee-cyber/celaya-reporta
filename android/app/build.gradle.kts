import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

// Dirección del puente. Por defecto, el servidor de demostración del hackathon (HTTPS).
// Otro servidor:  ./gradlew assembleRelease -PpuenteUrl=https://tu-dominio
// Para depurar con el puente en la PC:  -PpuenteUrlDebug=http://127.0.0.1:8080  + adb reverse tcp:8080 tcp:8080
val puenteUrl = (project.findProperty("puenteUrl") as String?) ?: "https://celaya-reporta.72-60-117-132.sslip.io"
val puenteUrlDebug = (project.findProperty("puenteUrlDebug") as String?) ?: puenteUrl
// Firma de entrega: android/firma.properties (fuera de git) apunta al .jks y sus claves.
// Sin ese archivo se firma con la llave de depuración (igual se instala).
val firma = Properties().apply {
    val f = rootProject.file("firma.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
// Huellas SHA-256 del certificado del puente para fijarlo (separadas por coma). Vacío = sin fijar.
val pinesTls = (project.findProperty("pinesTls") as String?) ?: ""

android {
    namespace = "mx.celayareporta.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "mx.celayareporta.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "PUENTE_URL", "\"$puenteUrl\"")
        buildConfigField("String", "PINES_TLS", "\"$pinesTls\"")
        vectorDrawables { useSupportLibrary = true }
        // Solo teléfonos reales (ARM): reduce el APK a menos de la mitad.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (firma.getProperty("archivo") != null) {
            create("entrega") {
                storeFile = rootProject.file(firma.getProperty("archivo"))
                storePassword = firma.getProperty("clave")
                keyAlias = firma.getProperty("alias")
                keyPassword = firma.getProperty("clave")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "PUENTE_URL", "\"$puenteUrlDebug\"")
            isMinifyEnabled = false
            // La de depuración también corre en el emulador x86_64 (grabación del video).
            ndk { abiFilters += listOf("x86_64") }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // APK de entrega, instalable sin Play Store.
            signingConfig = signingConfigs.findByName("entrega") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.systemProperty("robolectric.pixelCopyRenderMode", "hardware") }
        }
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*", "/META-INF/NOTICE*")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.ui.text.google.fonts)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.animation)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime)
    implementation(libs.datastore.preferences)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.location)
    implementation(libs.mlkit.face)
    implementation(libs.mlkit.text)
    implementation(libs.maplibre)
    implementation(libs.androidx.exifinterface)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
}
