# ui-agent log

## Iteración 1 (agent/ui)
Antes: un mapa osmdroid propio + lista de alertas de un punto; sin tema de severidad, sin offline, sin notificaciones, sin tests ni previews.
Después: 3 pestañas (Mapa/Alertas/Info), MainViewModel con DataState (Loading/Success(+offlineError)/Error), refresco cada 10 min con la app visible + botón,
notificaciones (canales, permiso en contexto con explicación, naranja/roja de la comunidad seguida, deep link EXTRA_ALERT_KEY), tema M3 (dinámico, claro/oscuro, severidad AA con icono+texto).
Lógica pura en ui/AlertsLogic.kt con 6 tests (UiLogicTest). Dependencia añadida: material-icons-core.

| Criterio (0-10) | Antes | Después |
|---|---|---|
| Claridad visual / jerarquía | 4 | 8 |
| Accesibilidad | 3 | 7 |
| Material 3 / previews | 4 | 8 |
| Rendimiento / estado hoisted | 4 | 7 |

Puntuaciones estimadas por revisión de código (sin herramientas de medición).
Sin verificar: render real de mapa/radar, contraste medido, TalkBack, permiso en API 33+, deep link en dispositivo.
Pendiente: textos a strings.xml (hoy literales en español), selección de comunidad desde el mapa sin alertas, WorkManager, pull-to-refresh gestual.

## Iteración 2 (rediseño total, verificada en móvil real Android 16, 1080x2376)
Cambios: identidad tinta+cielo (tema propio claro/oscuro, dinámico desactivado por defecto), tipografía con jerarquía, iconos vectoriales (material-icons-extended),
sin TopAppBar; navegación inferior flotante; Alertas con hero (nº de avisos, más grave, edad de datos, fuente AEMET+previsión), tarjetas con acento lateral, resumen
de una línea (WeatherAlert.summary), insignias Oficial/Previsión, detalle expandible animado, filtros finos, esqueleto shimmer y estado de error.
Mapa: marca discreta, capas y regiones (Península/Baleares/Canarias) a todo el ancho con chips weight(1f) sin scroll, botón de ubicación arriba a la derecha,
hoja inferior arrastrable (<25%) sobre la barra de radar. El mapa permanece compuesto al cambiar de pestaña. Info: cabecera 112, niveles, notificaciones (reactivar), fuentes.
Cableado: MainViewModel.factory con AlertsRepository(FileAlertsStore(cacheDir/alerts.json)) + lastKnown al arrancar. Deep link: solo en primer arranque y se consume (removeExtra).
Estado separado: expandedId (lista), mapSelectedId (hoja), followedId (notificaciones, con interruptor en la tarjeta).
Avisos descartables con cruceta (48 dp, «Cerrar», SharedPreferences): permiso notificaciones, bienvenida, pista del mapa, sin conexión (reaparece con nuevo snapshot). «Volver a mostrar ayudas» en Info.
Verificado en móvil: cruces cierran y no reaparecen tras reiniciar; claro, oscuro y font_scale 1.3.
Autoevaluación (0-10): elegancia 8.5, sin solapamientos 8, jerarquía 8.5, coherencia 8.5, utilidad 8.5, sencillez 8 -> media ~8.4. Sin segunda iteración (orden de cierre).
Pendientes: la fila de regiones tapa pines del norte (Galicia/Cantabria) en la vista inicial; barra de radar usa glifo ◐ (objetivo táctil <48dp); textos de WeatherMap sin strings.xml;
AlertCheckWorker no comparte la caché en disco (feeds/maps); seleccionar comunidad sin avisos desde el mapa; tests de AlertsLogic.hero; revisar contraste medido y TalkBack.

## ui3 (agent/ui3): aviso<->mapa, Opciones, filtros fusionados, Jost, iconos nuevos
Implementado (build OK, tests OK; SIN verificar en movil: el dispositivo adb dejo de estar conectado a mitad de trabajo, no hay capturas ni puntuacion visual):
- Seleccion unica `UiState.selectedId` (mapa = encuadre + hoja; Alertas = tarjeta expandida). `openInAlerts(id)` selecciona, pide scroll (`scrollPending`) y filtra por comunidad solo si no tiene avisos visibles. Alertas: boton «Ver en mapa»; hoja del mapa: boton «Ver avisos» siempre visible.
- Opciones (SettingsSheet, engranaje en las 3 pestanas): modo Oscuro (POR DEFECTO)/Claro/Automatico, 4 paletas (Palette.kt), texto Normal/Grande (x1.15), velocidad del radar Normal/Lenta, notificaciones (interruptor + comunidad seguida), volver a mostrar ayudas. Persistido en `ui_prefs` (SettingsStore). Tema propio via `LocalDarkTheme` (ya no isSystemInDarkTheme); barras del sistema con enableEdgeToEdge segun el modo; Theme.Meteoalert oscuro + splash oscuro (values-v31).
- Alertas: un selector «Toda España ▾» (CommunityPicker) + boton «Tipos» (hoja con TypesGrid compartida con las capas del mapa; `hiddenTypes` es UNA fuente para filtro de Alertas y mapa). Sin chips ni cabecera «Comunidades»; solo se listan comunidades con avisos; estado vacio «Sin avisos en X». Info sin tarjeta de notificaciones ni «ayudas» (movidas a Opciones). Un solo aviso informativo a la vez (offline > permiso > bienvenida); ayuda de bienvenida unica para Mapa y Alertas.
- AlertGlyph en tarjetas/detalle/hoja/filtros (adios iconos provisionales); iconos redisenados en map/GlyphPainter.kt (trazo uniforme, redondeados); alias HEATWAVE/FEELS_LIKE->HEAT, HAIL->STORM, SWELL->WAVES. `roadNote` destacado con icono en el detalle (estimacion). MapAlert con lat/lon; relleno de comunidad calculado sin los tipos ocultos. «Temporal» -> «Viento». Info: atribucion IGN/CNIG (CC BY 4.0, es-atlas MIT), Jost (OFL), fuentes nuevas.
- Jost en display/headline/title/labelSmall y titulo de pantalla (ScreenTitleStyle 21sp SemiBold) igual en Mapa (sobre pastilla translucida), Alertas e Info.
- Radar: RADAR_FRAME_MS = 1120 (700 x 1,6), ajustable en Opciones (Lenta = 1800).
- Pastillas del mapa: margen 12 dp a los bordes, y clamp vertical entre controles superiores y barra de radar/navegacion.
- Textos de picker/capas/radar/WeatherMap a strings.xml. AlertCheckWorker usa FileAlertsStore (cache compartida) y respeta el interruptor de notificaciones.
Pendiente de verificar en movil: todas las capturas (claro/oscuro/1.3), solapes de la fila superior del mapa (titulo+engranaje+barra), legibilidad de iconos a 16-20 dp, destello al arrancar, Esri Dark Gray (ya era la fuente oscura del mapa; no se hizo curl nuevo).
