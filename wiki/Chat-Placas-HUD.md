# Chat, tablist, placas y HUD

[← Inicio](Home.md)

Guía completa dentro del servidor: `plugins/qsutils/nameplates/GUIA.txt` (se regenera al arrancar).

## Qué se puede escribir en todos estos textos

`&a &l` · `&#FF8800` · MiniMessage (`<gradient:…>`) · `%papi%` · `{placeholders}` propios ([lista](Placeholders.md#placeholders-propios--sin-placeholderapi)) · `<icono:nombre>` (PNG de `nameplates/iconos/`) · `<placa:id>texto</placa>` (texto dentro de una cajita del estilo `id`) · `<espacio:N>` · `<glyph:id>` (Nexo).
Bedrock no ve imágenes: iconos desaparecen y las cajitas salen como texto.

## Chat — `chat.yml`

- **Formatos por permiso** (`formatos.<id>.permiso/formato`, se usa el primero que tenga el jugador): `{tag}`, `{nombre}`, `{mensaje}`, `{canal}`, `{rango}`…
- `formato-nombre` y `hover-nombre` (hover y clic sobre el nombre, sólo Java).
- **Canales**: `global`, `staff` (`qsutils.chat.staff`), `aventura` (sólo anuncios). `/canal [id]`.
- **Tags** (`/tags`, permiso `qsutils.chat.tag.<id>`) y **colores de chat** (`/chatcolor`, `qsutils.chat.color.<id>`).
- **Staff** (`/chat admin`): silenciar, limpiar, modo lento, anuncios (`/chat anuncio <id|texto>`), recargar.
- El texto de los jugadores se escapa de MiniMessage (no pueden inyectar formato); `&colores` sólo con `qsutils.chat.colores`, `:iconos:` con `qsutils.chat.iconos`.
- Usa el `AsyncChatEvent` de Paper.

## Tablist — `tablist.yml`

`cabecera`, `pie`, `titulo-animado` (frames → `{titulo}`), `intervalo-ticks`, orden de jugadores. Recargar con `/chat reload`.

## Placas de nombre — `nameplates.yml` · `/placa`

Texto/imagen encima de la cabeza hecho con `TextDisplay` montados en el jugador (sin paquetes):

```yaml
formato: '{rango} &f{jugador}'
lineas-arriba:
  - '<icono:corazon> &c{vida}&7/&c{vida_max}'
placa-por-defecto: ''
ocultar-nombre-normal: true   # oculta el nombre vanilla con un team NAME_TAG_VISIBILITY NEVER
verse-a-si-mismo: false
altura: 0.25
```

- **Estilos** = `plugins/qsutils/nameplates/estilos/<id>/izquierda.png|centro.png|derecha.png`; se escriben como fuente en el resource pack de Nexo (`assets/qsutils`). Permiso `qsutils.nameplate.estilo.<id>`.
- `/placa lista | set <estilo> | quitar | ver | reload | ayuda`.
- Tras cambiar imágenes: `/placa reload` y `/nexo reload all`.

## HUD y bossbars — `bossbars.yml` · `/qsbar`

- `bossbars:` barras con texto animado.
- `elementos:` cajitas una al lado de otra (HUD) con iconos y `{placeholders}`.
- `pack.barra-invisible`: el color `YELLOW` se dibuja invisible para usar la bossbar como HUD.
- `nombres-mundos`: nombre bonito para `{mundo}`.
- `/qsbar toggle` (cada jugador la oculta/muestra), `/qsbar reload`.
