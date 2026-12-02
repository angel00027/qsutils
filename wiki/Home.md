# QSUtils — Wiki

**QSUtils** (`qsutils` v3.3) es el plugin "navaja suiza" del servidor: menús holográficos 3D, anuncios en mapas, streamers, códigos canjeables, scheduler de tareas, Discord, chat, tablist, placas de nombre, HUD, ascensores, crafteos y más.

- **Plataforma:** Paper / Purpur 1.21+ (`api-version: 1.21`, probado en 1.21.11)
- **Java:** 21
- **Bedrock:** compatible vía Geyser + Floodgate (los menús 3D se convierten en formularios)

---

## Índice

| Página | Qué explica |
|---|---|
| [Instalación y compilación](Instalacion.md) | Dependencias, carpeta de configs, cómo compilar y desplegar |
| [Comandos y permisos](Comandos-y-permisos.md) | Todos los comandos y nodos de permiso |
| [Sistema de acciones](Acciones.md) | `[message]`, `[console]`, `[title]`… usado en todo el plugin |
| [Placeholders](Placeholders.md) | `%qsutils_…%` (PlaceholderAPI) y `{placeholders}` propios |
| [Menús 3D (HoloMenu)](HoloMenu.md) | **Cómo funciona por dentro** y cómo configurarlo |
| [HoloMenu: integraciones](HoloMenu-Integraciones.md) | QsKit, QsCrates, QsPets, QsClan, qsjobs, QsCosmetics, QsProteccion, QsRecompensas |
| [HoloMenu: vistas previas 3D](HoloMenu-Vistas-previas.md) | Mobs, BetterModel y **ModelEngine** al lado del menú |
| [HoloMenu: Bedrock](HoloMenu-Bedrock.md) | Formularios Floodgate y el pack QsHoloForms |
| [**Guía para desarrolladores (addons)**](Desarrolladores-Addons.md) | API pública para que otro plugin cree menús e integraciones |
| [Scheduler y Discord](Scheduler-y-Discord.md) | Tareas programadas, cuentas atrás, webhooks |
| [Códigos y eventos](Codigos.md) | `/code`, `/admincode`, `events.yml` |
| [Streamers](Streamers.md) | `/live`, `/streamers`, votos y recompensas |
| [Anuncios y pósters](Anuncios.md) | Carteles con imágenes en marcos, botones, tienda de anuncios |
| [Ascensores y crafteos](Ascensores-y-Crafteos.md) | Bloques ascensor y recetas con tiempo/dinero/requisitos |
| [Chat, tablist, placas y HUD](Chat-Placas-HUD.md) | `/chat`, `/placa`, `/qsbar`, `tablist.yml` |
| [Comandos por grupo](Comandos-por-grupo.md) | `/comandos`, `comandos.yml`: autocompletado y bloqueo por grupo |
| [QsWiki](QsWiki.md) | `/wiki`: wiki del servidor en menús 3D (addon) |

---

## Mapa del código

```
org.qs.qsutils
├── Qsutils.java              ← clase principal (onEnable registra todo)
├── api/                      ← API PÚBLICA para addons (HoloMenuAPI + eventos)
├── action/                   ← motor de acciones [message] [console] ...
├── holomenu/                 ← menús holográficos 3D
│   └── integration/          ← conexión con QsKit, QsCrates, QsPets...
├── ads/                      ← anuncios en mapas, pósters, tienda de anuncios
├── streamer/                 ← perfiles de streamers, votos, recompensas
├── codes/                    ← códigos canjeables por evento
├── scheduler/ util/SchedulerManager ← tareas programadas
├── discord/                  ← webhooks
├── chat/                     ← chat, canales, tags, tablist
├── nameplate/                ← placas sobre la cabeza, bossbars/HUD, fuentes del pack
├── elevator/                 ← bloques ascensor
├── craft/                    ← recetas propias con cola de tiempo
├── shop/ item/ gui/          ← tienda simple, items guardados
└── placeholder/              ← expansión %qsutils_...%
```

## Archivos de configuración (`plugins/qsutils/`)

| Archivo | Sistema |
|---|---|
| `config.yml` | general, live, pósters, Discord, scheduler, streamers, ascensores, indicador de páginas de anuncios |
| `messages.yml` | mensajes |
| `holomenus.yml` + `holomenus/*.yml` | menús 3D |
| `events.yml` | eventos de códigos |
| `crafts.yml` | recetas de crafteo |
| `shop.yml` | tienda |
| `streamers.yml` | datos de streamers |
| `chat.yml`, `tablist.yml` | chat y tab |
| `nameplates.yml`, `bossbars.yml`, `nameplates/` | placas, HUD, imágenes, `GUIA.txt` |
| `items/positivos.yml`, `items/negativos.yml` | items para `/qsutils item` |
| `data.db` | SQLite (ascensores, etc.) |
