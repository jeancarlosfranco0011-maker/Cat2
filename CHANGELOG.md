# Cambios

## 1.0.0 (candidata; sin compilar ni probar todavía)

Primera versión completa. Reúne las fases 1 a 8:

- **Aplicación multiplataforma** (Android y Windows) con Kotlin Multiplatform y Compose Multiplatform; identidad visual propia de Cat2 y temas claro, oscuro y automático.
- **Pantallas**: Inicio, Descargas, Biblioteca, Historial, Estadísticas y Configuración; barra inferior en Android, barra lateral y atajos en Windows.
- **Motor propio de transferencias** (HTTP con reanudación) y proveedores de fuentes autorizadas: Internet Archive (licencia abierta o dominio público) y enlaces directos con declaración de autorización.
- **Análisis de fuentes**, formatos, calidad y tamaño estimado; verificación (tamaño, formato y suma) antes de guardar.
- **Transferencias**: simultáneas, progreso y velocidad en tiempo real, pausa, reanudación, cancelación, reintentos automáticos, notificaciones y servicio en primer plano en Android.
- **Organización** de archivos en subcarpetas, historial con búsqueda y filtros, estadísticas ampliadas.
- **Seguridad y estabilidad**: validación de enlaces y redirecciones, nombres seguros, sin duplicados, copias de seguridad de Android desactivadas, registro de errores sin credenciales.

### Limitaciones conocidas
Consulta `docs/PENDING.md`. En particular: solo archivos completos por HTTP(S) (sin HLS/DASH ni conversión), la autorización de enlaces directos la declara
el usuario, instalador y APK de depuración sin firmar con un certificado de confianza, sin bloqueo de la app.
