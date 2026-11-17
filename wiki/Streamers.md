# Streamers

[← Inicio](Home.md)

Perfiles de creadores de contenido dentro del servidor, con sus redes, votos de los jugadores y recompensas por votos.

## Para los streamers

- **Configurar el perfil**: menú de setup (`streamer.gui` en `config.yml`) con un botón por plataforma — **Twitch, YouTube, Kick, TikTok**. Al pulsar una, se escribe el usuario/URL en el chat.
- **`/live <plataforma>`** (`qsutils.live`): anuncia que estás en directo (con cooldown `live.cooldown`, por defecto 30 s).

## Para los jugadores

- **`/streamers`**: lista de streamers → perfil con cabeza, plataformas y botón de **votar** (`streamer-gui` define tamaños y slots).
- **`/points <info|give|take|set>`**: puntos de canjeo.

## Administración

- `/editstream`, `/adminstreamer <create|edit> <id>` (`qsutils.streamer.admin`): editar perfiles desde un menú.
- `/qsutils streamer addvote|resetvotes|votes <dueño>`.
- Datos en `streamers.yml`.

## Recompensas por votos

```yaml
streamer-rewards:
  5:
    - "[MESSAGE] &aHas alcanzado 5 votos!"
    - "[SOUND] ENTITY_PLAYER_LEVELUP"
    - "[CONSOLE] give %owner% diamond 3"
  10:
    - "[BROADCAST] &b%owner% ha llegado a 10 votos!"
  25:
    - "[TITLE] &6STREAMER;&f25 votos alcanzados"
```

`%owner%` = el streamer. Acciones: ver [Sistema de acciones](Acciones.md).

## Placeholders

`%qsutils_votes_<dueño>%`, `%qsutils_my_votes%`, `%qsutils_top_votes_<n>%`, `%qsutils_top_owner_<n>%`, `%qsutils_stream_url_<dueño>%`, `%qsutils_stream_user_<plataforma>%`.
