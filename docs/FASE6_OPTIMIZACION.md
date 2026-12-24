# Fase 6: optimización multiplataforma

Estado: **cambios escritos, sin compilar ni ejecutar** (el entorno no tiene Gradle, compilador de Kotlin, red ni Android SDK).
Nada de lo siguiente se ha medido: no hay cifras de rendimiento, memoria o batería. Son mejoras razonadas por revisión del código,
que hay que comprobar con el perfilador de Android Studio (CPU, memoria, energía) y el Administrador de tareas de Windows.

No he visto la fase 5; trabajo sobre el código de la fase 4. Lista de archivos tocados: `docs/CAMBIOS_FASE6.md`.

## 1. Velocidad y fluidez

| Hallazgo | Cambio | Dónde |
|---|---|---|
| Inicio se recomponía cada 500 ms mientras había una descarga, porque combinaba las listas completas de descargas, biblioteca e historial | Ahora combina solo lo que muestra (nº de activas, total y bytes de biblioteca, 3 últimos eventos) con `distinctUntilChanged` | `HomeScreen.kt` |
| La velocidad y el tiempo restante se publicaban cada 200 ms, creando un mapa nuevo y recomponiendo las filas | Se publican cada 500 ms; el progreso persistido ya iba cada 500 ms | `TransferManager.kt` |
| Las listas ya usaban claves estables y `LazyColumn`; los gráficos ya animaban con duraciones cortas | Sin cambios (se verificó) | pantallas de `feature` |

No se tocó el diseño: paleta, formas, tipografía, iconos y logotipo son los mismos.

## 2. Memoria y batería

| Hallazgo | Cambio |
|---|---|
| La notificación de progreso de Android se actualizaba con cada escritura de progreso (varias por segundo) | Se actualiza como máximo una vez por segundo y solo si cambió el porcentaje, el título o el número de transferencias |
| Los archivos parciales de tareas eliminadas o terminadas podían quedar en disco indefinidamente | Al arrancar se borran los parciales sin tarea asociada (se conservan los de tareas pausadas, en cola o con error) |
| Búfer de transferencia de 64 KB por transferencia, lectura de ficha JSON limitada a 4 MB, sin sondeos periódicos | Revisado: sin cambios necesarios |

Pendiente de medir en dispositivo: comportamiento con la pantalla apagada y el modo Doze (ver `docs/PENDING.md`).

## 3. Adaptación a cada plataforma

| Plataforma | Cambio |
|---|---|
| Windows | Atajos **Ctrl+1…6** para cambiar de sección (indicados en la barra lateral). Navegación elevada a `Navigator` compartido para poder gestionarla desde la ventana |
| Android | Los iconos de las barras de estado y navegación siguen el **tema elegido en Cat2** (antes solo el del sistema), lo que corrige el contraste cuando difieren. Se habilita el gesto "atrás" predictivo (`enableOnBackInvokedCallback`) |
| Ya existente | Barra inferior en Android, barra lateral en Windows, tamaño mínimo de ventana, confirmación al cerrar con transferencias, bandeja del sistema, servicio en primer plano |

## 4. Almacenamiento y permisos

- Nuevo `StorageInfoProvider.isUsable(location)`: Android comprueba que el permiso persistente de la carpeta elegida (SAF) siga
  concedido; Windows comprueba que la carpeta exista y sea escribible. Si no, **se usa la carpeta predeterminada** y Configuración
  muestra un aviso. Antes la transferencia fallaba al publicar el archivo.
- La comprobación de espacio libre usa ahora la carpeta efectiva.
- Permisos de Android sin cambios y mínimos: `INTERNET`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`.
  No se pide acceso general al almacenamiento.

## 5. Compatibilidad

- Se revisó el código frente a Android 8 (API 26) a 15 y a Windows 10/11: canales de notificación, tipo de servicio `dataSync`
  (Android 14+), `onTimeout` (Android 15), nombres de archivo válidos en Windows, rutas con caracteres especiales, redirecciones
  https→http (rechazadas), servidores sin `Range` (se reinicia la descarga).
- Sin cambios funcionales nuevos de compatibilidad más allá de lo anterior: no puedo reproducir fallos sin compilar.

## 6. Descargas e historial

Revisión del flujo completo (analizar → cola → transferir → verificar → guardar → biblioteca e historial). Se añadieron 4 pruebas:
limpieza de parciales huérfanos, carpeta no utilizable con retroceso a la predeterminada, uso de la carpeta elegida y una sola
entrada de historial por resultado (fallo y luego éxito tras reintentar).

## 7. Código duplicado

- `JvmAdapters.kt` (red y archivos) y `Platform.jvm.kt` existían como copias idénticas en `androidMain` y `desktopMain`. Ahora hay
  **una sola fuente** en `src/jvmShared`, añadida como origen de ambos destinos en `build.gradle.kts`. Se eliminó el script de sincronización.
- `tools/find_duplicates.py` no encuentra más bloques repetidos salvo entidad/modelo (`Entities.kt` / `Models.kt`), que es una
  separación intencionada entre base de datos y dominio.

## 8. Funciones existentes

No se eliminó ninguna función. Se eliminaron solo los archivos duplicados de código JVM (sustituidos por la fuente única) y el script
de sincronización.
