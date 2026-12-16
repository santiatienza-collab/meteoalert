# feeds-agent log

## Iteración 1 (agent/feeds)
- Base: build OK, 7 tests. Alertas: 1 punto, 3 peticiones por punto, sin caché/reintentos/errores tipados.
- Cambios: Communities (19), AlertsRepository (+AlertsFeed, OpenMeteoAlertsFeed en lote), CurrentTemperatures + TempPoint,
  HttpGetter/withRetry/FeedError, OpenMeteoParser, WeatherAlert.startIso/endIso/advice, SafetyAdvice.
- Resultado: build OK, 18 tests, 19 comunidades en 3 peticiones (antes 57). Verificado con curl (multi-coordenada devuelve array, 200 en forecast/marine/air).
- AlertRules: el aviso de tormenta usaba la hora del primer hit (no del peor) y no filtraba NaN; corregido.
- Añadido testImplementation org.json (los stubs de Android no parsean en tests JVM).
- OpenMeteoSource.fetchAlerts(lat,lon) se mantiene sin cambios.
