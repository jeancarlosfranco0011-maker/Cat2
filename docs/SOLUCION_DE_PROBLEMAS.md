# Solución de problemas de compilación e instalación

Los textos de error pueden variar según la versión de las herramientas. Como el proyecto **no se ha compilado todavía**, los problemas
marcados como *probables* son los que más espero en la primera compilación (ver también `docs/COMPATIBILITY.md`).

## Compilación

| Síntoma | Causa | Solución |
|---|---|---|
| `SDK location not found` | Falta el SDK de Android | Crea `local.properties` con `sdk.dir=...` o define `ANDROID_HOME` |
| `Failed to find target with hash string 'android-36'` | Falta la plataforma 36 | `sdkmanager "platforms;android-36" "build-tools;36.0.0"` |
| `Unsupported class file major version` / `requires JVM 21` | JDK equivocado | Usa JDK 21 (`JAVA_HOME`); en Android Studio: Settings → Build Tools → Gradle → Gradle JDK |
| `Plugin [id: 'com.android.kotlin.multiplatform.library'] was not found` *(probable)* | AGP distinto del esperado | Comprueba `agp` en `gradle/libs.versions.toml`; debe existir en Google Maven (`google()` está en `settings.gradle.kts`) |
| `Minimum supported Gradle version is 9.x` | Gradle antiguo | `gradle wrapper --gradle-version 9.6.0` |
| `Could not resolve androidx.room3:room3-runtime` / `room3-compiler` *(probable)* | Versión o coordenadas distintas | Mira la última versión en developer.android.com/jetpack/androidx/releases/room3 y cámbiala en `libs.versions.toml` (`room`). Si Room 3 no estuviera disponible, usa Room 2.8.x: cambia los módulos a `androidx.room:room-runtime`/`room-compiler`, el plugin a `androidx.room` y los `import androidx.room3.` por `import androidx.room.` |
| `Unresolved reference: Migration` / `execSQL` *(probable)* | API de migración de Room distinta | Revisa `MIGRATION_1_2` y `MIGRATION_2_3` en `core/.../AppDatabase.kt` con la guía de migración de tu versión de Room |
| `Kotlin 2.4.21 is not compatible with Compose Multiplatform 1.11.1` *(probable)* | Pareja de versiones | Prueba `kotlin = "2.4.0"` (la pareja de la guía oficial) o consulta la tabla de compatibilidad de Compose Multiplatform |
| `Unresolved reference: compose` o avisos `compose.material3 is deprecated` | Acceso `compose.*` obsoleto | Los avisos no impiden compilar. Si es error, declara las coordenadas `org.jetbrains.compose.material3:material3` en el catálogo |
| `KSP ... could not find kspAndroid / kspDesktop` *(probable)* | Nombre de configuración de KSP | Mira `gradle :core:dependencies` y ajusta `add("kspAndroid"...)`/`add("kspDesktop"...)` al nombre real de cada destino |
| `Source set 'androidMain' not found` *(probable)* | Nombre del conjunto de código | En `shared/build.gradle.kts` y `media-engine/build.gradle.kts` sustituye `getByName("androidMain")` por el nombre que muestre `gradle :shared:kotlinSourceSets`. Alternativa: copia `src/jvmShared/kotlin/...` a `androidMain` y `desktopMain` |
| `Duplicate class` / `Redeclaration` tras copiar archivos | Código JVM compartido duplicado | Mantén una sola copia en `src/jvmShared` |
| Pruebas con tiempo agotado (`TimeoutCancellationException`) | Equipo lento o antivirus | Reintenta; las pruebas usan un servidor local en `127.0.0.1` (permite el cortafuegos) |

## Instalador de Windows

| Síntoma | Causa | Solución |
|---|---|---|
| `Could not find candle.exe` / `light.exe` / `WiX` | Falta WiX 3.x | Instala WiX Toolset 3.14 y reabre la terminal; comprueba `where candle` |
| `jpackage not found` | JDK incompleto | Instala un JDK 21 completo (no un JRE) |
| `Invalid version` / `packageVersion` | Formato de versión | `cat2.versionName` debe ser `X.Y.Z` con X ≥ 1 |
| `The system cannot find the icon` | Falta `branding/cat2.ico` | `python3 branding/generate_icons.py` (necesita Pillow: `pip install pillow`) |
| El EXE se genera pero no arranca | Falta un módulo de Java | Ya se incluyen todos (`includeAllModules`); revisa `%APPDATA%\Cat2\logs\cat2.log` |
| El antivirus bloquea o borra el instalador | Binario sin firmar | Firma el EXE con un certificado de firma de código o añade una excepción de confianza |

## Instalación en Android

| Síntoma | Solución |
|---|---|
| "App no instalada" | Hay otra versión firmada con otra clave: desinstala la anterior. O el APK es de release **sin firmar**: usa el de depuración o firma con tu clave |
| "Analizar el paquete: problema al analizar" | El APK está incompleto: vuelve a copiarlo y compara la suma SHA-256 |
| "Bloqueado por Play Protect" | Pulsa "Instalar de todos modos" (la app no está publicada en Google Play) |
| No aparece la opción de instalar | Permite "Instalar apps desconocidas" para el administrador de archivos que usas |
| Se cierra al abrir | Conecta el móvil y mira `adb logcat -s AndroidRuntime`; revisa también `files/logs/cat2.log` con `adb shell run-as com.cat2.app cat files/logs/cat2.log` (APK de depuración) |
