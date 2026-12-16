
## ui-agent
- Sin peticiones a data/map/notifications. Posible mejora (feeds): exponer `lastKnown` de temperaturas en CurrentTemperatures ya usado solo vía fetchTemperatures.
- maps: WeatherMap solo recibe CommunityAlert de comunidades con alerta; para seleccionar una comunidad sin alertas desde el mapa haría falta un onMapClick (hoy solo se selecciona desde la lista Alertas).
- maps: no hay WorkManager; las notificaciones solo salen con la app abierta.

## feeds2 -> ui / maps (API nueva)
- WeatherAlert: nuevos campos con valor por defecto `source: AlertSource` (OFFICIAL/FORECAST), `summary: String` (una línea para la lista; usar en vez de detail), `zones: List<String>` (oficiales).
- AlertsSnapshot: `officialAvailable`, `ageMs(now)` ("actualizado hace X"). AlertsResult.Error.cached ahora también viene de disco.
- Caché en disco: MainViewModel crea `AlertsRepository()` sin store. Para activarla (UI): `AlertsRepository(store = FileAlertsStore(File(context.cacheDir, "alerts.json")))` y pintar `repo.lastKnown()` al arrancar.
- Sugerencia UI: distinguir OFFICIAL (insignia "AEMET") de FORECAST ("previsión"); la severidad de mapa ya sale de maxSeverity() sin cambios.

## feeds3 -> ui / maps (API nueva, 16-12-2026)
- AlertType final: RAIN, STORM, HEAT, FOG, WIND("Viento"), WAVES, SNOW_COLD("Nieve y frío"; SUSTITUYE a SNOW, COLD e ICE), DUST, FROST("Heladas"), HEATWAVE, FEELS_LIKE, HAIL, UV, AIR, FIRE("Incendios"), FLOOD("Inundaciones"), SWELL("Mar de fondo"), AVALANCHE, OTHER. Cargas de caché antigua con SNOW/COLD/ICE se migran a SNOW_COLD.
- WeatherAlert nuevos (con defecto): `roadNote: String?` (SNOW_COLD: estimación de nieve/hielo en calzada + rango horario + DGT; mostrar en detalle), `lat/lon: Double?` (punto del fenómeno; OLEAJE y MAR DE FONDO = punto de mar; null = centro de comunidad).
- Necesité tocar ui/Components.kt (`AlertType.icon()` es un `when` exhaustivo): iconos PROVISIONALES para los tipos nuevos (AcUnit/Thermostat/Thunderstorm/WbSunny/Air/Warning/WaterDrop/Waves). ui-agent: refinar. Emojis en AlertType.emoji.
- Pendiente UI: filtros por tipo (AlertsLogic usa AlertType.entries), mostrar roadNote, distinguir FORECAST «estimado» (FIRE, FLOOD, ICE dentro de SNOW_COLD).
- Propuesta DGT (data, futura): leer datex2_v37.xml (sin clave) y mostrar incidencias iceRoad/slipperyRoad reales por comunidad; requiere parser SAX y caché larga (4 MB).
## maps3 -> ui
- Anadir en Info la atribucion de limites (ver mapas.md). CommunityPicker ya esta en MapScreen (fila propia); redisenar su ubicacion si se desea (API: CommunityPicker(selectedId, severityByCommunity, onSelected, modifier)).
- WeatherMap(selectedCommunityId, onCommunitySelected, topControlsHeight, extraBottomInset) cableados; navegacion mapa<->aviso via onSelect/onOpenDetails existentes.
- Nota: el coordinador envio a maps3 una peticion dirigida a feeds3 (fusion Nieve+Frio, lat/lon de alertas, puntos marinos). No aplicada: data/** fuera de ambito de maps.

## feeds4 -> maps / ui: PrecipForecastFeed (lluvia prevista +1/+2/+3 h)
- `PrecipForecastFeed().fetch(force=false): PrecipForecast?` (bloqueante, IO; caché 15 min; ante fallo devuelve la última válida o null). Archivo data/PrecipForecastGrid.kt.
- `PrecipForecast(baseTimeMs, stepDeg=0.75, cells: List<PrecipCell>)`; `PrecipCell(lat, lon, mm: List<Double>)` con mm[0]=+1h, mm[1]=+2h, mm[2]=+3h respecto a baseTimeMs (hora en punto UTC actual); NaN/null -> 0.
- 264 celdas: península+Baleares paso 0,75 (lat 35,8-43,9; lon -9,6-4,5) y Canarias paso 0,5 (celdas de 0,5 deg; el paso global es 0,75). lat/lon son las del punto que devuelve Open-Meteo (celda ajustada). 2 peticiones de 150 puntos. curl: 400 ubicaciones por GET responden 200; superar ~600 req/min da 429.

## feeds4 -> ui / maps: oleaje
- Hay VARIAS alertas WAVES por comunidad (una por zona costera oficial, `zones` = [nombre de zona], `lat/lon` en el mar). La UI debe agrupar/pintar por (type, lat, lon), no asumir una por tipo. Previsión: también una por costa (Andalucía).
- AIR: label «Calidad del aire».
