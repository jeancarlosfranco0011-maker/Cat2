# Fase 7: seguridad y estabilidad

Estado: **correcciones escritas, sin compilar ni ejecutar** (el entorno no tiene Gradle, compilador de Kotlin, red ni Android SDK).
Todo lo que sigue es resultado de revisar el código; **no se ha hecho ninguna prueba de seguridad en ejecución ni ningún análisis
de vulnerabilidades de dependencias**. Detalle en `docs/TEST_LOG.md`.

## Modelo de amenazas (resumen)

| Amenaza | Ejemplo |
|---|---|
| Enlace malicioso pegado por el usuario | Apunta al router o a un servicio de la red local, a un servidor de metadatos, lleva usuario y contraseña, o redirige a un destino interno |
| Servidor malicioso o comprometido | Nombres de archivo con `../`, caracteres que disfrazan la extensión, fichas enormes, respuestas HTML en vez de vídeo |
| Otras apps del dispositivo | Leen archivos parciales o la base de datos; copias de seguridad en la nube |
| Fallos | Disco lleno, permiso revocado, base de datos con errores, cierre a mitad de una copia |
| Fuga de datos | Títulos en la pantalla de bloqueo; URL con tokens en el registro de errores |

Fuera de alcance: dispositivo comprometido o con root, ataques físicos, vulnerabilidades en los reproductores que abran los archivos.

## Hallazgos y correcciones

| # | Hallazgo | Gravedad | Corrección |
|---|---|---|---|
| 1 | Las redirecciones HTTP se seguían automáticamente sin validar el destino, y ningún enlace se comprobaba contra direcciones locales (acceso a la red local, metadatos de nube) | Alta | `LinkValidator` (esquema, credenciales incrustadas, puertos, hosts locales o internos, IP privadas y formas numéricas raras) en el analizador, en el proveedor y **en cada salto** de redirección (máx. 5, sin bajar de https a http). El cliente además resuelve el DNS y rechaza direcciones internas |
| 2 | Enlaces con `usuario:clave@`, `file://`, `http://` o muy largos | Alta | Rechazados con mensaje claro |
| 3 | Nombres de archivo: caracteres invisibles o de dirección (p. ej. U+202E) podían disfrazar extensiones; nombres con punto inicial (ocultos); `..` | Media | `FileNames.sanitize` elimina caracteres de control, de formato y separadores; quita el punto inicial; colapsa `..`; solo reconoce extensiones cortas y alfanuméricas; evita nombres reservados de Windows |
| 4 | El destino final no se comprobaba como contenido en la carpeta elegida | Media | Comprobación de ruta canónica al publicar (también con enlaces simbólicos); la subcarpeta se sanea |
| 5 | `delete(path)` podía borrar cualquier ruta | Media | Solo borra dentro de la carpeta de parciales; el identificador de tarea no puede contener separadores |
| 6 | Publicación no atómica: un corte dejaba un archivo incompleto con el nombre final; en Android podía quedar un documento vacío en la carpeta del usuario | Media | Copia a archivo temporal y renombrado; en Android se borra el documento creado si la copia falla |
| 7 | Android con copia de seguridad activada: base de datos (historial, biblioteca) y parciales iban a la nube | Media | `allowBackup="false"`, `fullBackupContent="false"` y reglas de extracción de datos que excluyen todo |
| 8 | Parciales en el almacenamiento externo de la app (legible por otras apps en Android 10 e inferiores) | Media | Ahora en `filesDir/transfers` (privado); se borran los de versiones anteriores. En escritorio se restringe la carpeta al propietario |
| 9 | Fichas con miles de archivos construían miles de filas en el diálogo (bloqueo o ANR) | Media | Se limita a los 20 mejores vídeos y 10 audios; título y autoría acotados |
| 10 | Nombres de archivo de Internet Archive con `../` o rutas absolutas | Media | Se ignoran |
| 11 | Una excepción en una acción de la interfaz (p. ej. base de datos) cerraba la app | Media | `rememberSafeScope`: se registra y no se cierra. `enqueue` devuelve el error en lugar de lanzarlo |
| 12 | El servicio en primer plano podía cerrar la app si fallaba al arrancar | Media | Se pasa a primer plano en cuanto arranca, con todo protegido; ante un fallo se registra y se detiene |
| 13 | Mismo archivo guardado varias veces | Media | Se rechaza si ya está en la biblioteca (misma suma, o misma fuente y tamaño y el archivo sigue existiendo); si dos transferencias terminan a la vez con el mismo contenido solo se guarda una (publicación serializada) |
| 14 | Se aceptaban formatos arbitrarios en el encolado | Media | Solo contenedores multimedia conocidos; nunca ejecutables ni scripts |
| 15 | Registro de errores podía contener tokens de URL | Baja | `LogRedactor` oculta credenciales y consultas de las URL antes de escribir |
| 16 | Notificaciones mostraban títulos con el dispositivo bloqueado | Baja | Visibilidad privada con versión pública genérica |
| 17 | El historial crecía sin límite | Baja | Se conservan los 5000 eventos más recientes |
| 18 | Carpeta de destino elegida en una ubicación protegida (Windows: sistema, Archivos de programa, datos de Cat2) | Media | No se admite; se usa la predeterminada y Configuración avisa |
| 19 | CI con permisos amplios | Baja | `permissions: contents: read` en el flujo de GitHub Actions; `dependabot.yml` para dependencias y acciones |
| 20 | **Error de mis pruebas de la fase 5**: tres transferencias con la misma URL ahora serían rechazadas como duplicadas | (pruebas) | Corregido en `respectsConcurrencyLimit` |

## Permisos, DRM y restricciones de plataforma

- **Android**: solo `INTERNET`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_DATA_SYNC`. Sin permisos de almacenamiento (se escribe en la
  carpeta de la app o en la elegida con el selector del sistema). Sin tráfico sin cifrar. Solo la actividad principal es exportable; el servicio no.
- **Windows**: instalación por usuario (sin administrador); sin cambios de seguridad del sistema.
- **DRM y acceso**: Cat2 no descifra nada ni usa credenciales o cookies. Rechaza manifiestos HLS/DASH, páginas HTML, 401/403 (acceso restringido) y elementos
  de Internet Archive con préstamo u ocultos. Un archivo cifrado que se descargara tal cual no sería reproducible; Cat2 no lo detecta ni lo trata de forma especial.
- **Autorización**: en enlaces directos la base de autorización la **declara el usuario**; Cat2 no puede comprobarla.

## Dependencias

| Dependencia | Versión | Notas |
|---|---|---|
| Kotlin, Compose Multiplatform, AGP, Gradle, KSP | 2.4.21 · 1.11.1 · 9.5.0 · 9.6.0 · 2.3.12 | Herramientas de compilación |
| Room 3 + `sqlite-bundled` | 3.0.3 · 2.6.2 | SQLite incluido en la app: sus correcciones llegan al actualizar esta dependencia |
| kotlinx-coroutines · kotlinx-serialization-json | 1.10.2 · 1.9.0 | Versiones mínimas conocidas; Gradle puede resolver una superior |
| activity-compose | 1.10.1 | Versión mínima conocida |
| Red y archivos | `HttpURLConnection`, `MessageDigest` (JDK/Android) | Sin dependencias de terceros: menor superficie |

**No se ha ejecutado ningún análisis de vulnerabilidades** (sin red). No se afirma que las versiones estén libres de CVE. Para hacerlo en una máquina con red:

1. `gradle dependencies` y revisar las versiones resueltas de cada módulo.
2. Generar la verificación de integridad: `gradle --write-verification-metadata sha256 help` y confirmar `gradle/verification-metadata.xml` en el repositorio.
3. Analizar con OSV-Scanner o el plugin OWASP Dependency-Check de Gradle.
4. Activar Dependabot (el archivo `.github/dependabot.yml` ya está incluido) y revisar sus avisos.
5. Actualizar a las versiones estables más recientes antes de publicar.

## Riesgos residuales (no resueltos)

- **DNS rebinding**: el DNS se comprueba antes de conectar, pero el sistema vuelve a resolver al abrir la conexión. Un servidor malicioso podría responder distinto la segunda vez. Mitigación completa: conectar por IP (complica TLS).
- **Datos en reposo sin cifrado propio**: la base de datos y los archivos dependen del cifrado del dispositivo (Android) o del perfil/BitLocker (Windows).
- **Sin bloqueo de la app** ni protección de la biblioteca con PIN o biometría.
- **Autoridades de certificación del usuario** (Android): se confía en las instaladas por el usuario (compatible con redes corporativas); no hay fijación de certificados.
- **Base de datos corrupta**: la interfaz muestra el error con "Reintentar", pero no hay recuperación automática (renombrar y recrear).
- **Instalador de Windows y APK de depuración sin firmar**.
- **Los archivos descargados** se guardan tal cual: no se analizan en busca de malware.
