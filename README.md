# Chente IPTV

Aplicación gratuita en desarrollo para Android TV Box, Smart TV y celulares.

## Alcance aprobado: exclusivamente fútbol
- Una sola sección principal: **Fútbol en vivo**.
- Canales y eventos de fútbol en vivo; agenda de partidos y competiciones.
- Prioridad latinoamericana: Copa Libertadores, Copa Sudamericana, ligas de Argentina, Brasil, Bolivia, Perú, Colombia, México, Uruguay, Chile y torneos de selecciones.
- Cobertura europea complementaria: LaLiga, Serie A, Premier League, Bundesliga, Ligue 1, Champions League y Europa League.
- Catálogo integrado automáticamente; el usuario no necesita importar listas M3U.
- Reproductor integrado para enlaces de emisiones autorizadas.
- Sin música, radios, conciertos, películas, series ni secciones ajenas al fútbol.
- ESPN, DSports, TNT Sports y otros canales premium solo mediante acceso autorizado; no se promete acceso gratuito ni se simula disponibilidad.

## Estado honesto
La app sigue en desarrollo y requiere pruebas en TV Box y celulares reales. Las listas públicas pueden cambiar, quedar fuera de línea o tener restricciones regionales. No se incluyen señales premium no autorizadas. Los accesos a canales premium solo deben habilitarse cuando exista una fuente y autorización válidas.

## APK Android
GitHub Actions puede generar un APK debug de prueba. Para un APK de lanzamiento firmado se requiere configurar los secretos de firma del repositorio: `CHENTE_KEYSTORE_FILE`, `CHENTE_KEYSTORE_PASSWORD`, `CHENTE_KEY_ALIAS` y `CHENTE_KEY_PASSWORD`. No publiques el keystore ni sus contraseñas.

## Catálogo deportivo
La aplicación consulta listas deportivas públicas y agenda de eventos. La presencia de un canal en un listado no garantiza que la señal funcione o que esté autorizada para retransmisión en Bolivia. No se habilitan ESPN, DSports, TNT Sports o TyC Sports sin autorización del titular.

## Pendiente antes del lanzamiento
1. Revisar el resultado de compilación Android.
2. Probar navegación y reproducción con control remoto en una TV Box real.
3. Configurar firma de lanzamiento y validar el APK firmado.
4. Obtener autorización y fuentes directas para canales premium que se quieran ofrecer.
