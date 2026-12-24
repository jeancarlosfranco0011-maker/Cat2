# Cat2

Aplicación multiplataforma de administración multimedia (Android + Windows) con Kotlin Multiplatform y Compose Multiplatform.

> **Estado: versión 1.0.0 candidata. NO hay APK ni instalador generados: el código nunca se ha compilado ni ejecutado.**
> El entorno donde se desarrolló no tiene Gradle, Android SDK ni red. Para generar los archivos sigue `docs/COMPILAR.md`
> (`python3 scripts/preflight.py` comprueba qué falta), instala con `docs/INSTALAR.md` y completa `docs/VERIFICACION_FINAL.md`.
> Si algo falla: `docs/SOLUCION_DE_PROBLEMAS.md`. Ver también `docs/TEST_LOG.md` y `docs/PENDING.md`.

## Qué hace

- **Analiza fuentes autorizadas**: elementos de Internet Archive con licencia abierta o dominio público, y enlaces directos
  https a archivos de audio o vídeo con una declaración de autorización del usuario.
- Muestra título, autoría, duración, licencia, formatos disponibles, calidad y **tamaño exacto o estimado**.
- **Transfiere de verdad** (HTTP con reanudación), con progreso, velocidad, tiempo restante, pausa, reanudación, cancelación y reintento.
- **Verifica** cada archivo (tamaño, firma del formato y suma SHA-1/MD5/SHA-256 cuando la fuente la publica) antes de
  guardarlo en la biblioteca.
- Android: servicio en primer plano, notificaciones de progreso y de resultado, permisos de almacenamiento respetados (SAF).
- Windows: transferencias mientras la aplicación esté abierta, avisos en la bandeja del sistema y confirmación al cerrar.
- **Reintentos automáticos** ante errores temporales, **organización en subcarpetas**, historial con búsqueda y filtros, estadísticas ampliadas y registro de errores.
- **Seguridad**: validación de enlaces y redirecciones, nombres de archivo seguros, sin duplicados, copias de seguridad desactivadas en Android y registro de errores sin credenciales.
- No elude DRM, inicios de sesión ni restricciones de acceso.

## Arquitectura

| Módulo | Contenido | Depende de |
|---|---|---|
| `shared` | Modelos, contratos de repositorio y lógica pura | — |
| `media-engine` | `MediaEngine`, `SourceAnalyzer`, `ProviderRegistry`, `FormatCatalog`, `TransferManager`, `FileVerifier`, `ErrorHandler`, proveedores y adaptadores JVM | shared |
| `core` | Sistema visual y base de datos (Room 3, esquema v2 con migración) | shared |
| `feature` | Pantallas y asistente de nueva transferencia | core, shared, media-engine |
| `composeApp` | Navegación, conexión de servicios, entrada de Windows, adaptadores de Android | todos |
| `androidApp` | Aplicación Android: manifiesto, servicio en primer plano, notificaciones | composeApp |

Detalles del motor, licencias y decisiones: `docs/FASE4_MOTOR.md`.

## Requisitos

- JDK 21 · Gradle 9.6.0 (o Android Studio / IntelliJ recientes) · Android SDK 36 (para Android)
- Windows 10/11 de 64 bits y [WiX Toolset 3.x](https://wixtoolset.org/) en el PATH (solo para generar el instalador EXE/MSI)

## Primera compilación

```bash
gradle wrapper --gradle-version 9.6.0        # genera gradlew (una sola vez)
echo "sdk.dir=/ruta/al/Android/Sdk" > local.properties   # solo Android
```

## Comandos

Atajo: `scripts/build-android.sh` / `scripts\build-android.ps1` / `scripts\build-windows.ps1` (comprueban requisitos, prueban, compilan y calculan sumas SHA-256 en `dist/`).


| Objetivo | Comando | Resultado |
|---|---|---|
| Pruebas de lógica común | `./gradlew :shared:desktopTest :media-engine:desktopTest` | Informes en `*/build/reports/tests` |
| APK instalable (depuración) | `./gradlew :androidApp:assembleDebug` | `androidApp/build/outputs/apk/debug/androidApp-debug.apk` |
| Instalar en dispositivo | `./gradlew :androidApp:installDebug` | App instalada |
| APK de release | `./gradlew :androidApp:assembleRelease` | Sin firmar salvo que definas `CAT2_KEYSTORE*` |
| Ejecutar en Windows | `./gradlew :composeApp:run` | Se abre Cat2 |
| Instalador EXE (Windows) | `./gradlew :composeApp:packageExe` | `composeApp/build/compose/binaries/main/exe/Cat2-1.0.0.exe` |
| Instalador MSI (Windows) | `./gradlew :composeApp:packageMsi` | `composeApp/build/compose/binaries/main/msi/` |

CI: `.github/workflows/build.yml` genera APK y EXE y ejecuta las pruebas.

## Cómo probar con fuentes autorizadas

1. **Descargas → Añadir**, pega `https://download.blender.org/peach/bigbuckbunny_movies/BigBuckBunny_320x180.mp4`
   (Big Buck Bunny, CC-BY 3.0), elige **Con licencia** y pulsa **Analizar**.
2. Elige calidad/formato y pulsa **Transferir**. Al terminar aparece en **Biblioteca** como *Verificado*.
3. Para Internet Archive pega `https://archive.org/details/<identificador>` de un elemento con licencia Creative
   Commons o dominio público. Si la ficha no declara licencia, Cat2 lo rechaza explicando el motivo.

## Documentación

`docs/FASE4_MOTOR.md` (investigación y arquitectura) · `docs/FASE6_OPTIMIZACION.md` · `docs/FASE5_FUNCIONES_AVANZADAS.md` · `docs/SEGURIDAD.md` · `docs/COMPATIBILITY.md` · `docs/DEPENDENCIES.md` ·
`docs/TEST_LOG.md` · `docs/PENDING.md` · `docs/CAMBIOS_FASE4.md` · `branding/` · `tools/`

## Estructura de carpetas

```
Cat2/
├── .github
│   ├── workflows
│   │   └── build.yml
│   └── dependabot.yml
├── androidApp
│   ├── src
│   │   └── main
│   │       ├── kotlin
│   │       │   └── com
│   │       │       └── cat2
│   │       │           └── app
│   │       │               ├── Cat2Application.kt
│   │       │               ├── MainActivity.kt
│   │       │               ├── TransferNotifications.kt
│   │       │               └── TransferService.kt
│   │       ├── res
│   │       │   ├── drawable
│   │       │   │   ├── ic_launcher_foreground.xml
│   │       │   │   └── ic_stat_cat2.xml
│   │       │   ├── mipmap-anydpi-v26
│   │       │   │   ├── ic_launcher.xml
│   │       │   │   └── ic_launcher_round.xml
│   │       │   ├── values
│   │       │   │   ├── colors.xml
│   │       │   │   ├── strings.xml
│   │       │   │   └── themes.xml
│   │       │   ├── values-night
│   │       │   │   ├── colors.xml
│   │       │   │   └── themes.xml
│   │       │   └── xml
│   │       │       └── data_extraction_rules.xml
│   │       └── AndroidManifest.xml
│   └── build.gradle.kts
├── branding
│   ├── README.md
│   ├── cat2-icon-1024.png
│   ├── cat2-icon-512.png
│   ├── cat2-logo.svg
│   ├── cat2.ico
│   └── generate_icons.py
├── composeApp
│   ├── src
│   │   ├── androidMain
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── app
│   │   │                   ├── AndroidPlatform.kt
│   │   │                   └── PlatformBackHandler.android.kt
│   │   ├── commonMain
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── app
│   │   │                   ├── Cat2App.kt
│   │   │                   ├── PlatformBackHandler.kt
│   │   │                   ├── ServicesFactory.kt
│   │   │                   └── Shortcuts.kt
│   │   └── desktopMain
│   │       └── kotlin
│   │           └── com
│   │               └── cat2
│   │                   └── app
│   │                       ├── DesktopPlatform.kt
│   │                       ├── Main.kt
│   │                       └── PlatformBackHandler.desktop.kt
│   └── build.gradle.kts
├── core
│   ├── src
│   │   ├── androidMain
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── core
│   │   │                   └── AndroidDatabase.kt
│   │   ├── commonMain
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── core
│   │   │                   ├── components
│   │   │                   │   ├── Components.kt
│   │   │                   │   ├── Logo.kt
│   │   │                   │   └── UiState.kt
│   │   │                   ├── data
│   │   │                   │   ├── AppDatabase.kt
│   │   │                   │   ├── Daos.kt
│   │   │                   │   ├── Entities.kt
│   │   │                   │   ├── Mappers.kt
│   │   │                   │   └── RoomRepositories.kt
│   │   │                   ├── icons
│   │   │                   │   └── Cat2Icons.kt
│   │   │                   └── theme
│   │   │                       └── Theme.kt
│   │   └── desktopMain
│   │       └── kotlin
│   │           └── com
│   │               └── cat2
│   │                   └── core
│   │                       └── DesktopDatabase.kt
│   └── build.gradle.kts
├── docs
│   ├── CAMBIOS_FASE4.md
│   ├── CAMBIOS_FASE5.md
│   ├── CAMBIOS_FASE6.md
│   ├── CAMBIOS_FASE7.md
│   ├── CAMBIOS_FASE8.md
│   ├── COMPATIBILITY.md
│   ├── COMPILAR.md
│   ├── DEPENDENCIES.md
│   ├── FASE4_MOTOR.md
│   ├── FASE5_FUNCIONES_AVANZADAS.md
│   ├── FASE6_OPTIMIZACION.md
│   ├── INSTALAR.md
│   ├── PENDING.md
│   ├── SEGURIDAD.md
│   ├── SOLUCION_DE_PROBLEMAS.md
│   ├── TEST_LOG.md
│   └── VERIFICACION_FINAL.md
├── feature
│   ├── src
│   │   └── commonMain
│   │       └── kotlin
│   │           └── com
│   │               └── cat2
│   │                   └── feature
│   │                       ├── common
│   │                       │   ├── Common.kt
│   │                       │   └── SafeScope.kt
│   │                       ├── downloads
│   │                       │   ├── DownloadsScreen.kt
│   │                       │   ├── NewTransferController.kt
│   │                       │   └── NewTransferDialog.kt
│   │                       ├── history
│   │                       │   └── HistoryScreen.kt
│   │                       ├── home
│   │                       │   └── HomeScreen.kt
│   │                       ├── library
│   │                       │   └── LibraryScreen.kt
│   │                       ├── settings
│   │                       │   └── SettingsScreen.kt
│   │                       ├── stats
│   │                       │   └── StatsScreen.kt
│   │                       ├── AppServices.kt
│   │                       └── Destination.kt
│   └── build.gradle.kts
├── gradle
│   ├── wrapper
│   │   └── gradle-wrapper.properties
│   ├── libs.versions.toml
│   └── wrapper-info.txt
├── media-engine
│   ├── src
│   │   ├── commonMain
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── mediaengine
│   │   │                   ├── ArchiveOrgProvider.kt
│   │   │                   ├── DirectUrlProvider.kt
│   │   │                   ├── Errors.kt
│   │   │                   ├── FileVerifier.kt
│   │   │                   ├── FormatCatalog.kt
│   │   │                   ├── Http.kt
│   │   │                   ├── HttpMediaEngine.kt
│   │   │                   ├── LinkValidator.kt
│   │   │                   ├── MediaEngine.kt
│   │   │                   ├── MediaExtensions.kt
│   │   │                   ├── Policies.kt
│   │   │                   ├── Provider.kt
│   │   │                   ├── SourceAnalyzer.kt
│   │   │                   ├── SourceModels.kt
│   │   │                   ├── TransferFiles.kt
│   │   │                   └── TransferManager.kt
│   │   ├── commonTest
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── mediaengine
│   │   │                   └── PureLogicTest.kt
│   │   ├── desktopTest
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── mediaengine
│   │   │                   ├── DirectUrlProviderTest.kt
│   │   │                   ├── HttpMediaEngineTest.kt
│   │   │                   ├── TestSupport.kt
│   │   │                   └── TransferManagerTest.kt
│   │   └── jvmShared
│   │       └── kotlin
│   │           └── com
│   │               └── cat2
│   │                   └── mediaengine
│   │                       └── JvmAdapters.kt
│   └── build.gradle.kts
├── scripts
│   ├── __pycache__
│   │   └── preflight.cpython-312.pyc
│   ├── build-android.ps1
│   ├── build-android.sh
│   ├── build-windows.ps1
│   └── preflight.py
├── shared
│   ├── src
│   │   ├── commonMain
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── shared
│   │   │                   ├── logic
│   │   │                   │   ├── Formatters.kt
│   │   │                   │   ├── HistoryQuery.kt
│   │   │                   │   ├── LegacyDataCleaner.kt
│   │   │                   │   ├── LibraryQuery.kt
│   │   │                   │   ├── LogRedactor.kt
│   │   │                   │   └── StatsCalculator.kt
│   │   │                   ├── model
│   │   │                   │   └── Models.kt
│   │   │                   ├── platform
│   │   │                   │   ├── Platform.kt
│   │   │                   │   └── PlatformContracts.kt
│   │   │                   ├── repository
│   │   │                   │   └── Repositories.kt
│   │   │                   └── AppInfo.kt
│   │   ├── commonTest
│   │   │   └── kotlin
│   │   │       └── com
│   │   │           └── cat2
│   │   │               └── shared
│   │   │                   └── LogicTest.kt
│   │   └── jvmShared
│   │       └── kotlin
│   │           └── com
│   │               └── cat2
│   │                   └── shared
│   │                       ├── CrashLogger.kt
│   │                       └── Platform.jvm.kt
│   └── build.gradle.kts
├── tools
│   ├── deep_check.py
│   ├── find_duplicates.py
│   └── static_check.py
├── .gitignore
├── CHANGELOG.md
├── README.md
├── THIRD_PARTY_NOTICES.md
├── build.gradle.kts
├── gradle.properties
└── settings.gradle.kts
```
