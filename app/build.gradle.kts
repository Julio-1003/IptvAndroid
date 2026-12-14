import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// ---------------------------------------------------------------------------
// Firma de release
// Local: archivo keystore.properties en la raíz (NO se versiona).
// CI: variables de entorno SIGNING_* (GitHub Secrets).
// Si no hay datos de firma, el APK release sale sin firmar y hay que usar el debug.
// ---------------------------------------------------------------------------
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(propKey: String, envKey: String): String? =
    keystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }

// En CI el versionCode sale del número de ejecución; en local, del valor fijo.
val appVersionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 8
val appVersionName = System.getenv("VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.2.5"

// Filtro de deportes/pago (ContentPolicy). Activado por defecto; para una compilación de
// prueba sin filtro: ./gradlew assembleRelease -PhideSports=false  (o HIDE_SPORTS=false).
// Esa compilación lleva el sufijo "-prueba" en el versionName para no confundirla.
val hideSports = (findProperty("hideSports") as String? ?: System.getenv("HIDE_SPORTS"))
    ?.toBooleanStrictOrNull() ?: true

android {
    // [PROVISIONAL] Identificador propio: Google Play rechaza com.example.*.
    // Cámbialo antes de publicar si quieres otro dominio; cambiarlo después
    // obliga a desinstalar la versión anterior.
    namespace = "es.julio.iptv"
    // Compilar contra 37.1: lo exigen Material3 1.5 y Coil 3.7. No cambia el comportamiento
    // de la app (eso lo decide targetSdk).
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "es.julio.iptv"
        minSdk = 24
        // 36 = nivel exigido por Google Play desde el 31-08-2026.
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        if (!hideSports) versionNameSuffix = "-prueba"
        buildConfigField("boolean", "HIDE_SPORTS", hideSports.toString())
    }

    signingConfigs {
        create("release") {
            val storePath = signingValue("storeFile", "SIGNING_STORE_FILE")
            if (storePath != null) {
                storeFile = rootProject.file(storePath)
                storePassword = signingValue("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            }
        }
        debug {
            // Permite tener debug y release instaladas a la vez en el mismo móvil.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)

    // Media3: base + HLS (.m3u8, la mayoría de canales IPTV) + DASH (.mpd) + UI.
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.ui)

    // Coil 3 necesita un módulo de red explícito para cargar logos remotos.
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}
