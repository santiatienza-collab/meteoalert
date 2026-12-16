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
