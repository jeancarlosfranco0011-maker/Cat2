# Lista de pendientes y errores conocidos

## Fase 8: bloqueante principal

- **No existe ningún APK ni instalador generado ni probado.** Hay que ejecutar `docs/COMPILAR.md` en una máquina con JDK 21, Gradle 9.6, Android SDK 36 y (para Windows) WiX 3.x,
  y completar `docs/VERIFICACION_FINAL.md`. Si algo falla, usar `docs/SOLUCION_DE_PROBLEMAS.md` o enviarme el error.
- Los scripts de PowerShell (`scripts/*.ps1`) no se han podido ni analizar sintácticamente.
- APK de release y EXE: sin firma de confianza hasta que el propietario cree su clave y/o obtenga un certificado de firma de código.
- Licencia de Cat2 por decidir (ver `THIRD_PARTY_NOTICES.md`).

## Fase 7: pendientes añadidos

- Nada de la fase 7 se ha compilado ni ejecutado. No hay pruebas de seguridad en ejecución ni análisis de vulnerabilidades de dependencias.
- Riesgos residuales (detalle en `docs/SEGURIDAD.md`): DNS rebinding, sin cifrado propio de datos en reposo, sin bloqueo de la app, sin fijación de certificados,
  sin recuperación automática de una base de datos corrupta, instalador y APK de depuración sin firmar, archivos descargados sin análisis de malware.
- Los parciales de Android pasaron al almacenamiento interno: las descargas pausadas con parciales antiguos reinician desde cero tras actualizar.
- Si la fase 5 de tu proyecto cambió archivos, fusionar con `docs/CAMBIOS_FASE7.md`.

## Fase 5: pendientes añadidos

- Nada de la fase 5 se ha compilado ni ejecutado. No la doy por terminada.
- **Notificaciones**: sin cambios desde la fase 4 (no hay aviso específico de "reintentando"; la notificación de progreso sigue activa).
- **Reanudar** depende de que el servidor admita `Range`; si no, empieza de cero y la interfaz no lo avisa antes de pausar.
- **Organización**: no mueve archivos ya guardados ni renombra con plantillas.
- **Historial**: sin exportación ni "repetir transferencia" (el historial no guarda la fuente ni el formato).
- **Estadísticas**: "velocidad media" cuenta solo transferencias completadas con dato (las anteriores a la fase 5 no lo tienen).
- **Migración 2→3**: con la API de Room 3 aún sin verificar en compilación (ver `docs/COMPATIBILITY.md`).
- Seguimiento de la fase 5 recibida: mi trabajo parte de la fase 6; si tu proyecto cambió archivos, fusionar con `docs/CAMBIOS_FASE5.md`.

## Fase 6: pendientes añadidos

- Nada de la fase 6 se ha medido ni ejecutado; las mejoras de velocidad, memoria y batería son por revisión de código.
- **Doze y pantalla apagada (Android)**: un servicio en primer plano no garantiza red con el dispositivo en reposo profundo. Probar
  transferencias largas con la pantalla apagada; si se detienen, valorar Android 14 *user-initiated data transfer jobs* o un bloqueo de WiFi.
- **Hash durante la descarga**: la verificación relee el archivo completo (E/S extra). Calcular la suma mientras se descarga ahorraría
  lectura, pero no sirve al reanudar sin releer el parcial; no se implementó.
- **Índices de base de datos** en historial y biblioteca: no hacen falta con pocos miles de filas; añadirlos exigiría otra migración.
- Fase 5: no la he visto; si cambió archivos, fusionar con `docs/CAMBIOS_FASE6.md`.

## Bloqueantes: la fase 4 no puede darse por terminada

1. **Nada se ha compilado ni ejecutado** (ni Android ni Windows). El entorno no tiene red, Gradle ni Android SDK. Es probable
   que la primera compilación muestre errores de versiones o de API (riesgos en `docs/COMPATIBILITY.md`). Hay que ejecutar
   `docs/TEST_LOG.md` y corregir lo que falle antes de dar la fase por buena.
2. **No tengo tu proyecto de la fase 3.** Esta fase parte de la base de la fase 2, la única disponible en mi entorno.
   Si la fase 3 modificó archivos, hay que fusionarlos: lista en `docs/CAMBIOS_FASE4.md`.
3. **Falta el JAR del wrapper de Gradle**: `gradle wrapper --gradle-version 9.6.0`.

## Decisiones del propietario que siguen abiertas

4. **Licencia de Cat2 y motor de Seal**: no se incluye yt-dlp/youtubedl-android (GPL). Un motor basado en yt-dlp sería un módulo
   opcional posterior y obligaría a publicar Cat2 bajo GPL-3.0. Ver `docs/FASE4_MOTOR.md`.
5. **Proveedores adicionales** (por ejemplo la API oficial de Meta para contenido propio): la interfaz `DownloadProvider` está lista; falta decidir cuáles.

## Limitaciones conocidas

6. **Solo archivos completos por HTTP(S)**: no hay HLS/DASH ni unión de pistas de vídeo y audio (no se admiten manifiestos). No hay
   conversión a MP4/MP3.
7. **Autorización de enlaces directos por declaración**: Cat2 no puede verificar derechos sobre un enlace arbitrario; lo declara la persona.
8. **Internet Archive**: depende de que la ficha declare bien la licencia. No se muestran miniaturas.
9. **Android**: el destino predeterminado es la carpeta propia de la app (no aparece en la galería). En carpetas elegidas con SAF
   no se conoce el espacio libre, y el archivo se copia desde el parcial (usa temporalmente el doble de espacio).
10. **Android**: las transferencias no se reanudan solas tras cerrar el proceso; quedan *En pausa*. El servicio `dataSync` tiene
    un límite de tiempo en Android 15 (se pausa ordenadamente).
11. **Windows**: las transferencias solo corren mientras Cat2 esté abierto (no hay servicio del sistema). Los avisos usan la bandeja de Java;
    en algunas configuraciones de Windows pueden no mostrarse.
12. **Sin pruebas de interfaz** (solo lógica y transferencias).
13. **Biblioteca**: no hay botón de abrir el archivo ni de borrarlo del disco; solo quita el registro.
14. **Tipografía** del sistema; el EXE sin firmar muestra advertencia de SmartScreen; la barra inferior de 6 destinos puede recortar "Estadísticas".
