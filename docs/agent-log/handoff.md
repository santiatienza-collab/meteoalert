
## ui-agent
- Sin peticiones a data/map/notifications. Posible mejora (feeds): exponer `lastKnown` de temperaturas en CurrentTemperatures ya usado solo vía fetchTemperatures.
- maps: WeatherMap solo recibe CommunityAlert de comunidades con alerta; para seleccionar una comunidad sin alertas desde el mapa haría falta un onMapClick (hoy solo se selecciona desde la lista Alertas).
- maps: no hay WorkManager; las notificaciones solo salen con la app abierta.

## feeds2 -> ui / maps (API nueva)
- WeatherAlert: nuevos campos con valor por defecto `source: AlertSource` (OFFICIAL/FORECAST), `summary: String` (una línea para la lista; usar en vez de detail), `zones: List<String>` (oficiales).
- AlertsSnapshot: `officialAvailable`, `ageMs(now)` ("actualizado hace X"). AlertsResult.Error.cached ahora también viene de disco.
- Caché en disco: MainViewModel crea `AlertsRepository()` sin store. Para activarla (UI): `AlertsRepository(store = FileAlertsStore(File(context.cacheDir, "alerts.json")))` y pintar `repo.lastKnown()` al arrancar.
- Sugerencia UI: distinguir OFFICIAL (insignia "AEMET") de FORECAST ("previsión"); la severidad de mapa ya sale de maxSeverity() sin cambios.
