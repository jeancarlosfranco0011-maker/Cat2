# Subir Cat2 a GitHub y generar el APK y el instalador

No puedo subirlo yo: no tengo acceso a tu cuenta de GitHub ni conexión a Internet. Tienes que hacerlo tú, pero son pocos pasos.

## Opción A: desde el navegador (sirve en el móvil o en el PC)

1. En github.com → **New repository** → nombre `cat2` → **Create repository** (puede ser privado).
2. Descomprime `Cat2-1.0.0-para-github.zip` (GitHub no descomprime ZIP).
3. En el repositorio: **Add file → Upload files** y arrastra el contenido de la carpeta `Cat2`
   (no la carpeta en sí, sino lo que hay dentro). **GitHub admite unos 100 archivos por subida**: el proyecto tiene unos 130, así que
   súbelo en dos o tres tandas (p. ej. 1.º `androidApp`, `composeApp`, `gradle`; 2.º `core`, `feature`, `media-engine`, `shared`; 3.º el resto de archivos sueltos y carpetas).
   Pulsa **Commit changes** tras cada tanda.
4. **La carpeta `.github` es oculta** y muchos gestores de archivos del móvil no la muestran. Si no la puedes subir:
   **Add file → Create new file**, escribe el nombre `.github/workflows/build.yml` (al escribir `/` se crean las carpetas), pega el contenido de
   `docs/github-workflow-build.yml` y confirma. Sin ese archivo GitHub no compila nada.

## Opción B: con Git (PC)

```bash
cd Cat2
git init -b main
git add .
git commit -m "Cat2 1.0.0 candidata"
git remote add origin https://github.com/TU_USUARIO/cat2.git
git push -u origin main
```

## Generar los archivos

1. Pestaña **Actions** → **Build Cat2** → **Run workflow** (también arranca solo al subir a `main`).
2. Espera unos 10–20 minutos. Al terminar, abre la ejecución y baja los **Artifacts**:
   - `cat2-android` → `Cat2-1.0.0-debug.apk` (instalable) y sumas SHA-256.
   - `cat2-windows` → `Cat2-1.0.0.exe`.
3. Instala siguiendo `docs/INSTALAR.md`.

## Si falla (lo más probable en la primera vez)

El proyecto **nunca se ha compilado**, así que es normal que la primera ejecución muestre errores.
1. Abre la ejecución fallida → el paso en rojo → copia las últimas ~40 líneas del registro (las que contienen `error:` o `FAILED`).
2. Pégamelas aquí y corrijo el código, o busca el síntoma en `docs/SOLUCION_DE_PROBLEMAS.md`.

Nota: las pruebas automáticas están en modo "no bloquear" para la primera vez, de modo que un fallo de pruebas no impide generar el APK/EXE.

**Seguridad**: no subas nunca tu archivo `.keystore` ni contraseñas al repositorio. Para firmar el APK de release usa los secretos del repositorio
(Settings → Secrets and variables → Actions): `CAT2_KEYSTORE_BASE64`, `CAT2_KEYSTORE_PASSWORD`, `CAT2_KEY_ALIAS`, `CAT2_KEY_PASSWORD`.
