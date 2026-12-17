# Chente IPTV

Aplicación gratuita en desarrollo para TV Box, Smart TV y celulares.

## Alcance aprobado: fútbol y música
- Solo dos secciones visibles: Fútbol en vivo y Música (radios/conciertos).
- Catálogo integrado automáticamente; el usuario no necesita importar listas M3U.
- Reproductor integrado para Android TV Box, Smart TV y celulares.
- ESPN y otros canales premium solo mediante acceso autorizado; no se promete acceso gratuito.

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

## Catálogo público alternativo incorporado
La app Android ahora carga automáticamente cuatro listas M3U públicas al abrirse, sin exigir credenciales:
- Bolivia: https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/bo.m3u
- Argentina: https://nexonic-technologies.github.io/nexonic-iptv/playlists/countries/ar.m3u
- Deportes abiertos: https://nexonic-technologies.github.io/nexonic-iptv/playlists/categories/sports.m3u
- Música: https://nexonic-technologies.github.io/nexonic-iptv/playlists/categories/music.m3u

También se agregó el botón **Canales gratuitos** para volver a cargar el catálogo. Se conserva la opción de conectar un proveedor Xtream autorizado. Las listas son un catálogo externo de emisiones públicas; una comprobación del agregador no garantiza reproducción en Bolivia, y cada emisora puede limitar o retirar su señal. No se habilitan señales premium ni se afirma que ESPN, DSports, TNT Sports o TyC estén disponibles gratuitamente.

## Pendiente antes de anunciarla como final
1. Esperar y revisar el resultado de compilación del APK con este cambio.
2. Probar los canales y la navegación con control remoto en una TV Box real; las listas no garantizan disponibilidad regional.
3. Configurar la firma de lanzamiento y comprobar el APK firmado.
4. Obtener fuentes/licencias directas para cualquier canal premium y música/conciertos que no estén en las listas públicas.
