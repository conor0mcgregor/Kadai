plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services) apply false
}

val isDemo = providers.gradleProperty("kadai.demo").orNull == "true"
val useEmulators = providers.gradleProperty("kadai.emulators").orNull == "true"
if (!isDemo) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "com.example.kadai"
    compileSdk = 36

    defaultConfig {
        applicationId = if (isDemo) "com.example.kadai.demo" else "com.example.kadai"
        manifestPlaceholders["appLabel"] = if (isDemo) "Kadai Demo" else "@string/app_name"
        if (isDemo) {
            // GoogleSignIn se compila, pero no se ofrece ni se configura en la demo.
            resValue("string", "default_web_client_id", "")
        }
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // true: Firebase (Auth, Firestore, Storage). `-Pkadai.demo=true` usa los repositorios
        // en memoria con MockData: útil para desarrollar pantallas o hacer demos sin conexión.
        buildConfigField(
            "boolean",
            "USE_FIREBASE",
            (!isDemo).toString()
        )
        // `-Pkadai.emulators=true` conecta la app al Firebase Emulator Suite local
        // (pruebas de extremo a extremo sin tocar el proyecto real).
        buildConfigField(
            "boolean",
            "USE_EMULATORS",
            useEmulators.toString()
        )
    }

    if (isDemo) sourceSets["main"].res.srcDir("src/demo/res")

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Una distribución siempre debe usar el paquete y el servidor reales.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant ->
        if (isDemo || useEmulators) variant.enable = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    // Recorte de los vídeos de prueba antes de enviarlos.
    implementation(libs.androidx.media3.transformer)
    // Cámara propia: las pruebas de los retos se hacen en el momento, nunca desde la galería.
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.video)
    implementation(libs.androidx.camera.view)

    // Firebase (Auth, Firestore, Storage, Cloud Messaging) y Google Sign-In
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.functions)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
