# Registro de pruebas

## FASE 8 (compilación final): resultado

**No se generó ningún APK ni instalador. La fase 8 NO está terminada.** El entorno de desarrollo no puede compilar. Salida real de
`python3 scripts/preflight.py all` ejecutado allí:

```
[OK]     Java 21                      [OK] jpackage disponible
[OK]     tools/static_check.py y tools/deep_check.py sin hallazgos
[AVISO]  El instalador EXE/MSI solo se genera en Windows
[FALTA]  No hay Gradle ni wrapper
[FALTA]  No se encuentra el SDK de Android
```

| Paso solicitado | Estado | Motivo |
|---|---|---|
| 1. Generar el APK | **NO REALIZADO** | Sin Gradle ni Android SDK, sin red para descargar dependencias |
| 2. Generar el instalador de Windows | **NO REALIZADO** | Sin Gradle; además requiere Windows y WiX |
| 3. Iconos y datos de la aplicación | Configurados, sin verificar en un dispositivo | Versión 1.0.0 unificada, nombre, icono adaptable y monocromo de Android, `cat2.ico`, copyright, UUID de actualización |
| 4. Verificar la instalación | **NO REALIZADO** | No hay archivos que instalar |
| 5. Comprobar las funciones | **NO REALIZADO** | Nada se ha ejecutado |
| 6. Corregir errores de compilación | Parcial: solo detección estática | No hay compilador. Ver abajo |
| 7. Versión final y documentación | Documentación lista; versión **no** final | `docs/COMPILAR.md`, `INSTALAR.md`, `SOLUCION_DE_PROBLEMAS.md`, `VERIFICACION_FINAL.md`, `CHANGELOG.md` |

### Lo que sí se hizo en la fase 8

- **Revisión ampliada** (`tools/deep_check.py`): detecta importaciones de Compose, corrutinas, pruebas y símbolos del proyecto que faltan, delegados `by` sin
  `getValue/setValue`, `.dp/.sp` sin importar, y llamadas a constructores o funciones del proyecto con argumentos de más, de menos o con nombres inexistentes.
  Resultado sobre los 73 archivos Kotlin: **sin hallazgos reales** (los falsos positivos de la primera versión del verificador se corrigieron en el verificador, no en el código).
- **Prueba del verificador**: se sembraron 5 errores en una copia (un `import` de Compose, un argumento inexistente, un símbolo sin importar, un argumento obligatorio
  que faltaba y un `.dp` sin importar) y el verificador detectó los 5.
- **Límite**: este verificador **no comprueba tipos, firmas de la API de Compose/Room/Android ni coincidencia de versiones**. Que no encuentre errores **no** significa que
  compile; la primera compilación real probablemente mostrará errores (los más probables están en `docs/SOLUCION_DE_PROBLEMAS.md`).
- Coherencia de versión comprobada automáticamente (`gradle.properties`, `AppInfo.VERSION`, Android y Windows leen la misma).
- Scripts de compilación (`scripts/`) y flujo de GitHub Actions con pruebas, sumas de comprobación y publicación. La sintaxis de `.sh`, `preflight.py` y los YAML se comprobó;
  **los `.ps1` no se pudieron comprobar** (no hay PowerShell) y **ningún script se ha ejecutado de extremo a extremo**.

La lista de comprobaciones para completar está en `docs/VERIFICACION_FINAL.md`.

---

## FASE 7 (seguridad y estabilidad): resultado

| Comprobación | Estado |
|---|---|
| Compilación y pruebas en Android | **NO EJECUTADAS** (sin Gradle, Android SDK ni red) |
| Compilación y pruebas en Windows | **NO EJECUTADAS** |
| Pruebas automáticas (94 en total: 32 comunes del motor + 55 de escritorio del motor + 7 de `shared`) | **ESCRITAS, NO EJECUTADAS** |
| Pruebas de seguridad en ejecución (enlaces, redirecciones, copias de seguridad, permisos) | **NO REALIZADAS** |
| Análisis de vulnerabilidades de dependencias | **NO REALIZADO** (sin red; ver `docs/SEGURIDAD.md`) |
| `tools/static_check.py` y `tools/find_duplicates.py` | Correctos (solo comprueban estructura, no tipos ni API) |

**La fase 7 no se declara terminada**: las correcciones están escritas pero ninguna se ha ejecutado ni verificado.

Revisión de mis propias pruebas antes de entregar (sin ejecutarlas): encontré y corregí dos expectativas erróneas (el saneado de `../../etc/passwd` y la
extensión de nombres raros) y un error de la fase 5 (`respectsConcurrencyLimit` enviaba tres transferencias con la misma URL, que ahora se rechazan como duplicadas).

Pruebas nuevas de la fase 7:
- `LinkValidatorTest`: esquemas, credenciales, caracteres, 20 direcciones locales o internas, puertos.
- `FileNameSecurityTest`: caracteres de dirección e invisibles, rutas, nombres ocultos y reservados.
- `NetworkSecurityTest` (servidor local): política estricta no conecta, redirecciones seguidas y validadas, bucles, redirección a `file://`.
- `FileSafetyTest`: borrado solo en la carpeta de parciales, identificador sin escape, publicación contenida y sin temporales, `fileExists`.
- `ArchiveOrgLimitsTest`: listas enormes acotadas y nombres con `../` ignorados.
- `TransferManagerTest`: duplicado en biblioteca, nueva descarga tras borrar el archivo, mismo contenido a la vez guardado una vez, formatos ejecutables rechazados, historial acotado.
- `LogicTest`: ocultación de credenciales y tokens en el registro.

Lista manual de seguridad y estabilidad (Android y Windows):
- [ ] Enlaces rechazados con mensaje claro: `https://localhost/a.mp4`, `https://192.168.1.1/a.mp4`, `https://usuario:clave@sitio.com/a.mp4`, `http://...`, `file:///...`
- [ ] Un enlace que redirige a una dirección local no se sigue (probar con un servicio propio)
- [ ] Nombre con caracteres de dirección o `../` se guarda con un nombre seguro dentro de la carpeta elegida
- [ ] Cortar la app (forzar cierre) a mitad de la copia final: no queda archivo incompleto con el nombre final ni documento vacío
- [ ] Android: `adb shell dumpsys backup` no incluye `com.cat2.app`; sin copias en la nube
- [ ] Android: `run-as com.cat2.app ls files/transfers` muestra los parciales; no hay parciales en el almacenamiento externo
- [ ] Android: con el dispositivo bloqueado la notificación no muestra el título del archivo
- [ ] Android: revocar el permiso de la carpeta elegida → aviso en Configuración y la transferencia siguiente va a la predeterminada
- [ ] Windows: elegir `C:\Windows` o `C:\Program Files` como destino → aviso y se usa la predeterminada
- [ ] Elemento de Internet Archive con cientos de archivos: el diálogo abre sin bloquearse y muestra como máximo 30 formatos
- [ ] Añadir dos veces el mismo archivo: la segunda vez se rechaza y no usa la red
- [ ] Provocar un error en base de datos (borrar `cat2.db` con la app abierta): no se cierra, se registra en `cat2.log` y aparece "Reintentar"
- [ ] `cat2.log` no contiene `token=` ni contraseñas de enlaces de prueba
- [ ] Revisar las dependencias con la lista de `docs/SEGURIDAD.md`

---

## FASE 5 (funciones avanzadas): resultado

| Comprobación | Estado |
|---|---|
| Compilación y pruebas en Android | **NO EJECUTADAS** (sin Gradle, Android SDK ni red) |
| Compilación y pruebas en Windows | **NO EJECUTADAS** |
| Pruebas automáticas (72 en total: 24 comunes de motor + 42 de escritorio del motor + 6 de `shared`) | **ESCRITAS, NO EJECUTADAS** |
| `tools/static_check.py` y `tools/find_duplicates.py` | Correctos (solo comprueban estructura, no tipos ni API) |

**La fase 5 no se declara terminada**: ninguna función se ha ejecutado. Hay código para todas, pero ninguna está verificada.

Pruebas nuevas de la fase 5: reintentos que se recuperan, reintentos que se agotan, errores permanentes sin reintento, reintentos
desactivados, reinicio del contador al reintentar a mano, duplicados rechazados, organización en subcarpetas, velocidad en vivo y
velocidad media en el historial, políticas de reintento y de organización, estadísticas ampliadas, filtros y agrupación del historial.

Lista manual de la fase 5 (Android y Windows):
- [ ] Cortar la red a mitad: la tarea pasa a *Reintentando* con cuenta atrás, y al volver la red completa sin empezar de cero
- [ ] Agotar los reintentos: queda *Error* con el motivo y una sola entrada en el historial
- [ ] 404 o acceso restringido: falla a la primera, sin reintentos
- [ ] Desactivar reintentos automáticos en Configuración: un error temporal deja la tarea en *Error*
- [ ] Pausar una tarea que espera para reintentar; reanudar; cancelar
- [ ] Añadir dos veces el mismo enlace: la segunda se rechaza con un mensaje claro
- [ ] Organización por tipo/fuente/mes: los archivos nuevos aparecen en la subcarpeta correcta (también en una carpeta elegida con el selector de Android)
- [ ] La cabecera de Descargas muestra la velocidad total con varias transferencias activas
- [ ] Historial: buscar, filtrar por resultado, ver grupos Hoy/Ayer; velocidad media en las completadas
- [ ] Estadísticas: nuevas cifras coherentes con el historial
- [ ] Provocar un error inesperado y comprobar que se escribe en `cat2.log` (ruta en Configuración → Acerca de)
- [ ] Actualizar desde una instalación anterior: la migración 2→3 conserva descargas, biblioteca e historial

---

## FASE 6 (optimización): resultado

| Comprobación | Estado |
|---|---|
| Compilación y pruebas en Android | **NO EJECUTADAS** (sin Gradle, Android SDK ni red) |
| Compilación y pruebas en Windows | **NO EJECUTADAS** |
| Pruebas automáticas (ahora 59: 21 comunes + 34 de escritorio + 4 de `shared`) | **ESCRITAS, NO EJECUTADAS** |
| Mediciones de velocidad, memoria y batería | **NO REALIZADAS** |
| `tools/static_check.py` (llaves, imports, expect/actual, XML, módulos, sin duplicados JVM) | Correcto |
| `tools/find_duplicates.py` | Solo coincide entidad/modelo (intencionado) |

**La fase 6 no se declara terminada**: no hay verificación en ninguna plataforma.

Pruebas añadidas en la fase 6 (`TransferManagerTest`): limpieza de parciales huérfanos, carpeta elegida no utilizable con retroceso a la
predeterminada, uso de la carpeta elegida, historial con una entrada por resultado.

Lista manual adicional de la fase 6:
- [ ] Windows: Ctrl+1…6 cambia de sección; la barra lateral lo indica
- [ ] Android: con tema Claro en Cat2 y sistema Oscuro (y al revés), los iconos de la barra de estado se ven bien
- [ ] Android: revocar el permiso de la carpeta elegida → Configuración avisa y la siguiente transferencia va a la predeterminada
- [ ] Windows: elegir una carpeta, desconectarla o borrarla → mismo comportamiento
- [ ] Una transferencia larga: el perfilador de CPU no muestra recomposiciones continuas en Inicio ni en Biblioteca
- [ ] Notificación de Android: se actualiza ~1 vez por segundo como máximo
- [ ] Tras cerrar la app a la fuerza con transferencias pausadas: no quedan `.part` de tareas eliminadas

---

Fecha: 20-12-2026 · Entorno de desarrollo: **sin red, sin Gradle, sin compilador de Kotlin y sin Android SDK**
(solo JDK 21 y Python 3.12). Por eso **ninguna prueba se ha podido ejecutar** y ninguna plataforma se ha compilado.

## Resultado de las comprobaciones de la fase 4

| # | Comprobación solicitada | Estado | Detalle |
|---|---|---|---|
| 1 | Compilación Android | **NO EJECUTADA** | Requiere Gradle 9.6, Android SDK 36 y descargar dependencias |
| 2 | Ejecución y prueba en Android | **NO EJECUTADA** | Requiere dispositivo o emulador |
| 3 | Compilación Windows | **NO EJECUTADA** | Requiere Gradle (y WiX para el EXE) |
| 4 | Ejecución y prueba en Windows | **NO EJECUTADA** | Requiere Windows |
| 5 | Transferencias con fuentes autorizadas | **NO EJECUTADA** | Sin red; hay pruebas automáticas con servidor local y lista manual (abajo) |
| 6 | Archivos completos / verificación | **ESCRITAS, NO EJECUTADAS** | `FileVerifierTest`, `TransferManagerTest` |
| 7 | Progreso | **ESCRITAS, NO EJECUTADAS** | `HttpMediaEngineTest.transfersCompleteFile` y progreso del gestor |
| 8 | Errores | **ESCRITAS, NO EJECUTADAS** | 403, 404, 503, HTML, truncado, tamaño distinto, sin espacio, sin licencia |
| 9 | Cancelaciones | **ESCRITAS, NO EJECUTADAS** | Cancelación de un servidor bloqueado y borrado del parcial |
| 10 | Almacenamiento | **ESCRITAS, NO EJECUTADAS** | Publicación, nombres únicos, espacio libre |

**Conclusión: la fase 4 NO se declara terminada.** Hay código completo, pero ninguna plataforma se ha compilado ni probado.

## Pruebas automáticas escritas (55)

| Conjunto | Ubicación | Pruebas | Qué cubre |
|---|---|---|---|
| `FormatCatalogTest`, `SmallUtilitiesTest`, `ArchiveOrgProviderTest` | `media-engine/commonTest` | 21 | Selección de calidad, estimación de tamaño, nombres de archivo, firmas, sumas, errores, análisis de fichas de Internet Archive (licencias, restringidos, archivos privados) |
| `HttpMediaEngineTest` | `media-engine/desktopTest` | 11 | Transferencia completa, reanudación con Range, servidor sin Range, parcial ya completo, 403/404/503, HTML, corte a mitad, tamaño distinto, cancelación con servidor bloqueado |
| `FileVerifierTest` | `media-engine/desktopTest` | 6 | SHA-1/MD5/SHA-256 con valores conocidos, suma incorrecta, tamaño erróneo, archivo vacío o HTML, publicación sin sobrescribir |
| `TransferManagerTest` | `media-engine/desktopTest` | 8 | De extremo a extremo con servidor local: guardado verificado en biblioteca, error y reintento, verificación fallida, cancelación, pausa y reanudación, límite de concurrencia, falta de espacio, eventos |
| `DirectUrlProviderTest` | `media-engine/desktopTest` | 5 | Declaración de autorización, rechazo de 403/HTML/enlaces no admitidos, SHA-256 mal formada, http rechazado |
| `LogicTest` | `shared/commonTest` | 4 | Formato de bytes y duración, búsqueda y orden de la biblioteca, estadísticas |

Comando: `./gradlew :shared:desktopTest :media-engine:desktopTest`

## Lo que sí se ejecutó

| Comprobación | Resultado |
|---|---|
| `python3 tools/static_check.py`: llaves, `import` internos, pares `expect/actual`, XML, módulos, alias del catálogo, copias JVM idénticas | Correcto (67 archivos Kotlin) |
| Revisión manual del código buscando errores de compilación | Se corrigieron varios (API de cadenas no disponible en código común, lectura de cabecera del verificador, atomicidad de los repositorios de prueba) |
| Generación de iconos (fase 2) | Correcto |

La comprobación estática **no detecta errores de tipos ni de API**; no equivale a compilar.

## Lista de pruebas manuales por plataforma (a ejecutar)

Fuente: `https://download.blender.org/peach/bigbuckbunny_movies/BigBuckBunny_320x180.mp4` (CC-BY 3.0) y un elemento de Internet Archive con licencia abierta.

**Ambas plataformas**
- [ ] Analizar el enlace de Blender sin elegir autorización: se rechaza con mensaje claro
- [ ] Con "Con licencia": se muestra título, tamaño y formato; transferir; el progreso, la velocidad y el tiempo restante avanzan
- [ ] Al terminar: estado Completada, aparece en Biblioteca como *Verificado*, el archivo se abre en un reproductor y su tamaño coincide con el informado
- [ ] Pausar a mitad y reanudar: continúa sin empezar de cero (el tamaño del parcial no baja)
- [ ] Cancelar a mitad: queda *Cancelada* y no se crea archivo en la carpeta de destino
- [ ] Cortar la red a mitad: error *interrumpida*; reintentar completa el archivo
- [ ] Enlace de una página HTML o a un elemento de Internet Archive sin licencia: se rechaza con motivo
- [ ] Elemento de Internet Archive con licencia abierta: lista formatos, selector de calidad cambia el formato elegido, la suma SHA-1/MD5 se verifica
- [ ] Cambiar a "Descargas simultáneas = 1" y añadir 3: solo una activa
- [ ] Cambiar carpeta de destino en Configuración y transferir de nuevo: el archivo aparece en la nueva carpeta
- [ ] Tras actualizar desde la fase 2/3: no se pierde el historial y desaparecen los datos de demostración

**Android**
- [ ] Al iniciar la primera transferencia se pide el permiso de notificaciones (Android 13+)
- [ ] Con la app en segundo plano la transferencia continúa y la notificación muestra el progreso
- [ ] "Pausar todo" en la notificación pausa las transferencias y la notificación desaparece
- [ ] Al terminar llega una notificación; tocarla abre Cat2
- [ ] Carpeta elegida con el selector del sistema (memoria interna y tarjeta SD): el archivo se guarda allí
- [ ] Mostrar el APK en dispositivos con Android 8, 13, 14 y 15

**Windows**
- [ ] Aparece el icono en la bandeja y un aviso al terminar o fallar
- [ ] Minimizar la ventana: la transferencia continúa
- [ ] Cerrar con transferencias activas: pide confirmación; al confirmar se pausan
- [ ] Reabrir: las transferencias quedan *En pausa* y se pueden reanudar
- [ ] Nombres con caracteres no válidos (`: ? *`) se guardan con nombres seguros
- [ ] Instalar el EXE en un equipo limpio, abrir, desinstalar
