# Verificación final de la versión 1.0.0

**Estado actual: NADA VERIFICADO.** Ningún archivo se ha generado ni instalado: el entorno de desarrollo no tiene Gradle, Android SDK ni red
(`python3 scripts/preflight.py` lo confirma). Esta tabla es la lista de comprobaciones que hay que completar en una máquina con herramientas;
la versión **no es final** hasta que todas estén en "Correcto".

Rellena la última columna con *Correcto*, *Falla* (anota el error) o *No aplica*.

## A. Generación de archivos

| # | Paso | Resultado esperado | Resultado |
|---|---|---|---|
| A1 | `python3 scripts/preflight.py all` | Sin bloqueantes | PENDIENTE |
| A2 | `gradle :shared:desktopTest :media-engine:desktopTest` | 94 pruebas correctas | PENDIENTE |
| A3 | `scripts/build-android.sh` | `dist/android/Cat2-1.0.0-debug.apk` y sumas | PENDIENTE |
| A4 | (con clave) APK de release | `Cat2-1.0.0-release.apk` firmado; `apksigner verify` correcto | PENDIENTE |
| A5 | `scripts\build-windows.ps1` | `dist\windows\Cat2-1.0.0.exe` y sumas | PENDIENTE |
| A6 | Tamaño razonable | APK de decenas de MB; EXE de ~60–150 MB (incluye Java) | PENDIENTE |

## B. Instalación

| # | Paso | Resultado esperado | Resultado |
|---|---|---|---|
| B1 | Android 8 o 9: instalar el APK | Se instala, icono de Cat2 en el menú | PENDIENTE |
| B2 | Android 13/14/15: instalar y abrir | Se instala; pide permiso de notificaciones al transferir | PENDIENTE |
| B3 | Android: actualizar encima (misma clave) | Conserva datos | PENDIENTE |
| B4 | Android: desinstalar | Se elimina sin errores | PENDIENTE |
| B5 | Windows 10: ejecutar el instalador en un equipo limpio | Instala por usuario, acceso directo, abre | PENDIENTE |
| B6 | Windows 11: igual | Igual | PENDIENTE |
| B7 | Windows: actualizar encima, desinstalar | Conserva datos al actualizar; desinstala limpio | PENDIENTE |
| B8 | Icono y nombre correctos en ambas plataformas | Logotipo de Cat2; nombre "Cat2" | PENDIENTE |

## C. Funciones (en **ambas** plataformas; lista detallada en `docs/TEST_LOG.md`)

| # | Función | Resultado Android | Resultado Windows |
|---|---|---|---|
| C1 | Navegación (barra inferior / barra lateral, Ctrl+1…6) | PENDIENTE | PENDIENTE |
| C2 | Tema claro, oscuro, automático y persistencia | PENDIENTE | PENDIENTE |
| C3 | Analizar una fuente autorizada (Blender, Internet Archive) | PENDIENTE | PENDIENTE |
| C4 | Transferir, ver progreso/velocidad, verificar y guardar en la biblioteca | PENDIENTE | PENDIENTE |
| C5 | Pausar, reanudar, cancelar, reintentar | PENDIENTE | PENDIENTE |
| C6 | Reintentos automáticos y errores permanentes | PENDIENTE | PENDIENTE |
| C7 | Descargas simultáneas | PENDIENTE | PENDIENTE |
| C8 | Elegir carpeta; organización en subcarpetas | PENDIENTE | PENDIENTE |
| C9 | Notificaciones (servicio en primer plano / bandeja) | PENDIENTE | PENDIENTE |
| C10 | Historial (búsqueda, filtros) y estadísticas | PENDIENTE | PENDIENTE |
| C11 | Rechazo de enlaces locales, con credenciales, http, duplicados | PENDIENTE | PENDIENTE |
| C12 | Migración desde una versión anterior sin perder datos | PENDIENTE | PENDIENTE |
| C13 | Cierre con transferencias activas / reapertura | PENDIENTE | PENDIENTE |

## D. Qué hacer si algo falla

1. Anota el mensaje de error completo (y `cat2.log`).
2. Busca el síntoma en `docs/SOLUCION_DE_PROBLEMAS.md`.
3. Si no está, envíame el error y el archivo afectado y lo corrijo.
