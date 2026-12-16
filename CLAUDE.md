# Meteoalert — app Android de alertas meteorológicas

Kotlin + Jetpack Compose (Material 3). Paquete: `com.meteoalert.miapp`.

## Equipo de 3 agentes (subagentes en `.claude/agents/`)
| Agente | Ámbito | Comando |
|---|---|---|
| `ui-agent` | Interfaz gráfica (`ui/`, temas, accesibilidad, animaciones) | `/mejorar-ui` |
| `feeds-agent` | Feeds de datos (API, repositorio, caché, modelos) | `/mejorar-feeds` |
| `maps-agent` | Mapas y notificaciones (mapa, alertas, geofencing, canales) | `/mejorar-mapas` |

Cada agente trabaja SOLO en su ámbito, en su propia rama `agent/<nombre>`.

## Ciclo de mejora (igual para los 3, independiente por agente)
1. **Medir base**: build + tests + métricas del agente (ver su fichero).
2. **Proponer y aplicar** UN cambio pequeño y concreto.
3. **Medir otra vez** y comparar con la base.
4. **¿Ha mejorado?**
   - NO → `git restore`/revertir el cambio, anotar el motivo en `docs/agent-log/<agente>.md`, proponer otro enfoque y volver al paso 2 (máx. 5 intentos seguidos sin mejora → parar y avisar).
   - SÍ → mostrar al usuario diff + métricas y **pedir aceptación**.
5. **¿Aceptado?**
   - SÍ → commit en la rama del agente, actualizar log, nueva base, volver al paso 2.
   - NO → revertir, registrar el rechazo (y por qué) y proponer otra cosa.
El usuario siempre decide el merge a `main`. Nunca hacer push sin que lo pida.

## Reglas comunes
- Compilar con `./gradlew assembleDebug testDebugUnitTest` antes de dar un cambio por bueno.
- No tocar el ámbito de otro agente; si hace falta, dejarlo anotado en `docs/agent-log/handoff.md`.
- Nada de secretos/API keys en el repo (usar `local.properties`).

## Producto
App de **alertas meteorológicas** para mantener a la población prevenida y segura. Interfaz moderna y simple.
Alertas objetivo: lluvias, tormentas, calor, niebla, temporal (viento), oleaje, nieve, frío extremo, calima.
Severidad en 3 niveles (amarillo/naranja/rojo, como los avisos oficiales).

## Stack y fuentes (solo APIs públicas)
- Mapa: **OpenStreetMap vía osmdroid** (sin clave).
- Datos sin clave: **Open-Meteo** (forecast, marine, air-quality/dust → `data/OpenMeteoSource.kt`). Reglas en `data/AlertRules.kt` (con tests).
- Pendiente (feeds-agent): avisos oficiales **AEMET OpenData** (clave gratuita en `local.properties`) y **MeteoAlarm** (CAP), y fusionarlos con las alertas calculadas.
- Pendiente (maps-agent): capa de avisos/radar en el mapa, ubicación del usuario, notificaciones por severidad.
