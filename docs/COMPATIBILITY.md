# Compatibilidad de herramientas (verificada el 20-12-2026)

Las versiones se tomaron de la documentación oficial vigente. **Ninguna combinación se ha compilado todavía**
(ver `docs/TEST_LOG.md`), por lo que la primera compilación es la verificación definitiva.

| Herramienta | Versión | Fuente / razón |
|---|---|---|
| Kotlin | 2.4.21 | La documentación de KSP muestra Kotlin 2.4.21; la de Compose Multiplatform usa 2.4.x |
| Compose Multiplatform (plugin `org.jetbrains.compose`) | 1.11.1 | Versión que usa como ejemplo la guía oficial de Compose Multiplatform junto con Kotlin 2.4.x |
| Plugin del compilador de Compose | = versión de Kotlin | Obligatorio desde Kotlin 2.0 (`org.jetbrains.kotlin.plugin.compose`) |
| Android Gradle Plugin | 9.5.0 | Última serie 9.x documentada; coincide con Kotlin 2.4.x en la guía de AGP |
| Gradle | 9.6.0 | AGP 9.5 exige como mínimo Gradle 9.6.0 |
| KSP | 2.3.12 | Desde KSP 2.3 la versión ya no va ligada a la de Kotlin |
| Room | 3.0.3 (`androidx.room3`) | Estable más reciente (9-sep-2026). Room 3 es la versión orientada a Kotlin Multiplatform; solo admite KSP |
| AndroidX SQLite (`sqlite-bundled`) | 2.6.2 | Última estable; Room 3 puede traer una versión mayor de forma transitiva |
| kotlinx-coroutines | 1.10.2 | Versión estable conocida; Gradle usará una superior si Compose/Room la requieren |
| activity-compose | 1.10.1 | Versión mínima conocida; compatible hacia delante |
| kotlinx-serialization-json | 1.9.0 | Versión estable conocida; solo se usa el árbol `JsonElement` |
| Servicio en primer plano (Android) | tipo `dataSync` | Android 14 exige `FOREGROUND_SERVICE_DATA_SYNC`; Android 15 limita ese tipo a unas 6 horas (se pausa de forma ordenada en `onTimeout`) |
| Base de datos | Room esquema v2 | Migración 1→2 manual (`ALTER TABLE`), sin pérdida de datos |
| JDK | 21 | Necesario para AGP 9 y para `jpackage` (instalador de Windows) |
| compileSdk / targetSdk / minSdk | 36 / 36 / 26 | minSdk 26 permite iconos adaptables sin imágenes antiguas y `java.time` nativo |

## Decisiones derivadas de AGP 9

- Un módulo Android es **o** aplicación **o** biblioteca. Por eso existe `:androidApp` (solo la aplicación)
  y los demás módulos usan `com.android.kotlin.multiplatform.library`.
- Con AGP 9 Kotlin viene integrado: `:androidApp` no aplica `kotlin-android`.
- El destino de escritorio se declara como `jvm("desktop")`.

## Puntos de mayor riesgo de la primera compilación

1. **Room 3**: la API se tomó de la documentación de Room 2.7 KMP con el paquete cambiado a `androidx.room3`.
   Si algún nombre difiere, el error aparecerá en `core/.../data/`.
2. **Accesos `compose.*`** (`compose.material3`, etc.): pueden estar marcados como obsoletos en favor de
   coordenadas directas; si es así, solo habría advertencias o un cambio en los `build.gradle.kts`.
3. **Combinación exacta Kotlin 2.4.21 + Compose Multiplatform 1.11.1**: si Gradle la rechaza, probar
   Kotlin 2.4.0 (la combinación de la guía oficial).
4. **Pares `expect/actual`**: `AppDatabaseConstructor` lo genera Room con KSP.

## Riesgos añadidos en la fase 4

5. **Migración de Room 3**: `Migration`, `SQLiteConnection` y `execSQL` se tomaron de la API de Room 2.7 con paquete `androidx.room3`.
6. **`onTimeout` del servicio** exige `compileSdk` 35 o superior (se usa 36).
7. **Sistema de archivos de Android**: la escritura con SAF (`DocumentsContract.createDocument`) depende del proveedor de la carpeta elegida; probar en memoria interna y en tarjeta SD.
