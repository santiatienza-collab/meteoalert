
## ui-agent
- Sin peticiones a data/map/notifications. Posible mejora (feeds): exponer `lastKnown` de temperaturas en CurrentTemperatures ya usado solo vía fetchTemperatures.
- maps: WeatherMap solo recibe CommunityAlert de comunidades con alerta; para seleccionar una comunidad sin alertas desde el mapa haría falta un onMapClick (hoy solo se selecciona desde la lista Alertas).
- maps: no hay WorkManager; las notificaciones solo salen con la app abierta.
