plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)   // procesa las anotaciones de Room (@Entity, @Dao...)
}

android {
    namespace = "com.tufactuscan.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.tufactuscan.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Dirección del backend.
        // Se usa localhost junto con "adb reverse tcp:8080 tcp:8080", que redirige el puerto 8080
        // del emulador o de la tablet (conectada por USB) al 8080 del ordenador.
        // Alternativa sin adb: la IP del ordenador en la red local (p. ej. "http://192.168.1.50:8080/").
        buildConfigField("String", "API_URL", "\"http://localhost:8080/\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true   // genera BuildConfig.API_URL
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // --- TuFactuScan: bloque A1 ---
    implementation(libs.androidx.lifecycle.viewmodel.compose)   // ViewModels en Compose (MVVM)
    implementation(libs.androidx.lifecycle.runtime.compose)     // collectAsStateWithLifecycle
    implementation(libs.androidx.navigation.compose)            // navegación entre pantallas
    implementation(libs.androidx.datastore.preferences)         // guardar la sesión (token)
    implementation(libs.retrofit)                               // cliente de la API REST
    implementation(libs.retrofit.converter.gson)                // JSON <-> objetos Kotlin
    implementation(libs.okhttp.logging)                         // ver las peticiones en Logcat
    implementation(libs.androidx.compose.material.icons.core)   // iconos Material (p. ej. cerrar sesión)
    implementation(libs.mlkit.document.scanner)                 // escáner de documentos de Google (recorta y endereza)
    implementation(libs.mlkit.text.recognition)                 // OCR en el propio dispositivo, sin enviar la imagen
    // --- Bloque A3.2: copia local para trabajar sin conexión ---
    implementation(libs.androidx.room.runtime)                  // base de datos SQLite local
    implementation(libs.androidx.room.ktx)                      // consultas suspend y Flow
    ksp(libs.androidx.room.compiler)                            // genera el código de los DAO
    implementation(libs.androidx.work.runtime.ktx)              // envía los pendientes en segundo plano cuando hay red
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}