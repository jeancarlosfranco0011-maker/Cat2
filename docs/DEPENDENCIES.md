# Dependencias de Cat2

La fase 4 añade **una** dependencia (kotlinx-serialization-json). El motor de transferencia, la verificación (`MessageDigest`)
y la red usan solo la biblioteca estándar de Java.

Solo se incluye lo necesario para esta fase. Todo se declara en `gradle/libs.versions.toml`.

| Dependencia | Módulo | Para qué | Licencia |
|---|---|---|---|
| Kotlin Multiplatform + plugin Compose | todos | Lenguaje y compilador | Apache-2.0 |
| Compose Multiplatform (runtime, foundation, ui, animation, material3) | core y superiores | Interfaz común Android/Windows | Apache-2.0 |
| Compose Desktop (`currentOs`) | composeApp (escritorio) | Ventana de Windows, empaquetado | Apache-2.0 |
| kotlinx-coroutines-core | shared | Concurrencia y flujos | Apache-2.0 |
| Room 3 (`room3-runtime`, compilador KSP, plugin Gradle) | core | Base de datos local multiplataforma | Apache-2.0 |
| kotlinx-serialization-json 1.9.0 (solo el árbol `JsonElement`, sin plugin) | media-engine | Leer la ficha JSON de Internet Archive | Apache-2.0 |
| AndroidX SQLite `sqlite-bundled` | core | SQLite incluido en la app (mismo motor en ambas plataformas) | Apache-2.0 (SQLite: dominio público) |
| KSP | core | Generación de código de Room | Apache-2.0 |
| androidx.activity:activity-compose | composeApp (Android), androidApp | Actividad Compose, selector de carpetas, gesto atrás | Apache-2.0 |
| Trayectorias de iconos tipo Feather | core (`Cat2Icons`) | Iconografía de línea consistente (las trayectorias se escribieron en código, sin dependencia) | MIT (Feather Icons) |

## Elegido a propósito para no incluir (todavía)

| Opción | Motivo |
|---|---|
| Koin / Hilt | La conexión manual en `ServicesFactory.kt` es suficiente y reduce riesgo. Se puede añadir después |
| Navigation Compose | Navegación propia (`Navigator`) basada en estado; evita una dependencia con versiones separadas |
| ViewModel de AndroidX | Los gestores viven fuera de la interfaz (repositorios y `DownloadTaskManager`) |
| Coil | No se cargan imágenes remotas |
| Ktor / OkHttp | El motor usa `HttpURLConnection` (JVM, igual en Android y Windows): cero dependencias y sin cambio de licencia |
| yt-dlp, FFmpeg, aria2, youtubedl-android | Motor de Seal: GPL y extractor genérico. No se incluye; ver `docs/FASE4_MOTOR.md` |
| Fuente tipográfica propia | Sin red no se pudo descargar; se usa la fuente sans-serif del sistema (ver `docs/PENDING.md`) |

## Relación con Seal

Cat2 no contiene código, recursos, nombre ni identidad visual de Seal. El análisis de la fase 1 se usó solo
como referencia de diseño. Si en el futuro se copia o adapta código de Seal (GPL-3.0), todo Cat2 pasaría a GPL-3.0.
