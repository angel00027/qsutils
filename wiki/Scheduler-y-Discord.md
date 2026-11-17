# Scheduler y Discord

[← Inicio](Home.md)

## Scheduler (tareas automáticas)

En `config.yml → scheduler`. Zona horaria propia (`timezone: "America/Guayaquil"`). Se gestiona también con el menú `/schedadmin` y con `/qsutils scheduler <run|reset|stop> <tarea>`.

| Tipo | Campos | Cuándo se ejecuta |
|---|---|---|
| `ONCE` | `date`, `time` | Una vez en esa fecha/hora |
| `DAILY` | `time` | Todos los días |
| `WEEKLY` | `day` (`SUNDAY`…), `time` | Cada semana |
| `MONTHLY` | `day` (1-31), `time` | Cada mes |
| `INTERVAL` | `every` (`30m`), `run-on-start` | Cada X tiempo |
| `COUNTDOWN` | `duration`, `time` (+ `day` semanal o `month`+`day` anual), `announce-at` | Temporizador con inicio/avisos/fin |

```yaml
scheduler:
  timezone: "America/Guayaquil"
  tasks:
    reinicio_diario:
      enabled: true
      type: DAILY
      time: "04:00:00"
      actions:
        - "[broadcast] &cReinicio diario"
        - "[console] restart"

    evento_semanal:
      enabled: true
      type: COUNTDOWN
      duration: "2h"
      day: SATURDAY
      time: "21:00:00"
      announce-at: [10m, 5m, 1m]
      start-actions:    ["[broadcast] &aEvento iniciado"]
      announce-actions: ["[broadcast] &eQuedan %qsutils_countdown_evento_semanal%"]
      end-actions:      ["[broadcast] &cEvento terminado"]
```

- Tareas normales usan `actions`; las `COUNTDOWN` usan `start-actions`, `announce-actions` y `end-actions`.
- `%qsutils_countdown_<tarea>%` da el tiempo restante.
- Acciones disponibles: ver [Sistema de acciones](Acciones.md).

## Discord (webhooks)

En `config.yml → discord`:

```yaml
discord:
  webhook: "https://discord.com/api/webhooks/..."   # global (fallback)
  username: "QSUtils"
  avatar: "https://..."
  send-to-minecraft: true
  broadcasts:
    join:                                  # mensaje simple
      message: "🟢 %player_name% ha entrado"
    event:                                 # embed completo
      webhook: "https://discord.com/api/webhooks/..."   # webhook propio (opcional)
      embed:
        title: "🎉 Evento iniciado"
        description: ["Línea 1", "Línea 2"]
        color: 65280
        footer: "QSUtils"
        author: "Sistema de Eventos"
        thumbnail: "https://..."
        image: "https://..."
      minecraft:                           # lo que se ve en el juego
        message: ["&aUn evento ha comenzado"]
```

- `/qsutils discord announce <mensaje>` — anuncio rápido.
- `/qsutils discord broadcast <tipo>` — envía `broadcasts.<tipo>`.
- La acción `[discord] texto` se puede usar desde el scheduler, códigos, menús…
- Admite PlaceholderAPI.
