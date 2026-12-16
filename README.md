# Meteoalert

App Android de **alertas meteorológicas** para mantener a la población prevenida y segura.

- Avisos por comunidad autónoma: lluvias, tormentas, calor, niebla, temporal, oleaje, nieve, frío extremo y calima.
- Avisos **oficiales de AEMET** (vía MeteoAlarm) combinados con previsión de Open-Meteo.
- Mapa con **radar en tiempo real** (RainViewer), temperaturas actuales y avisos por comunidad.
- Notificaciones por severidad, también en segundo plano.

Solo APIs públicas y sin clave: Open-Meteo, MeteoAlarm, RainViewer, OpenStreetMap / Esri.
Esta app no sustituye a los avisos oficiales de AEMET ni al 112.

## Compilar
Abre la carpeta en Android Studio y ejecuta `app`, o: `./gradlew assembleDebug` (APK en `app/build/outputs/apk/debug/`).

## Web
La página del proyecto está en `docs/` (GitHub Pages: Settings → Pages → rama `main`, carpeta `/docs`).
