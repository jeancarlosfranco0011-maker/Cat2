# Recursos de marca de Cat2

- `cat2-logo.svg`: logotipo propio (cabeza de gato con flecha de descarga). Fuente de verdad del diseño.
- `cat2-icon-1024.png`, `cat2-icon-512.png`: iconos rasterizados.
- `cat2.ico`: icono de Windows (16, 24, 32, 48, 64, 128, 256 px), usado por el instalador EXE.
- La misma geometría está en `core/.../components/Logo.kt` (Compose) y en
  `androidApp/src/main/res/drawable/ic_launcher_foreground.xml` (icono adaptable de Android).

Esta marca es original de Cat2. No reutiliza el nombre, el icono ni la identidad visual de Seal.
Para reemplazar el logotipo por un diseño definitivo, sustituye el SVG y regenera los demás archivos
con `python3 branding/generate_icons.py` (requiere Pillow).
