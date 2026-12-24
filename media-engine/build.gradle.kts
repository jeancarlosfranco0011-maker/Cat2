plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
}

kotlin {
    androidLibrary {
        namespace = "com.cat2.mediaengine"
        compileSdk = 36
        minSdk = 26
    }
    jvm("desktop")

    sourceSets {
        // Código idéntico para Android y Windows (ambos son JVM): una sola copia, compilada en los dos destinos.
        getByName("androidMain").kotlin.srcDir("src/jvmShared/kotlin")
        getByName("desktopMain").kotlin.srcDir("src/jvmShared/kotlin")
        commonMain.dependencies {
            api(project(":shared"))
            // Solo se usa el árbol JsonElement (no hace falta el plugin de serialización).
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        val desktopTest by getting
        desktopTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
