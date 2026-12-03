plugins {
    id("com.android.application")
}

android {
    namespace = "fr.auto.launcher206"
    compileSdk = 36

    defaultConfig {
        applicationId = "fr.auto.launcher206"
        minSdk = 26
        // 28 : sur Android 10, une appli ciblant une version plus récente n'a plus le droit
        // d'allumer / éteindre le Wi-Fi (bouton Wi-Fi de la barre). Appli perso installée par ADB.
        targetSdk = 28
        versionCode = 1
        versionName = "0.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signé avec la clé de debug : appli perso, installée par ADB
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
