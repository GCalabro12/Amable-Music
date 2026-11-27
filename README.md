# Amable Music para Android

La app [Amable Music](https://amable-music.web.app) (by Práctica Integral) en una ventana propia de Android, más un servicio de música:

- **Segundo plano:** con la pantalla apagada o en otra app, la música de la propia app (canciones y resúmenes de libros, MP3 por enlace) sigue sonando.
- **Notificación** con el título y los botones anterior, play/pausa, siguiente y cerrar.
- La pantalla es la misma web, así que **las novedades llegan solas**, sin reinstalar.
- Límite: YouTube, Spotify y Suno se reproducen en reproductores de esas empresas, que se paran al salir de la app. La app no lo evita.
- Dentro de esta app no se puede entrar con Google (Google no deja abrir su ventana dentro de una app): se entra con correo y contraseña.

## Descargar

👉 **[Amable-Music.apk (última versión)](https://github.com/GCalabro12/Amable-Music-Android/releases/latest/download/Amable-Music.apk)**

Ábrelo en el móvil y acepta «instalar apps de origen desconocido» la primera vez. Para actualizar, descarga e instala encima: se conservan los datos.

## Cómo se compila

Cada cambio en `main` lo compila GitHub Actions (`.github/workflows/compilar.yml`) y publica el APK firmado en *Releases*. El número de versión está en `VERSION`. La clave de firma (la misma que Amable PC) está en los secretos del repositorio (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`); se ponen con `PonerClave.ps1`.
