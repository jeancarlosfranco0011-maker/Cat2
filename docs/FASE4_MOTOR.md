# Fase 4: motor multimedia de Cat2

## 1. Investigación del motor de Seal

### Arquitectura
Seal no descarga por sí misma. Es una interfaz que dirige a **yt-dlp** a través de la librería
`youtubedl-android` (en Seal, el fork `io.github.junkfood02.youtubedl-android` 0.17.3, con tres artefactos:
`library`, `ffmpeg` y `aria2c`).

```
Seal (UI Compose) → DownloadUtil (arma las opciones) → YoutubeDL.execute()
   → proceso hijo: CPython embebido + yt-dlp (extractores "lazy")
        → FFmpeg (unir pistas, extraer audio, miniaturas, metadatos)
        → aria2c (descarga multiconexión, opcional)
   → callback de progreso (se interpreta la salida de yt-dlp) → estado de la tarea → notificación
```

- yt-dlp resuelve la página de cada sitio ("extractores") y decide qué archivos bajar; el motor de Seal es, por tanto,
  un extractor genérico para miles de sitios, no un cliente de una fuente concreta.
- La app empaqueta binarios nativos por ABI (`extractNativeLibs="true"`, `jniLibs.useLegacyPackaging`, divisiones por ABI).
- yt-dlp se actualiza desde la propia app (canal estable o nocturno), porque los extractores dejan de funcionar cuando
  los sitios cambian.
- La cancelación se hace matando el proceso por identificador de tarea.

### Licencias (resumen; verificar siempre las versiones concretas antes de distribuir)

| Componente | Licencia | Efecto para Cat2 |
|---|---|---|
| Seal (código) | GPL-3.0, más una cláusula del README que prohíbe usar su nombre en derivados | Copiar o adaptar código obliga a publicar Cat2 completo bajo GPL-3.0 |
| youtubedl-android | GPL-3.0 | Enlazarla dentro de la app convierte el conjunto en GPL-3.0 |
| yt-dlp (código fuente, PyPI) | Unlicense (dominio público) | Sin restricciones |
| yt-dlp (ejecutables independientes, p. ej. `yt-dlp.exe`) | El proyecto indica que incluyen código GPLv3+ y que el conjunto es GPLv3+ | Redistribuirlos en el instalador de Windows implica cumplir la GPL |
| FFmpeg | LGPL-2.1+ o GPL-2+ según la compilación (Seal lo acredita como GPL v2) | Redistribuir un FFmpeg GPL arrastra obligaciones GPL |
| aria2 | GPL-2.0 o posterior | Igual que FFmpeg |
| CPython | PSF | Permisiva; hay que conservar el aviso |
| QuickJS (en versiones recientes de la librería) | MIT | Permisiva |

### Compatibilidad

- **Android**: viable con `youtubedl-android` (Python y FFmpeg empaquetados; unos 30 MB por ABI según su documentación).
- **Windows**: la librería no existe para escritorio. Habría que empaquetar `yt-dlp.exe` y `ffmpeg.exe` y lanzarlos como
  procesos, gestionando su actualización. Los ejecutables sin firmar suelen provocar falsos positivos de antivirus.
- Compartir el motor entre ambas plataformas exigiría dos adaptadores distintos (JNI/librería en Android, procesos en Windows).

### Limitaciones técnicas

- Fragilidad: cada cambio de un sitio puede romper su extractor; hace falta un canal de actualización continuo.
- Es un extractor genérico: no sabe si el contenido está autorizado. Puede alcanzar contenido restringido si se le dan
  cookies o credenciales (Seal incluye perfiles de cookies y un WebView de inicio de sesión).
- Peso del instalador (Python + FFmpeg) y complejidad de procesos externos (cancelación, salida de texto como protocolo).
- Políticas de tiendas: Google Play no admite aplicaciones que descarguen de servicios como YouTube sin autorización.
- Android 14/15: los servicios en primer plano de tipo `dataSync` exigen permiso específico y tienen límite de tiempo.

### Requisitos de distribución si se usara ese motor

1. Publicar el código fuente completo correspondiente de Cat2 bajo GPL-3.0 (o compatible) junto a cada APK/EXE.
2. Incluir los avisos y textos de licencia de cada componente (pantalla de licencias de código abierto).
3. No añadir restricciones adicionales a los destinatarios.
4. Cumplir las licencias de FFmpeg/aria2 (ofrecer su código fuente si se redistribuyen binarios).
5. Revisar las políticas de la tienda (Google Play) y firmar el instalador de Windows.

### Decisión

**No se copia ni se incluye el motor de Seal.** Esa decisión de licencia (GPL-3.0 para todo Cat2) es del propietario del
proyecto y sigue pendiente. Mientras tanto, Cat2 usa un motor propio, sin dependencias de licencia copyleft, que funciona
igual en Android y Windows:

- Transferencia HTTP(S) de archivos con reanudación, progreso, cancelación y verificación.
- Proveedores de fuentes **autorizadas por su propia ficha o por declaración del usuario**.

La interfaz `MediaEngine` permite añadir más adelante un motor basado en yt-dlp como **módulo opcional y aislado**
(`engines:ytdlp`), con las mismas reglas de autorización, si el propietario decide aceptar la licencia GPL.

## 2. Arquitectura implementada

| Componente solicitado | Clase | Módulo | Plataforma |
|---|---|---|---|
| MediaEngine | `MediaEngine` (interfaz) y `HttpMediaEngine` | media-engine | Común (usa `HttpFetcher` y `TransferFiles`) |
| SourceAnalyzer | `SourceAnalyzer` | media-engine | Común |
| ProviderRegistry | `ProviderRegistry`, `ArchiveOrgProvider`, `DirectUrlProvider` | media-engine | Común |
| FormatCatalog | `FormatCatalog`, `QualityPreference` | media-engine | Común |
| TransferManager | `TransferManager` | media-engine | Común |
| FileVerifier | `FileVerifier`, `MediaSignature` | media-engine | Común (el hash lo calcula `TransferFiles`) |
| ErrorHandler | `ErrorHandler`, `Cat2Error`, `ErrorCode` | media-engine | Común |

Adaptadores específicos (interfaces comunes, implementaciones por plataforma):

| Interfaz común | Android | Windows |
|---|---|---|
| `HttpFetcher` | `JvmHttpFetcher` (HttpURLConnection) | `JvmHttpFetcher` (misma fuente) |
| `TransferFiles` | `AndroidTransferFiles`: parciales en la carpeta de la app; publica en carpeta propia o con SAF (`content://`) | `DesktopTransferFiles`: parciales en `%APPDATA%\Cat2\transfers`; publica con `java.io` |
| `FolderPicker`, `StorageInfoProvider` | Selector del sistema (SAF), memoria interna de la app | Diálogo de carpetas, `Descargas\Cat2` |
| Progreso y avisos (observan `activeSummary` y `events`) | `TransferService` en primer plano (dataSync) + notificaciones con acción "Pausar todo" | Icono en la bandeja del sistema con avisos; confirmación al cerrar con transferencias activas |
| `NotificationPermission` | Pide `POST_NOTIFICATIONS` (Android 13+) al iniciar la primera transferencia | No aplica |

Flujo:

```
URL → SourceAnalyzer → ProviderRegistry → proveedor.analyze() → SourceInfo (licencia, formatos, tamaños)
   → usuario elige calidad/formato (FormatCatalog) → TransferManager.enqueue()
   → HttpMediaEngine (Range, progreso, cancelación) → archivo parcial
   → FileVerifier (tamaño, firma, suma SHA-1/MD5/SHA-256) → TransferFiles.publish() → biblioteca + historial
```

La interfaz (`feature`) solo conoce `SourceAnalyzer`, `TransferManager` y los repositorios; el motor no conoce la interfaz.

### Política de contenido autorizado (aplicada en código)

- **Internet Archive**: se acepta únicamente si la ficha declara licencia Creative Commons, dominio público o
  "sin copyright"; se rechazan elementos con acceso restringido (préstamo, ocultos) y archivos privados.
- **Enlaces directos**: exigen que la persona declare la base de autorización (propio, con licencia, dominio público);
  solo https; se rechazan páginas HTML, manifiestos HLS/DASH y respuestas JSON.
- Sin credenciales, cookies ni inicio de sesión: un 401/403 se informa como "acceso restringido" y no se reintenta.
- Sin DRM: no hay descifrado ni manifiestos de streaming.
- El archivo solo llega a la biblioteca si supera la verificación.

## 3. Fuentes de prueba autorizadas

| Fuente | Cómo usarla | Autorización |
|---|---|---|
| Big Buck Bunny (Blender Foundation), enlace directo `https://download.blender.org/peach/bigbuckbunny_movies/BigBuckBunny_320x180.mp4` | Descargas → Añadir → pegar el enlace → "Con licencia" | Creative Commons Attribution 3.0 (la web del proyecto lo indica). Comprobar que el enlace sigue activo |
| Cualquier elemento de Internet Archive de audio o vídeo con licencia abierta | Pegar `https://archive.org/details/<identificador>` | La ficha debe mostrar una licencia Creative Commons o dominio público; Cat2 lo valida y lo rechaza si no |
| Servidor local de las pruebas automáticas | Se levanta solo al ejecutar `gradle :media-engine:desktopTest` | Contenido sintético propio |

Para encontrar elementos con licencia abierta en Internet Archive se puede buscar con la consulta
`licenseurl:(*creativecommons.org*) AND mediatype:movies` en la búsqueda avanzada.
