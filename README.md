# Chente IPTV

Aplicación gratuita en desarrollo para Android TV Box, Smart TV y celulares.

## Alcance aprobado
La aplicación tiene dos secciones principales:

1. **Fútbol en vivo**
   - Agenda de partidos y competiciones.
   - Catálogo deportivo organizado por países y categorías.
   - Prioridad latinoamericana: Argentina, Brasil, Bolivia, Perú, Colombia, México, Uruguay, Chile y otros países.
   - Cobertura europea complementaria.
   - ESPN, DSports, TNT Sports, TyC Sports y otros canales premium solo mediante acceso autorizado; no se promete acceso gratuito ni se simula disponibilidad.

2. **Música**
   - Radios por internet y señales musicales disponibles.
   - Conciertos y transmisiones en vivo cuando exista una fuente válida.
   - Lista musical integrada y botón para actualizarla.

## Experiencia
- Interfaz sencilla para Android TV Box, Smart TV y celulares.
- Reproductor integrado.
- Catálogos configurados dentro de la aplicación; el usuario no necesita importar listas M3U manualmente.
- Sin películas, series, taxis, delivery ni sección para adultos.

## Estado honesto
La app sigue en desarrollo. Las listas públicas pueden cambiar, quedar fuera de línea o tener restricciones regionales. Que un canal aparezca en un listado no garantiza que la señal funcione ni que esté autorizada para retransmisión en Bolivia. La reproducción debe verificarse con pruebas reales en dispositivos.

## APK Android
GitHub Actions genera un APK debug de prueba. El workflow también puede generar un APK release firmado cuando se configuren estos secretos privados del repositorio:
- `CHENTE_KEYSTORE_BASE64`: archivo JKS codificado en Base64.
- `CHENTE_KEYSTORE_PASSWORD`: contraseña del almacén.
- `CHENTE_KEY_ALIAS`: alias de la clave.
- `CHENTE_KEY_PASSWORD`: contraseña de la clave.

Conserva el archivo JKS y sus contraseñas de forma privada. No los subas al repositorio ni los compartas en el chat. Si los secretos no están configurados, solo se genera el APK debug; no se presenta como versión final.

## Pendiente antes del lanzamiento
1. Completar y revisar las pruebas de interfaz Android.
2. Probar reproducción real de radios y señales deportivas disponibles.
3. Probar navegación y reproducción con control remoto en una TV Box y en celulares reales.
4. Configurar firma privada y generar el APK release firmado.
5. Obtener fuentes y autorizaciones válidas para cualquier canal premium que se quiera ofrecer.
