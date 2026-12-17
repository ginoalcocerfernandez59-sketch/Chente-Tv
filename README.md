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
GitHub Actions genera un APK debug de prueba en cada compilación. El workflow también está preparado para generar un APK release firmado cuando se configuren estos secretos del repositorio:
- `CHENTE_KEYSTORE_BASE64`: contenido del archivo JKS codificado en Base64.
- `CHENTE_KEYSTORE_PASSWORD`: contraseña del almacén.
- `CHENTE_KEY_ALIAS`: alias de la clave.
- `CHENTE_KEY_PASSWORD`: contraseña de la clave.

El archivo JKS debe conservarse de forma privada y segura. No lo subas al repositorio ni compartas sus contraseñas. Si esos secretos no están configurados, solo se genera el APK debug; no se presenta como versión final.

## Catálogo deportivo
La aplicación consulta listas deportivas públicas y agenda de eventos. La presencia de un canal en un listado no garantiza que la señal funcione o que esté autorizada para retransmisión en Bolivia. No se habilitan ESPN, DSports, TNT Sports o TyC Sports sin autorización del titular.

## Pendiente antes del lanzamiento
1. Crear y conservar la clave permanente de firma.
2. Configurar los secretos de firma y generar el APK release firmado.
3. Probar navegación y reproducción con control remoto en una TV Box y celulares reales.
4. Obtener autorización y fuentes directas para canales premium que se quieran ofrecer.
