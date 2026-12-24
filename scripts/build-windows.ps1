# Genera el instalador de Windows de Cat2. Uso (PowerShell): .\scripts\build-windows.ps1
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
$gradle = if ((Test-Path ".\gradlew.bat") -and (Test-Path ".\gradle\wrapper\gradle-wrapper.jar")) { ".\gradlew.bat" } else { "gradle" }

python scripts/preflight.py windows
if ($LASTEXITCODE -ne 0) { throw "Faltan requisitos (ver arriba)." }

$version = (Select-String -Path gradle.properties -Pattern '^cat2.versionName=(.+)$').Matches[0].Groups[1].Value
New-Item -ItemType Directory -Force dist\windows | Out-Null

Write-Host ">> Pruebas de la lógica común"
& $gradle ":shared:desktopTest" ":media-engine:desktopTest"
if ($LASTEXITCODE -ne 0) { throw "Fallaron las pruebas." }

Write-Host ">> Instalador EXE"
& $gradle ":composeApp:packageExe"
if ($LASTEXITCODE -ne 0) { throw "Falló la generación del EXE." }
Copy-Item composeApp\build\compose\binaries\main\exe\*.exe "dist\windows\Cat2-$version.exe"

Write-Host ">> Instalador MSI (opcional)"
& $gradle ":composeApp:packageMsi"
if ($LASTEXITCODE -eq 0) { Copy-Item composeApp\build\compose\binaries\main\msi\*.msi "dist\windows\Cat2-$version.msi" }

Get-ChildItem dist\windows\* -Include *.exe,*.msi | ForEach-Object {
    "{0}  {1}" -f (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower(), $_.Name
} | Set-Content dist\windows\SHA256SUMS-windows.txt
Get-Content dist\windows\SHA256SUMS-windows.txt
Write-Host "Listo: dist\windows\"
