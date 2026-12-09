plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "mx.alvirde.legadobautista"
    compileSdk = 34

    defaultConfig {
        applicationId = "mx.alvirde.legadobautista"
        minSdk = 24
        targetSdk = 34
        versionCode = 7
        versionName = "4.3"
    }

    signingConfigs {
        create("legado") {
            storeFile = rootProject.file("legado.jks")
            storePassword = "legado2026"
            keyAlias = "legado"
            keyPassword = "legado2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("legado")
        }
        debug {
            signingConfig = signingConfigs.getByName("legado")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    androidResources {
        // Los PDF y JSON de assets no se comprimen para abrirse más rápido
        noCompress += listOf("pdf", "json")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.webkit:webkit:1.11.0")
}
