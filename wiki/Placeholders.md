# Placeholders

[← Inicio](Home.md)

## PlaceholderAPI: `%qsutils_…%`

### Traductor de otros placeholders

Envuelven **otro placeholder** (escrito sin los `%`) y transforman su resultado.
Ejemplo: `%qsutils_color_luckperms_prefix%` = el prefijo de LuckPerms con sus colores HEX/MiniMessage pasados a legacy.

| Placeholder | Resultado |
|---|---|
| `%qsutils_color_<placeholder>%` · `legacy_` | HEX / MiniMessage → códigos legacy (`§6`, `§7`…) |
| `%qsutils_strip_<placeholder>%` · `plain_` | Sin colores |
| `%qsutils_clean_<placeholder>%` | Sin colores (salida legacy limpia) |
| `%qsutils_upper_<placeholder>%` / `lower_` | Mayúsculas / minúsculas |
| `%qsutils_raw_<placeholder>%` | Valor tal cual |
| `%qsutils_parse_<placeholder>%` | Procesa dos veces (placeholders anidados) |

Sirve para plugins que no entienden `<#ffaa00>` o `&#FFAA00` (scoreboards, hologramas antiguos…): el traductor los pasa al color legacy más cercano. Si el placeholder interno no existe devuelve vacío.

### Streamers

| Placeholder | Resultado |
|---|---|
| `%qsutils_votes_<dueño>%` | Votos de ese streamer |
| `%qsutils_my_votes%` | Tus votos |
| `%qsutils_top_votes_<n>%` / `%qsutils_top_owner_<n>%` | Ranking por votos |
| `%qsutils_stream_url_<dueño>%` | URL del directo |
| `%qsutils_stream_user_<plataforma>%` | Usuario de esa plataforma |

### Scheduler

| Placeholder | Resultado |
|---|---|
| `%qsutils_countdown_<tarea>%` | Tiempo restante de una tarea `COUNTDOWN` (ej. `5m 30s`) |

## Placeholders propios `{…}` (sin PlaceholderAPI)

Se usan en **chat, tablist, placas y HUD**. Lista completa en el juego con `/placa ayuda`.

`{jugador}` `{dinero}` `{dinero_exacto}` `{rango}` `{sufijo}` `{grupo}` `{ping}` `{ping_color}` `{mundo}` `{x}` `{y}` `{z}` `{hora}` `{hora24}` `{clima}` `{clima_icono}` `{vida}` `{vida_max}` `{comida}` `{nivel}` `{asesinatos}` `{muertes}` `{online}` `{max_jugadores}` `{tps}`

Las **integraciones de los menús 3D** tienen sus propios `{placeholders}` (ver [HoloMenu: integraciones](HoloMenu-Integraciones.md)).
