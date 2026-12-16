# Agente mapas
- RainViewer verificado (curl): host tilecache.rainviewer.com, 13 frames past (cada 10 min), nowcast vacío; tiles z<=7 OK, z>=8 devuelve placeholder 1370 B -> MAX_ZOOM=7 (osmdroid reescala).
- Nuevo: map/{MapModels,RadarFrames,WeatherMap}.kt, notifications/{AlertNotifier,AlertDedup}.kt, tests MapsLogicTest.
- Permisos añadidos: ACCESS_COARSE_LOCATION (pedido al pulsar el botón), POST_NOTIFICATIONS.
- Pendiente: WorkManager periódico; pedir POST_NOTIFICATIONS desde UI (ui-agent); manejar EXTRA_ALERT_KEY en MainActivity.
- Sin verificar: render en dispositivo, reescalado >z7, filtro de color de opacidad.

## Iteración 2 (verificada en móvil real, Android 16)
- CARTO Positron/Dark Matter YA NO son utilizables sin clave: devuelven teselas con marca de agua "API KEY" (ETag wm-*). Descartado. Se usa Esri Canvas World_Light/Dark_Gray_Base (sin clave, verificado con curl y en el móvil), claro/oscuro según tema del sistema, atribución visible.
- Marcadores: temperaturas como píldoras pequeñas (declutter por distancia en pantalla, extremas primero, no tapan alertas); alertas como pines por severidad (la roja encima).
- Controles glass: píldora única de chips (scroll), botón circular de ubicación abajo-dcha sobre la barra de radar, barra de radar fina (play/pausa dibujado, hora, slider fino) con opacidad plegable.
- Vista inicial: península + Baleares (bbox 44.0/4.8/35.6/-9.8). Canarias solo desplazando (incluirla dejaba España minúscula y, con declutter, sin temperaturas). Límites zoom 4..13 y de desplazamiento.
- Radar: se oculta con zoom > 9.5 y la barra muestra "Acerca menos". NO verificado en el móvil (no pude hacer zoom con adb).
- WorkManager: notifications/AlertCheckWorker (45 min, con red), lee ui_prefs/community, usa AlertsRepository + AlertNotifier (dedup compartida con la UI). Programado en MainActivity.onCreate (1 línea, fuera de ámbito, avisar al ui-agent). No verificado que dispare en el móvil.
- Pendiente: fundido del radar entre frames; Canarias en inset; la tarjeta de comunidad seleccionada (ui) tapa ~40% del mapa y el botón de ubicación -> ui-agent; textos del chip "Temp."; pedir POST_NOTIFICATIONS ya lo hace la UI.
