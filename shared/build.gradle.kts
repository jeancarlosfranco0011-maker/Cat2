plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
}

kotlin {
    androidLibrary {
        namespace = "com.cat2.shared"
        compileSdk = 36
        minSdk = 26
    }
    jvm("desktop")

    sourceSets {
        // Código idéntico para Android y Windows (ambos son JVM): una sola copia, compilada en los dos destinos.
        getByName("androidMain").kotlin.srcDir("src/jvmShared/kotlin")
        getByName("desktopMain").kotlin.srcDir("src/jvmShared/kotlin")
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
