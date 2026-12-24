# Fase 5: funciones avanzadas

Estado: **código escrito, sin compilar ni ejecutar** (el entorno no tiene Gradle, compilador de Kotlin, red ni Android SDK).
Ninguna función de esta fase está verificada en ejecución. Detalle en `docs/TEST_LOG.md`.

Esta fase parte del código de la fase 6 (la única que existe en mi entorno); no he recibido tu proyecto. Lista de archivos tocados:
`docs/CAMBIOS_FASE5.md`.

## Estado de cada función solicitada

| # | Función | Estado | Detalle |
|---|---|---|---|
| 1 | Descargas simultáneas | **Ya existía** (fase 4); sin cambios | Límite de 1 a 5 en Configuración; la cola respeta el límite al cambiarlo. Prueba: `respectsConcurrencyLimit` |
| 2 | Velocidad y progreso en tiempo real | **Ya existía**; ampliada | Progreso, velocidad, tiempo restante por descarga (fase 4) y ahora **velocidad total** en la cabecera de Descargas y **velocidad media** guardada en el historial |
| 3 | Pausar, reanudar y cancelar | **Ya existía**; sin cambios | Pausar y cancelar siempre; **reanudar continúa** solo si el servidor admite `Range`; si no, reinicia desde cero (el motor lo detecta). Cancelar borra el parcial |
| 4 | Notificaciones | **Ya existían** (fase 4); sin cambios | Android: servicio en primer plano con progreso, "Pausar todo", aviso al terminar o fallar. Windows: bandeja del sistema. **No se añadió nada nuevo en esta fase** |
| 5 | Reintentos automáticos | **Nuevo** | Ver abajo |
| 6 | Organización de archivos | **Nuevo** | Ver abajo |
| 7 | Historial y estadísticas | **Mejorado** | Ver abajo |
| 8 | Errores y estabilidad | **Mejorado** | Ver abajo |

## 5. Reintentos automáticos

- Solo ante errores **temporales** (red, tiempo de espera, servidor 5xx/429, transferencia interrumpida).
- **No** se reintentan: enlace inexistente (404), acceso restringido (401/403), falta de espacio, error de carpeta,
  fuente no autorizada ni archivo que no supera la verificación (se descarta y se informa).
- Espera creciente: 2 s, 4 s, 8 s… hasta 60 s. Se conserva lo ya descargado y se reanuda con `Range`.
- La tarea vuelve a la cola con el estado **"Reintentando"** y el mensaje "Reintento n de N en x s…". No se registra en el historial
  hasta que falla definitivamente o se completa.
- Configurable en Configuración: activar/desactivar y máximo de reintentos (1 a 6, por defecto 3).
- Reanudar o reintentar a mano reinicia el contador. Pausar o cancelar una tarea en espera funciona.

## 6. Organización de archivos

Modo elegido en Configuración, aplicado a las **próximas** descargas (los archivos ya guardados no se mueven):

| Modo | Subcarpeta |
|---|---|
| Sin subcarpetas | (ninguna) |
| Por tipo | `Vídeo` / `Audio` |
| Por fuente | `Internet Archive` / `Enlaces directos` |
| Por mes | `2026-12` |

Se crea dentro de la carpeta de destino elegida, también con el selector de carpetas de Android (SAF: se busca o se crea el directorio).
Los nombres se limpian para Windows y Android. No se sobrescriben archivos existentes ("nombre (1).mp4").

## 7. Historial y estadísticas

- **Historial**: búsqueda por título, filtros (Todo / Completadas / Con error / Canceladas), agrupación por día (Hoy, Ayer, fecha)
  y velocidad media de cada descarga completada.
- **Estadísticas** (además de las anteriores): tasa de éxito, tamaño medio, archivo mayor, velocidad media, espacio por tipo (vídeo y audio)
  y comparación de esta semana con la anterior.
- No se añadió exportación del historial: no está implementada.

## 8. Errores y estabilidad

- **Registro de errores** en archivo (`filesDir/logs/cat2.log` en Android, `%APPDATA%\Cat2\logs\cat2.log` en Windows; se reinicia al superar 256 KB);
  recoge errores inesperados y excepciones no controladas. La ruta se muestra en Configuración → Acerca de.
- Las corrutinas de segundo plano tienen un manejador de excepciones: un fallo se registra y no derriba la app ni las demás transferencias.
- **Duplicados**: no se puede encolar dos veces la misma transferencia mientras esté en curso, en cola o en pausa.
- Mensajes de error traducidos y con indicación de si tiene sentido reintentar (ya existía; se añadió el código `ALREADY_QUEUED`).

## Datos

Base de datos v3 con migración 2→3 (columnas `retryCount`, `nextRetryAt` y `avgSpeedBps`); no borra datos. Ajustes nuevos persistentes:
reintentos automáticos, máximo de reintentos y organización.
