# Instalar Cat2

> Estas instrucciones describen el resultado esperado. **Los instaladores no se han generado ni probado todavía** (ver `docs/VERIFICACION_FINAL.md`).

## Android

**Requisitos**: Android 8.0 (API 26) o superior.

1. Copia `Cat2-1.0.0-release.apk` (o `-debug.apk`) al teléfono.
2. Ábrelo desde el administrador de archivos. Si Android lo pide, permite **instalar apps de esta fuente** para esa aplicación
   (Ajustes → Aplicaciones → Acceso especial → Instalar apps desconocidas).
3. Pulsa **Instalar** y luego **Abrir**.

Con el móvil conectado por USB y la depuración USB activada: `adb install -r Cat2-1.0.0-debug.apk`.

**Primer uso**
- Al iniciar la primera transferencia, Android 13 o superior pide permiso de **notificaciones** (para ver el progreso). Se puede denegar: Cat2 funciona igual, sin avisos.
- Los archivos se guardan por defecto en la carpeta propia de la app (**Memoria interna · Cat2**). Para elegir otra carpeta: Configuración → Cambiar carpeta.
  Cat2 no pide permisos de almacenamiento.

**Actualizar**: instala el APK nuevo encima. Debe estar firmado con **la misma clave** que el instalado; si no, Android lo rechazará
("App no instalada"): desinstala antes (se perderán el historial y la biblioteca; los archivos guardados en una carpeta elegida se conservan).

**Verificar la descarga** (opcional): compara `sha256sum Cat2-1.0.0-release.apk` con `SHA256SUMS-android.txt`.

## Windows

**Requisitos**: Windows 10 u 11 de 64 bits. No hace falta Java (el instalador lo incluye) ni ser administrador (instalación por usuario).

1. Ejecuta `Cat2-1.0.0.exe`.
2. Como el instalador **no está firmado**, SmartScreen puede mostrar "Windows protegió su PC": pulsa **Más información → Ejecutar de todas formas**
   (solo si has obtenido el archivo de una fuente de confianza y la suma SHA-256 coincide).
3. Sigue el asistente (puedes elegir la carpeta de instalación). Se crea un acceso directo en el menú Inicio.

**Datos**: base de datos y registro en `%APPDATA%\Cat2`; descargas por defecto en `%USERPROFILE%\Downloads\Cat2`.

**Primer uso**: añade una fuente en Descargas → Añadir (ver `README.md`). Al cerrar la ventana con transferencias activas, Cat2 pide confirmación y las pausa.

**Actualizar**: ejecuta el instalador nuevo; actualiza sobre el anterior y conserva los datos.

**Desinstalar**: Configuración de Windows → Aplicaciones → Cat2 → Desinstalar. Los datos de `%APPDATA%\Cat2` y las descargas no se borran
automáticamente; elimínalos a mano si quieres.

**Verificar la descarga** (opcional, PowerShell): `Get-FileHash .\Cat2-1.0.0.exe -Algorithm SHA256` y compáralo con `SHA256SUMS-windows.txt`.

**Sin instalador**: `gradle :composeApp:createDistributable` genera una carpeta con `Cat2.exe` que se puede ejecutar directamente.
