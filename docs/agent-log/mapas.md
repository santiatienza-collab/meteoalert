# Agente mapas
- RainViewer verificado (curl): host tilecache.rainviewer.com, 13 frames past (cada 10 min), nowcast vacío; tiles z<=7 OK, z>=8 devuelve placeholder 1370 B -> MAX_ZOOM=7 (osmdroid reescala).
- Nuevo: map/{MapModels,RadarFrames,WeatherMap}.kt, notifications/{AlertNotifier,AlertDedup}.kt, tests MapsLogicTest.
- Permisos añadidos: ACCESS_COARSE_LOCATION (pedido al pulsar el botón), POST_NOTIFICATIONS.
- Pendiente: WorkManager periódico; pedir POST_NOTIFICATIONS desde UI (ui-agent); manejar EXTRA_ALERT_KEY en MainActivity.
- Sin verificar: render en dispositivo, reescalado >z7, filtro de color de opacidad.
