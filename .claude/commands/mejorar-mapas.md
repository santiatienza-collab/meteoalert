---
description: Bucle de mejora del agente de mapas y notificaciones (medir → cambiar → ¿mejora? → aceptar)
argument-hint: "[objetivo opcional]"
---
Ejecuta el ciclo de mejora definido en CLAUDE.md con el subagente `maps-agent`. Objetivo: $ARGUMENTS (si vacío, elige la mejora de mayor impacto).

1. Crea/usa la rama `agent/mapas` (git init y commit inicial si no existe repo; avísame antes).
2. Lanza `maps-agent` para medir la base y aplicar UN cambio.
3. Compara antes/después. Si NO mejora: revierte, registra en `docs/agent-log/mapas.md` y reintenta con otro enfoque (máx. 5 fallos seguidos).
4. Si mejora: muéstrame diff + métricas y pregúntame con AskUserQuestion si acepto el cambio.
5. Aceptado → commit + log y continúa con la siguiente mejora. Rechazado → revierte, anota por qué y propón otra.
Para cuando yo diga basta o se agoten las ideas.
