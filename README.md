# Chente TV

Aplicación gratuita en desarrollo para TV Box, Smart TV y celulares.

## Lo que incluye el código actual
- Interfaz adaptable y navegación por control remoto o pantalla táctil.
- Catálogo visual de deportes: ESPN 1–7, DSports 1–4, TNT Sports 1–4, TyC Sports y fútbol argentino.
- Accesos oficiales disponibles en el código: Bolivia TV 7.1/7.2 (reproductores web), Entel TV (requiere cuenta/paquete Entel) y Unitel.
- Enlace a Disney+ Bolivia para consultar el acceso oficial a ESPN. La app no integra siete señales ESPN ni sustituye una suscripción.
- Reproductor HTML5 para enlaces HLS/MP4 autorizados que proporcione el usuario.
- Secciones de música y conciertos preparadas como catálogo, todavía sin fuentes de reproducción conectadas.
- La sección 18+ permanece deshabilitada; no se simula una verificación de edad.

## Estado honesto de lanzamiento
**Todavía no es una versión final lista para distribución pública.** Los botones de DSports, TNT Sports, TyC Sports y fútbol argentino son categorías sin señales conectadas. La reproducción de Bolivia TV debe probarse en los modelos de TV Box y celulares previstos. La disponibilidad de ESPN depende del plan y los derechos vigentes en Bolivia. No se incluyen señales de pago no autorizadas.

## APK Android firmado
El flujo de GitHub Actions puede generar un APK de lanzamiento firmado cuando se configuren estos secretos del repositorio:
- `CHENTE_KEYSTORE_BASE64`: archivo keystore de firma codificado en Base64.
- `CHENTE_KEYSTORE_PASSWORD`: contraseña del keystore.
- `CHENTE_KEY_ALIAS`: alias de la clave.
- `CHENTE_KEY_PASSWORD`: contraseña de la clave.

Sin esos cuatro secretos, el flujo produce únicamente un APK debug de prueba y lo marca como prerelease. **Conserva una copia segura del keystore y sus contraseñas**: futuras actualizaciones de Android deben firmarse con la misma clave. No publiques el keystore ni sus contraseñas en el código ni en chats.

## Publicación web
Configura **Settings → Pages → Build and deployment → GitHub Actions**. El flujo `.github/workflows/pages.yml` publica la web desde la rama `main`.

## Pendiente antes de anunciarla como final
1. Incorporar fuentes autorizadas para cada canal y para música/conciertos.
2. Probar cada reproductor y la navegación con control remoto en dispositivos reales.
3. Configurar la firma de lanzamiento y comprobar el APK firmado.
4. Implementar backend y verificación de edad si se decide habilitar 18+.
