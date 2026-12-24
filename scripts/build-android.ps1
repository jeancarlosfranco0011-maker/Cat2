# Genera el APK de Cat2 desde Windows. Uso (PowerShell): .\scripts\build-android.ps1
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
$gradle = if ((Test-Path ".\gradlew.bat") -and (Test-Path ".\gradle\wrapper\gradle-wrapper.jar")) { ".\gradlew.bat" } else { "gradle" }

python scripts/preflight.py android
if ($LASTEXITCODE -ne 0) { throw "Faltan requisitos (ver arriba)." }

$version = (Select-String -Path gradle.properties -Pattern '^cat2.versionName=(.+)$').Matches[0].Groups[1].Value
New-Item -ItemType Directory -Force dist\android | Out-Null

& $gradle ":shared:desktopTest" ":media-engine:desktopTest"
if ($LASTEXITCODE -ne 0) { throw "Fallaron las pruebas." }
& $gradle ":androidApp:assembleDebug"
if ($LASTEXITCODE -ne 0) { throw "Falló el APK de depuración." }
Copy-Item androidApp\build\outputs\apk\debug\*.apk "dist\android\Cat2-$version-debug.apk"

if ($env:CAT2_KEYSTORE) {
    & $gradle ":androidApp:assembleRelease"
    if ($LASTEXITCODE -ne 0) { throw "Falló el APK de release." }
    Copy-Item androidApp\build\outputs\apk\release\*.apk "dist\android\Cat2-$version-release.apk"
}
Get-ChildItem dist\android\*.apk | ForEach-Object {
    "{0}  {1}" -f (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower(), $_.Name
} | Set-Content dist\android\SHA256SUMS-android.txt
Get-Content dist\android\SHA256SUMS-android.txt
Write-Host "Listo: dist\android\"
