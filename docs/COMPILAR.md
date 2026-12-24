# Cómo generar el APK y el instalador de Windows

> **Estado**: estos pasos **no se han podido ejecutar** en el entorno donde se escribió Cat2 (sin Gradle, Android SDK ni red).
> Son las instrucciones para hacerlo en tu máquina. Si algún paso falla, consulta `docs/SOLUCION_DE_PROBLEMAS.md`.

## 1. Requisitos

| Para | Necesitas |
|---|---|
| Ambos | JDK 21 completo (Temurin), Git, Python 3 (para las comprobaciones previas), Gradle 9.6.0 o Android Studio reciente |
| APK | Android SDK con plataforma 36 y build-tools (Android Studio los instala) |
| Instalador de Windows | Windows 10/11 de 64 bits y [WiX Toolset 3.x](https://wixtoolset.org/) en el PATH |

## 2. Preparación (una sola vez)

```bash
gradle wrapper --gradle-version 9.6.0                      # crea gradlew y gradle-wrapper.jar
echo "sdk.dir=/ruta/al/Android/Sdk" > local.properties    # Windows: sdk.dir=C\:\\Users\\tu\\AppData\\Local\\Android\\Sdk
python3 scripts/preflight.py all                           # indica qué falta y cómo solucionarlo
```

## 3. Android: APK

```bash
scripts/build-android.sh            # Linux/macOS (Git Bash en Windows)
.\scripts\build-android.ps1         # PowerShell
```

Resultado en `dist/android/`:
- `Cat2-1.0.0-debug.apk`: **instalable** (firmado con la clave de depuración). Sirve para probar y para uso personal.
- `Cat2-1.0.0-release.apk`: solo si defines tu clave de firma (abajo). Un APK de release **sin firmar no se puede instalar**.
- `SHA256SUMS-android.txt`: sumas de comprobación.

Comando equivalente: `gradle :androidApp:assembleDebug` (sale en `androidApp/build/outputs/apk/debug/`).

### Firma de release (recomendado para distribuir)

```bash
keytool -genkeypair -v -keystore cat2-release.keystore -alias cat2 -keyalg RSA -keysize 4096 -validity 10000
export CAT2_KEYSTORE=/ruta/cat2-release.keystore CAT2_KEYSTORE_PASSWORD=... CAT2_KEY_ALIAS=cat2 CAT2_KEY_PASSWORD=...
scripts/build-android.sh
```
**Guarda el archivo `.keystore` y sus contraseñas en un lugar seguro y no lo subas al repositorio**: sin esa clave no podrás publicar actualizaciones que se instalen sobre la versión anterior.

## 4. Windows: instalador

```powershell
.\scripts\build-windows.ps1
```

Resultado en `dist\windows\`: `Cat2-1.0.0.exe` (y `.msi` si WiX lo permite) y `SHA256SUMS-windows.txt`.
Comando equivalente: `gradle :composeApp:packageExe` (sale en `composeApp\build\compose\binaries\main\exe\`).
Sin instalador (carpeta ejecutable): `gradle :composeApp:createDistributable`. Para ejecutar sin instalar: `gradle :composeApp:run`.

## 5. Con GitHub Actions

`.github/workflows/build.yml` genera ambos archivos en cada subida a `main` y los publica como artefactos. Si subes una etiqueta `v1.0.0`,
también crea una versión (release) con los archivos. Para firmar el APK de release añade estos secretos al repositorio:
`CAT2_KEYSTORE_BASE64` (el keystore en base64), `CAT2_KEYSTORE_PASSWORD`, `CAT2_KEY_ALIAS`, `CAT2_KEY_PASSWORD`.

## 6. Cambiar la versión

Edita solo `gradle.properties` (`cat2.versionName`, formato `X.Y.Z` con X ≥ 1, y `cat2.versionCode`, un entero mayor que el anterior) y
`AppInfo.VERSION` en `shared/.../AppInfo.kt`. `python3 tools/static_check.py` comprueba que coincidan.

## 7. Iconos y datos de la aplicación

| Dato | Dónde |
|---|---|
| Nombre | `androidApp/src/main/res/values/strings.xml` (`app_name`) · `packageName` en `composeApp/build.gradle.kts` |
| Icono de Android (adaptable y monocromo) | `androidApp/src/main/res/drawable/ic_launcher_foreground.xml`, `mipmap-anydpi-v26/` |
| Icono de Windows | `branding/cat2.ico` (generado con `python3 branding/generate_icons.py`) |
| Icono de la ventana y bandeja | `Cat2LogoPainter` y `DesktopNotifier` (mismo dibujo del logotipo) |
| Identificador de Android | `com.cat2.app` |
| Identificador de actualización de Windows | `upgradeUuid` en `composeApp/build.gradle.kts` (**no lo cambies** o las versiones nuevas no actualizarán a las anteriores) |
| Editor, copyright | `vendor` y `copyright` en `composeApp/build.gradle.kts` |
