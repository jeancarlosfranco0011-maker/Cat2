plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "com.cat2.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.cat2.app"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("cat2.versionCode").get().toInt()
        versionName = providers.gradleProperty("cat2.versionName").get()
    }

    // Firma de release opcional: define estas variables de entorno para firmar con tu clave.
    val keystorePath = providers.environmentVariable("CAT2_KEYSTORE").orNull
    if (keystorePath != null) {
        signingConfigs {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = providers.environmentVariable("CAT2_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("CAT2_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("CAT2_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(project(":composeApp"))
    implementation(libs.androidx.activity.compose)
}
