# Chente TV

Aplicación web gratuita en desarrollo para TV Box, Smart TV y celulares.

## Funciones actuales
- Interfaz adaptable a pantallas grandes y celulares.
- Catálogo organizado: ESPN 1–7, DSports 1–4, TNT Sports 1–4, TyC Sports y fútbol argentino.
- Secciones separadas para deportes, música en vivo, conciertos y adultos 18+.
- Reproductor HTML5 con soporte HLS mediante hls.js cuando el navegador lo permite, además de MP4.
- Manifiesto PWA, icono y caché básica de la interfaz para volver a abrir la aplicación.
- Botón de instalación cuando el navegador y el dispositivo ofrecen esa función.

## Publicar en GitHub Pages
1. Abre **Settings → Pages** en este repositorio.
2. En **Build and deployment**, selecciona **GitHub Actions** como fuente.
3. En **Actions**, comprueba que los flujos de trabajo estén permitidos.
4. Espera a que termine el flujo **Validate and deploy Chente TV**.
5. La dirección pública aparecerá en **Settings → Pages** y en el entorno **github-pages** del repositorio.

El flujo de trabajo `.github/workflows/pages.yml` valida los archivos básicos y publica el sitio al actualizar la rama `main`.

## Importante antes de usar con público
- El catálogo son nombres de categorías, no señales activas. No hay enlaces de canales incluidos ni se garantiza que esos canales estén disponibles.
- Configura únicamente URLs de streaming que tengas autorización para distribuir. El titular de cada señal puede bloquear enlaces externos; respeta sus licencias y condiciones.
- La sección 18+ permanece deshabilitada. No se publica un PIN fijo dentro de la app porque cualquiera podría conocerlo; para habilitarla se necesita autenticación y verificación de edad del lado del servidor, además de controles legales aplicables.
- El almacenamiento sin conexión conserva solo los archivos de la interfaz; no descarga ni permite ver canales sin internet.
- La reproducción HLS depende de compatibilidad del navegador, CORS, formato, códec y estabilidad del proveedor. Se debe probar en los modelos reales de TV Box y celulares.
- Esta versión es una PWA web. El repositorio incluye un contenedor Android WebView, pero el APK debe compilarse y probarse en dispositivos reales antes de considerarlo listo para Downloader.

## Pruebas pendientes
- Publicar con GitHub Pages y confirmar que el flujo de despliegue termine correctamente.
- Probar navegación con control remoto, instalación, audio/video y reproducción en cada dispositivo objetivo.
- Añadir fuentes de streaming licenciadas y un backend seguro para cuentas y acceso 18+.
