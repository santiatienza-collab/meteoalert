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

## Iteración 3 (agent/feeds3): WIND «Viento», 13 alertas nuevas, Nieve y frío, puntos de mar
Antes (fixtures viejos 16-12-2026): 9 tipos, 15 alertas previsión (todas amarillas, 0 rojas), 50 tests, 3 peticiones (forecast, marine capitales, air).
Después (fixtures nuevos, mismos día/hora aprox.): 22 alertas de previsión (22 amarillas, 0 rojas, 0 rojas tras fusionar con oficial), 70 tests OK, 3 peticiones (forecast 280 KB, marine 34 puntos de mar, air).
Tipos nuevos que salen hoy: Nieve y frío por hielo en carretera (CLM, CYL, MAD), Mar de fondo (CNT, PVA), Calidad del aire (CAT, MAD). Calma el resto (no hay ola de calor, UV, incendio, inundación ni granizo en diciembre).
Decisiones:
- WIND: label «Viento». SNOW+COLD(+hielo en carretera) fusionados en SNOW_COLD «Nieve y frío»; roadNote = estimación + DGT. Heladas (FROST) solo si no hay SNOW_COLD. FEELS_LIKE solo si no hay HEAT ni SNOW_COLD.
- Oficial MeteoAlarm: tipos presentes hoy en el feed 1,2,3,4,5,6,7,10 (todos mapeados); 8 FIRE, 9 AVALANCHE, 11 FLOOD, 12 RAIN, >=13 OTHER. 7 (coastalevent) sigue siendo WAVES (no se creó otro «Costero» para no duplicar con el oleaje).
- Variables verificadas con curl (200 y datos): forecast relative_humidity_2m, apparent_temperature, uv_index, cape, lifted_index, past_days=3, daily tmax/tmin; air european_aqi, pm2_5, pm10, ozone; marine wave_period, swell_wave_height, swell_wave_period.
- flood-api (river_discharge) responde pero da caudal de la celda sin umbrales/periodo de retorno: no viable sin referencia, no se usa. Inundación = lluvia acumulada 24/48 h (incluye 72 h previas) con tope naranja.
- Oleaje: 34 puntos de mar (SeaPoints), una petición; se usa el punto con la ola más alta y se guardan lat/lon de su celda en WeatherAlert. Interior sin oleaje.
- DGT: https://nap.dgt.es/datex2/v3/dgt/SituationPublication/datex2_v37.xml responde 200 SIN clave (XML 4 MB, hoy 951 situationRecord, hay iceRoad/slipperyRoad/roadSurfaceInPoorCondition). infocar.dgt.es/datex2 da 502. NO integrado (4 MB por refresco, geolocalizar cada registro): propuesta futura, ver handoff. Mientras, roadNote dice «estimación» y remite a DGT 011 · infocar.dgt.es.
Sin verificar: umbrales regionales de ola de calor/incendio (genéricos), comportamiento con nieve real (hoy no nieva: probado con datos sintéticos), móvil.
