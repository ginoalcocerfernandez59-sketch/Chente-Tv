# CHENTE EN VIVO
Aplicación enfocada exclusivamente en fútbol en español para usuarios de Bolivia.

## Incluye
- Premier League, Brasileirão, Liga Argentina, Liga Boliviana, Champions League, LaLiga, Serie A italiana, Bundesliga y Ligue 1.
- Pantallas para partidos de hoy, en directo y próximos.
- Accesos a plataformas oficiales para consultar transmisiones.
- Aplicación Android con interfaz local para celular y Android TV.

## Estado real
La interfaz y la base Android se están preparando. **Los marcadores reales todavía no están conectados**: API-Football requiere una clave y las consultas deben pasar por un backend seguro; nunca se debe incluir la clave dentro del APK o del código público. El plan gratuito publicado ofrece 100 solicitudes por día: https://www.api-football.com/pricing
Cobertura por temporada: https://www.api-football.com/coverage

## Derechos
CHENTE EN VIVO no redistribuye señales de televisión. Los partidos se abren mediante plataformas oficiales, respetando derechos territoriales, suscripciones y DRM. ENTEL informó que posee los derechos exclusivos de la División Profesional boliviana y advierte contra la retransmisión no autorizada: https://institucional.entel.bo/

## APK
El workflow `.github/workflows/android-apk.yml` genera un APK debug al actualizar el código. El APK de prueba no equivale a una versión release firmada. Para release se necesita una clave privada y sus secretos en GitHub.

## Pendiente antes del lanzamiento
1. Conectar backend seguro de marcadores y configurar API-Football.
2. Confirmar derechos, idioma y acceso desde Bolivia para cada partido/proveedor.
3. Probar en celulares y Android TV reales.
4. Firmar la versión release con una clave privada del propietario.
