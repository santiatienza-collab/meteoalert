# feeds-agent log

## Iteración 1 (agent/feeds)
- Base: build OK, 7 tests. Alertas: 1 punto, 3 peticiones por punto, sin caché/reintentos/errores tipados.
- Cambios: Communities (19), AlertsRepository (+AlertsFeed, OpenMeteoAlertsFeed en lote), CurrentTemperatures + TempPoint,
  HttpGetter/withRetry/FeedError, OpenMeteoParser, WeatherAlert.startIso/endIso/advice, SafetyAdvice.
- Resultado: build OK, 18 tests, 19 comunidades en 3 peticiones (antes 57). Verificado con curl (multi-coordenada devuelve array, 200 en forecast/marine/air).
- AlertRules: el aviso de tormenta usaba la hora del primer hit (no del peor) y no filtraba NaN; corregido.
- Añadido testImplementation org.json (los stubs de Android no parsean en tests JVM).
- OpenMeteoSource.fetchAlerts(lat,lon) se mantiene sin cambios.

## Iteración 2 (agent/feeds2): falsos positivos «Peligro extremo» + fuente oficial + caché en disco
Diagnóstico (16-12-2026, fixtures reales en app/src/test/resources/fixtures):
- Open-Meteo da visibilidad 80-140 m durante varias horas en Murcia (weather_code 45 en 8 h), Rioja, Ceuta, Castilla y León, Aragón y Cataluña. La regla antigua (<=200 m en cualquier hora = ROJO) daba 6 comunidades en rojo.
- Avisos oficiales a la misma hora (MeteoAlarm/AEMET): ningún rojo en España; niebla solo AMARILLA en Aragón y Cataluña; nada en Murcia, Rioja, Ceuta ni Castilla y León. Tormenta: solo Galicia (amarillo), no Andalucía/Extremadura/Baleares como naranja.
- Canarias: calima 59 µg/m³ (máx. 48 h) disparaba amarillo con el umbral 50; la niebla naranja era visibilidad 260 m en 3 h del modelo.
- Fuentes oficiales: https://feeds.meteoalarm.org/api/v1/warnings/feeds-spain responde 200 sin clave (JSON 1,7 MB, 3 s con OkHttp; curl de Windows falla con -o o con gzip, usar --http1.1 sin -o). Los legacy atom/rss y feeds-portugal no respondieron (000). AEMET OpenData sin clave: 401. Por eso no se implementó cliente AEMET (MeteoAlarm ya trae los avisos AEMET).
Cambios: AlertRules con persistencia + topes (niebla máx. amarillo, calima/tormenta máx. naranja, rojo solo variables físicas extremas), lluvia 12 h y nieve 24 h acumuladas, umbrales de oleaje 4/6/8 m y calima 100/250/500; WeatherAlert.source/summary/zones; MeteoAlarmFeed + parser (zonas EMMA_ID -> comunidad); AlertMerger/MergedAlertsFeed; AlertsStore/FileAlertsStore (caché en disco) + AlertsSnapshot.ageMs/officialAvailable + AlertsRepository.lastKnown().
Resultado con los datos reales: alertas ROJAS 6 -> 0; comunidades en rojo 6 -> 0; alertas totales previsión 18 -> 15 (todas amarillas); tests 29 -> 50, 0 fallos; build OK.
Sin verificar: umbrales exactos de Meteoalerta por zona (aquí genéricos, marcados orientativos); correspondencia EMMA_ID->comunidad deducida de las areaDesc del feed (rangos contiguos), sin documentación oficial; comportamiento en móvil real (no se usó adb).
