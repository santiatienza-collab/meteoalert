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

## Iteracion 3 (maps3): comunidades en el mapa
- Datos: es-atlas 0.6.0 (martgnz, MIT) = CNIG/IGN "Equipamiento Geografico de Referencia Nacional", datos CC BY 4.0 (https://www.ign.es/resources/licencia/Condiciones_licenciaUso_IGN.pdf). Convertido con un script node (TopoJSON->GeoJSON, ids INE->Communities.id, sin Gibraltar) a app/src/main/assets/ccaa.geojson (112 KB, 19 features, 4 decimales; Canarias/Baleares multipoligono en su sitio real).
- ATRIBUCION para Info (ui): "Limites autonomicos: (c) Instituto Geografico Nacional (CNIG), CC BY 4.0, via es-atlas (MIT)".
- Nuevo: map/CommunityShapes.kt (parseo, bbox, punto-en-poligono, CameraMath.fit, loader con cache de proceso), map/CommunitiesOverlay.kt (un solo overlay, un Path reutilizado, descarte por bbox visible), map/CommunityPicker.kt (pildora + hoja con buscador sin acentos, punto de severidad + texto).
- WeatherMap: nuevos params con defecto: showCommunities, selectedCommunityId, severityByCommunity, onCommunitySelected(id?), communityShapes, topControlsHeight, extraBottomInset. Toque en comunidad (o en el mar -> null) llama onCommunitySelected; camara anima al encuadre de la seleccionada y vuelve a Espana al deseleccionar.
- Encuadre inicial/regiones descuentan los controles (CameraMath.fit): ya no hay pines bajo los chips. SCROLL_LIMIT ampliado (el limite norte antiguo recortaba el encuadre).
- Radar: play y opacidad con zona tactil 48 dp.
- MapScreen (minimo): CommunityPicker bajo los chips de capas, selectedCommunityId=state.mapSelectedId, mide altura de controles.
- Medido en movil: gfxinfo tras 8 swipes con capa de poligonos: 151 frames, 4.6% janky, p90 18 ms, p95 20 ms (sin tocar el overlay hace falta nada mas).
- Tests: CommunityShapesTest (ids == Communities, <400 KB, punto en poligono, bbox, fit, busqueda).
- Pendiente: Ceuta/Melilla son poligonos diminutos (tocar con precision, tienen pin); interaccion con la hoja de comunidad (extraBottomInset fijo 150 dp); textos del picker a strings.xml (ui); relleno bajo el radar no probado en oscuro.

## Iteracion 4 (maps3): iconos por tipo y controles minimalistas
- Antes: pin "!" de severidad maxima por comunidad; 4 filas de controles (marca, capas, comunidad, regiones) que ocupaban ~790 px de 2376. Despues: marca discreta + UNA barra fina (comunidad | capas) + boton de ubicacion (~370 px). Capturas: despues_inicial.png (antes) vs v3_inicial.png / v3_demo3.png / v3_gal.png / v3_capas.png / v3_fuente13.png (fuente 1.3) / v3_oscuro.png en el scratchpad.
- map/MapAlert.kt: MapAlert(communityId, typeKey, severity, lat?, lon?), AlertIcons (15 tipos: FLOOD RAIN STORM WIND FROST WAVES SNOW_COLD HEAT FOG DUST UV AIR FIRE AVALANCHE COASTAL; alias SNOW/COLD->SNOW_COLD; clave desconocida -> icono "!"), siluetas dibujadas con Canvas (sin emojis), AlertGrouping (rojas primero, filtra tipos ocultos, cuenta).
- map/AlertGlyphsOverlay.kt: zoom < 7 y comunidad no seleccionada = pastilla (hasta 3 iconos + "+N", color de la severidad maxima, declutter con posiciones alternativas, dentro de pantalla y fuera de los controles); zoom >= 7 o seleccionada = icono suelto por tipo; con lat/lon (mar) se coloca en ese punto, sin ellos en fila bajo el ancla de la comunidad (punto que cae dentro de su contorno). Las temperaturas evitan las pastillas.
- map/MapLayersSheet.kt: MapLayersButton = UN solo componente (hoja con interruptores Radar/Temperaturas/Avisos + tipos de aviso con icono, nombre y n.o de comunidades activas; Todos/Ninguno). Sustituye a chips de capas y leyenda/filtro.
- Se elimina la fila Peninsula/Baleares/Canarias (el CommunityPicker incrustado, "Toda Espana", las sustituye).
- Marca: Jost Light (Google Fonts, SIL OFL 1.1, variable, res/font/jost.ttf; licencia en docs/third_party/OFL-Jost.txt), tracking 4 sp, halo del color de fondo. En API < 26 se usa el peso por defecto del fichero.
- Datos de prueba: map/DebugAlerts.kt (todos los tipos + puntos de mar); solo si la app es depurable (FLAG_DEBUGGABLE): pulsacion larga sobre la marca los activa/desactiva. En release no se pueden activar.
- Reales: MapScreen convierte WeatherAlert.type.name -> typeKey (SNOW/COLD se normalizan a SNOW_COLD); cuando WeatherAlert tenga lat/lon (feeds3) basta pasarlos a MapAlert.
- Tests: AlertIconsTest (alias, claves desconocidas, 15 tipos, agrupacion, muestras de debug).
- Pendiente: iconos revisados solo a ojo en el movil (WIND/FOG/WAVES se distinguen pero son parecidos a tamano muy pequeno); textos de la hoja a strings.xml (ui); el relleno de comunidades solo usa severidad total, no por tipo oculto.

## Iteracion 5 (maps4): oleaje en el mar, icono AIR/DUST, prevision en la barra de tiempo
- ESTADO: build + tests OK. NO verificado en el movil: el dispositivo se desconecto de adb durante el trabajo (sin emulador). Solo hay captura "antes" (scratchpad m4_antes0.png: oleaje dentro de las pildoras, AIR = "PM"). Pendiente de revisar visualmente: marinos en el mar, iconos AIR/DUST a 16-20 dp, barra con previsión.
- Marinos (WAVES/SWELL/COASTAL via AlertIcons.normalize): MarineAlerts.resolve(alerts, shapes) -> sin lat/lon, o con punto en tierra, usa CoastalFallback.points (por comunidad, test: ninguno dentro de ccaa.geojson); interior = se descarta. AlertGrouping.split -> (grupos de tierra, marinos). AlertGlyphsOverlay.marine: icono suelto con ondas concentricas en el punto, a cualquier zoom, declutter propio (+N entre marinos), las pildoras de tierra los esquivan. Toque -> comunidad (mismo callback). Comunidad seleccionada: encuadre = bounds + puntos de mar (+0,25 grados).
- Iconos: AIR = mascarilla con pliegues + particulas; DUST = medio sol velado sobre puntos.
- Prevision: map/Forecast.kt (ForecastCell/ForecastGrid, PrecipScale, ForecastField bilineal, ForecastRaster, Timeline, ForecastDemo), map/ForecastOverlay.kt (1 bitmap suavizado por hora). WeatherMap(forecast: ForecastGrid? = null). Barra unica radar + 3 frames, muesca/etiqueta "Ahora", insignia "Previsión", play recorre todo; forecast null = solo radar. Demo: pulsacion larga en la marca activa un frente sintetico.
- Strings nuevas (ui): radar_forecast, radar_now.
