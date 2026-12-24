import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    androidLibrary {
        namespace = "com.cat2.app.shared"
        compileSdk = 36
        minSdk = 26
    }
    jvm("desktop")

    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(project(":shared"))
            api(project(":media-engine"))
            api(project(":feature"))
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
        }
        val desktopMain by getting
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.cat2.app.MainKt"

        nativeDistributions {
            // EXE y MSI solo se generan en Windows (requieren WiX Toolset 3.x y un JDK con jpackage).
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            // Incluye todos los módulos de Java (SSL, AWT/bandeja del sistema) para evitar fallos en tiempo de ejecución.
            includeAllModules = true
            packageName = "Cat2"
            // Una sola fuente de versión: gradle.properties (cat2.versionName, formato X.Y.Z).
            packageVersion = providers.gradleProperty("cat2.versionName").get()
            copyright = "© 2026 Cat2"
            description = "Cat2 - administración multimedia"
            vendor = "Cat2"
            windows {
                menuGroup = "Cat2"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                // GUID fijo: permite que las versiones nuevas actualicen a las anteriores.
                upgradeUuid = "6f1c7a52-3b8e-4c1d-9a41-2d7e5b9c0a13"
                iconFile.set(rootProject.file("branding/cat2.ico"))
            }
        }
    }
}
