# Cambios de la fase 4 respecto a la base de la fase 2

Este proyecto parte de la base entregada en la fase 2 (la única que existe en mi entorno). Si tu fase 3 modificó
archivos, usa esta lista para fusionar los cambios: los marcados como **modificados** son los que pueden chocar.

## Archivos nuevos
- `androidApp/src/main/kotlin/com/cat2/app/TransferNotifications.kt`
- `androidApp/src/main/kotlin/com/cat2/app/TransferService.kt`
- `androidApp/src/main/res/drawable/ic_stat_cat2.xml`
- `docs/FASE4_MOTOR.md`
- `feature/src/commonMain/kotlin/com/cat2/feature/downloads/NewTransferController.kt`
- `feature/src/commonMain/kotlin/com/cat2/feature/downloads/NewTransferDialog.kt`
- `media-engine/src/androidMain/kotlin/com/cat2/mediaengine/JvmAdapters.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/ArchiveOrgProvider.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/DirectUrlProvider.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/Errors.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/FileVerifier.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/FormatCatalog.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/Http.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/HttpMediaEngine.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/MediaEngine.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/MediaExtensions.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/SourceAnalyzer.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/SourceModels.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/TransferFiles.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/TransferManager.kt`
- `media-engine/src/commonTest/kotlin/com/cat2/mediaengine/PureLogicTest.kt`
- `media-engine/src/desktopMain/kotlin/com/cat2/mediaengine/JvmAdapters.kt`
- `media-engine/src/desktopTest/kotlin/com/cat2/mediaengine/DirectUrlProviderTest.kt`
- `media-engine/src/desktopTest/kotlin/com/cat2/mediaengine/HttpMediaEngineTest.kt`
- `media-engine/src/desktopTest/kotlin/com/cat2/mediaengine/TestSupport.kt`
- `media-engine/src/desktopTest/kotlin/com/cat2/mediaengine/TransferManagerTest.kt`
- `shared/src/commonMain/kotlin/com/cat2/shared/logic/LegacyDataCleaner.kt`
- `tools/sync_jvm_sources.py`

## Archivos modificados
- `androidApp/src/main/AndroidManifest.xml`
- `androidApp/src/main/kotlin/com/cat2/app/Cat2Application.kt`
- `androidApp/src/main/kotlin/com/cat2/app/MainActivity.kt`
- `composeApp/build.gradle.kts`
- `composeApp/src/androidMain/kotlin/com/cat2/app/AndroidPlatform.kt`
- `composeApp/src/commonMain/kotlin/com/cat2/app/Cat2App.kt`
- `composeApp/src/commonMain/kotlin/com/cat2/app/ServicesFactory.kt`
- `composeApp/src/desktopMain/kotlin/com/cat2/app/DesktopPlatform.kt`
- `composeApp/src/desktopMain/kotlin/com/cat2/app/Main.kt`
- `core/src/commonMain/kotlin/com/cat2/core/data/AppDatabase.kt`
- `core/src/commonMain/kotlin/com/cat2/core/data/Entities.kt`
- `core/src/commonMain/kotlin/com/cat2/core/data/Mappers.kt`
- `feature/src/commonMain/kotlin/com/cat2/feature/AppServices.kt`
- `feature/src/commonMain/kotlin/com/cat2/feature/common/Common.kt`
- `feature/src/commonMain/kotlin/com/cat2/feature/downloads/DownloadsScreen.kt`
- `feature/src/commonMain/kotlin/com/cat2/feature/home/HomeScreen.kt`
- `feature/src/commonMain/kotlin/com/cat2/feature/library/LibraryScreen.kt`
- `feature/src/commonMain/kotlin/com/cat2/feature/settings/SettingsScreen.kt`
- `feature/src/commonMain/kotlin/com/cat2/feature/stats/StatsScreen.kt`
- `gradle/libs.versions.toml`
- `media-engine/build.gradle.kts`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/Provider.kt`
- `shared/src/androidMain/kotlin/com/cat2/shared/Platform.android.kt`
- `shared/src/commonMain/kotlin/com/cat2/shared/model/Models.kt`
- `shared/src/commonMain/kotlin/com/cat2/shared/platform/Platform.kt`
- `shared/src/desktopMain/kotlin/com/cat2/shared/Platform.desktop.kt`
- `tools/static_check.py`

## Archivos eliminados
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/DownloadTaskManager.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/Engine.kt`
- `media-engine/src/commonMain/kotlin/com/cat2/mediaengine/Simulated.kt`
- `shared/src/commonMain/kotlin/com/cat2/shared/logic/DemoDataService.kt`
