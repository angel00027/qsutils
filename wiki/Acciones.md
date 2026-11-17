# Sistema de acciones

[← Inicio](Home.md)

Casi todo en QSUtils (scheduler, códigos, recompensas de streamers, botones de los menús 3D) ejecuta **listas de acciones** con el formato `[TIPO] contenido`. Lo procesa `action/ActionExecutor`.

```yaml
actions:
  - "[message] &aHola %player%"
  - "[console] give %player% diamond 5"
  - "[title] &6¡Bien!;&fRecompensa recibida"
```

## Acciones generales

| Acción | Formato | Qué hace |
|---|---|---|
| `[message]` | `[message] texto` | Mensaje al jugador |
| `[broadcast]` | `[broadcast] texto` | Mensaje a todo el servidor |
| `[command]` | `[command] cmd` | Comando como el jugador (sin `/`) |
| `[console]` | `[console] cmd` | Comando por consola |
| `[title]` | `[title] título;subtítulo` | Título en pantalla |
| `[actionbar]` | `[actionbar] texto` | Texto sobre la barra de items |
| `[sound]` | `[sound] SONIDO;volumen;tono` | Sonido (ej. `ENTITY_PLAYER_LEVELUP;1;1`) |
| `[bossbar]` | `[bossbar] texto;COLOR;OVERLAY;segundos` | Bossbar temporal (por defecto `WHITE`, `PROGRESS`, 60 s) |
| `[discord]` | `[discord] texto` | Envía al webhook de Discord |
| `[velocity]` | `[velocity] …` | Mensaje de reinicio por canal de Velocity |

- El tipo no distingue mayúsculas (`[CONSOLE]` = `[console]`).
- Se aplican placeholders: `%player%` y PlaceholderAPI. Cada sistema añade los suyos (`%owner%` en streamers, `{name}` en integraciones…).

## Acciones extra de los menús 3D

Sólo en botones de `holomenus.yml` (ver [HoloMenu](HoloMenu.md#acciones-de-los-botones)):

| Acción | Qué hace |
|---|---|
| `[open] <menu>` | Abre otro menú en el mismo panel (guarda historial → botón *Volver*) |
| `[back]` | Menú anterior |
| `[next]` / `[prev]` / `[page] <n>` | Páginas |
| `[close]` | Cierra el panel (las acciones que siguen se ejecutan igual) |
| `[refresh]` | Vuelve a leer los botones *live* |
| `[<prefijo>-<algo>] arg` | Acción de una integración: `[kit-claim] vip`, `[crate-open] x`, `[pet-toggle] id`… y las de los **addons** |
| *texto sin corchetes* | Se trata como `[command]` |
