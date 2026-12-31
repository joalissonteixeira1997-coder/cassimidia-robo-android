plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "tech.cassimirocurty.robo"
    compileSdk = 34

    defaultConfig {
        applicationId = "tech.cassimirocurty.robo"
        minSdk = 26          // Android 8.0 ou mais novo
        targetSdk = 34
        versionCode = 5
        versionName = "0.3.1"
        // Endereço do site. Pode trocar na hora de compilar: -PSITE=https://...
        buildConfigField("String", "SITE", "\"${project.findProperty("SITE") ?: "https://app.cassimirocurty.tech"}\"")
    }

    buildFeatures { buildConfig = true }

    signingConfigs {
        // A chave de assinatura fica FORA do projeto (nunca no GitHub).
        create("release") {
            val arq = System.getenv("CC_KEYSTORE")
            if (arq != null) {
                storeFile = file(arq)
                storePassword = System.getenv("CC_KEYSTORE_SENHA")
                keyAlias = System.getenv("CC_KEY_ALIAS") ?: "cassimidia"
                keyPassword = System.getenv("CC_KEY_SENHA")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (System.getenv("CC_KEYSTORE") != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

// Sem bibliotecas de fora: só o Android e o Kotlin. App leve e fácil de manter.
dependencies { }
