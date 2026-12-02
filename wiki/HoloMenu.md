# Menús 3D (HoloMenu)

[← Inicio](Home.md) · [Integraciones](HoloMenu-Integraciones.md) · [Vistas previas](HoloMenu-Vistas-previas.md) · [Bedrock](HoloMenu-Bedrock.md) · [Addons](Desarrolladores-Addons.md)

Los menús 3D son **paneles holográficos flotantes** que aparecen delante del jugador, **sólo los ve él**, y se usan mirando un botón y haciendo clic. Sustituyen a los típicos menús de cofre.

```
/holomenu open principal            # abrirte un menú
holomenu open principal %player%    # desde un NPC / consola
/holomenu reload
```

---

## Cómo funciona por dentro

### 1. Todo son *Display entities*

No hay paquetes ni resource pack obligatorio. Cada pieza del panel es una entidad de Minecraft 1.19.4+:

| Pieza | Entidad |
|---|---|
| Fondo, bordes, pestaña del título, botones (rectángulos de color) | `TextDisplay` con texto vacío y **color de fondo** (`setBackgroundColor`), escalado con su `Transformation` |
| Textos (título, nombre de botón, "Página 1/2") | `TextDisplay` |
| Iconos | `ItemDisplay` (cualquier item: vanilla, Nexo, QSTexturs, cabeza, `item-model`) |
| Clic derecho | 1 `Interaction` invisible que se mueve detrás del botón que miras |
| Vista previa | mob real (oculto) o modelo de BetterModel / ModelEngine |

Cada entidad se crea con `setVisibleByDefault(false)` y luego `player.showEntity(plugin, e)` → **sólo el dueño del menú la ve**. Otros jugadores pueden tener su propio menú abierto en el mismo sitio.

Para que no haya *z-fighting*, cada capa está un poco más cerca del jugador que la anterior (borde → fondo → cabecera → botón → texto → icono).

### 2. Geometría fija al abrir

Al abrir (`HoloMenuManager.open`) se calcula, a partir de los ojos del jugador:

- `center` = ojos + dirección horizontal × `distance` (+ `height-offset`)
- `normal` = vector que apunta hacia el jugador
- `right` = eje horizontal del panel

El tamaño sale de `columns × rows`, `scale` y unas medidas base (celda 0,62 bloques, separación 0,07, márgenes…). El panel **no sigue la cabeza**: queda fijo en el mundo hasta que se cierra.

### 3. Detección de "qué botón miras" (raycast matemático)

Cada tick, para cada sesión abierta:

1. Se intersecta el rayo de la vista (`eyeLocation` + `direction`) con el **plano del panel**.
2. El punto de impacto se pasa a coordenadas locales `u` (derecha) y `v` (arriba).
3. Se busca qué zona clicable (`Hit`) contiene ese punto.

No hay hitboxes de entidades: es geometría pura, por eso es preciso y barato. El botón mirado se **ilumina** (cambia el color de fondo a `button-hover`), el icono crece un poco, suena `sounds.hover` y su `tooltip` aparece en la **actionbar**. Si no miras nada, se muestra `hint`.

### 4. Clic

`HoloMenuListener` escucha:

- **Clic izquierdo** → `PlayerAnimationEvent` (*arm swing*), llega incluso al aire.
- **Clic derecho** → `PlayerInteractEvent` / `PlayerInteractEntityEvent` sobre la `Interaction` invisible.
- Se cancela el golpe/uso para no pegar a un mob o romper un bloque detrás del menú.
- Anti doble clic: 4 ticks.

Al pulsar: si el botón está `disabled` suena `deny`; si es de sistema (◀ ▶ Cerrar Volver) navega; si no, se lanza el evento `HoloButtonClickEvent` y se ejecutan sus `actions`.

### 5. Ciclo de vida y cierre

El menú se cierra al: agacharte (`sneak-to-close`), pulsar *Cerrar*, alejarte más de `close-distance`, pasar `timeout-seconds`, cambiar de mundo, teletransportarte lejos, morir o desconectarte. Con vista previa (`stay-open`) no se cierra por tiempo ni distancia corta.

### 6. Paginación

Botones automáticos (`source`) + botones del YAML se reparten en páginas de `columns × rows`. Un botón puede ocupar varias columnas (`span`). Los botones `pinned: true` se repiten en todas las páginas. Si hay más de una página aparecen ◀ ▶, "Página X/Y" y puntos.

### 7. Botones *live*

Un botón con `live: "kit:vip"` no tiene icono/nombre fijo: cada `live-refresh-ticks` se le pregunta a la integración (`look()`) su aspecto real (cooldown, llaves, mascota invocada…). Si sólo cambia texto/icono se actualiza en sitio; si cambia si se puede pulsar, se redibuja.

### Diagrama

```
 /holomenu open X ──► resolveMenu ──► HoloMenuOpenEvent ──► ¿Bedrock? ──sí──► BedrockForms (formulario)
                                                                  │no
                                                                  ▼
                                    buildAll: panel + botones (Display entities, sólo visibles al jugador)
                                                                  │
                         ┌────────────── tick() cada tick ────────┴──────────────┐
                         ▼                                                       ▼
                 raycast → hover / tooltip                         live refresh, preview gira,
                                                                   cierre por distancia/tiempo
                         │ clic
                         ▼
          HoloButtonClickEvent ──► actions: [open] [back] [close] [kit-claim] [command] ...
```

### Clases

| Clase | Rol |
|---|---|
| `HoloMenuManager` | Carga, render, tick, raycast, clic, acciones, registro de integraciones y API |
| `HoloMenu` / `HoloMenu.Button` / `HoloMenu.Theme` | Modelo de datos de un menú, botón y tema |
| `HoloIcon` | Icono (material, Nexo/QSTexturs, cabeza, item-model, glow…) |
| `HoloText` | Textos: `&`, `&#HEX`, MiniMessage, PlaceholderAPI, glifos |
| `HoloSession` | Estado de un menú abierto (entidades, página, historial, hover) |
| `HoloPreview` + `HoloModelBridge` + `HoloMegBridge` | Vistas previas (mob / BetterModel / ModelEngine) |
| `HoloMenuFiles` | Carga `holomenus/**/*.yml` |
| `BedrockForms` + `BedrockPack` | Versión Bedrock |
| `integration/*` | QsKit, QsCrates, QsPets, QsClan, qsjobs, QsCosmetics, QsProteccion, QsRecompensas |

---

## Configuración

### Dónde van los menús

- `holomenus.yml` → `settings`, `bedrock`, `themes`, `integrations` y (opcional) `menus`.
- `holomenus/<lo-que-sea>.yml` (con subcarpetas) → un menú o varios por archivo. **Si un id está repetido gana el de la carpeta.**

```yaml
# holomenus/tienda.yml
tienda:
  title: "&aTIENDA"
  buttons: { ... }
```

### `settings`

| Clave | Defecto | Qué hace |
|---|---|---|
| `distance` | 2.8 | Distancia del panel a los ojos |
| `floor-margin` | 0.15 | Espacio mínimo con el suelo: si el panel es tan alto que lo tocaría, se sube solo |
| `height-offset` | -0.15 | Subir/bajar el panel |
| `close-distance` | 6.0 | Se cierra si te alejas más |
| `timeout-seconds` | 120 | Cierre por inactividad |
| `sneak-to-close` | true | Agacharse cierra |
| `icon-flip` | false | Girar iconos si se ven al revés |
| `live-refresh-ticks` | 20 | Frecuencia de botones live |
| `hint` | … | Actionbar cuando no miras nada |
| `page-format`, `dot-active`, `dot-inactive` | | Indicador de páginas |
| `prev-label`, `next-label`, `close-label(-short)`, `back-label(-short)` | | Botones de sistema |
| `sounds.open/hover/click/page/close/deny` | | `SONIDO:volumen:tono` o `minecraft:ui.button.click:1:1`, `none` para quitar |
| `preview.*` | | Valores por defecto de las vistas previas ([ver](HoloMenu-Vistas-previas.md)) |

### Temas (`themes`)

Colores `#RRGGBB` o `#AARRGGBB` (AA = transparencia):

```yaml
themes:
  naranja:
    border: "#FF8A1F"
    background: "#24120A"
    header: "#2E170B"
    button: "#4A2814"
    button-border: "#B4561A"
    button-hover: "#FF9A2E"
    button-hover-border: "#FFE0A0"
    button-disabled: "#2B211C"
    text: "&f"
    footer-text: "&7"
    corner: 0.05
```

Incluidos: `naranja`, `hielo`, `morado`, `verde`, `rosa`, `rojo`.

Opciones extra de un tema:

| Clave | Qué hace |
|---|---|
| `text-shadow: false` | Texto sin sombra (se lee mucho mejor en fondos claros) |
| `panel-texture: "ns:base"` | Fondo con textura de QSTexturs en 9 piezas: items `base_esq_si`, `_esq_sd`, `_esq_ii`, `_esq_id` (esquinas), `_borde_s`, `_borde_i`, `_borde_iz`, `_borde_de` y `_centro`. Si falta alguno, se usan los colores |
| `panel-texture-border` | Tamaño en bloques de las esquinas y bordes de la textura (0.16) |
| `ribbon-texture: "ns:base"` | Cinta con textura para la pestaña del título y las cabeceras de sección: `base_iz`, `_centro`, `_de` |

Ejemplo: el tema de [QsWiki](QsWiki.md) (`qswiki:qsw_panel`, `qswiki:qsw_cinta`). Si los fondos se ven del revés, pon `settings.texture-flip: false`. Las texturas se guardan en caché: tras `/qst reload`, haz `/holomenu reload`.

### Opciones de un menú

| Clave | Defecto | Qué hace |
|---|---|---|
| `theme` | default | Tema de `themes:`, o los colores directamente (`theme: {border: "#C79A3C", background: ...}`) |
| `title` / `title-icon` / `subtitle` | | Cabecera |
| `columns` / `rows` | 5 / 2 | Cuadrícula (botones por página = columns × rows) |
| `scale` | 1.0 | Tamaño de todo el panel (mín. 0.3) |
| `distance` | global | Distancia propia |
| `permission` | | Permiso para abrirlo |
| `back` | | Menú al que vuelve *Volver* si no hay historial |
| `hint` | global | Texto de actionbar propio |
| `open-actions` | | Acciones al abrir |
| `source` / `source-options` | | Botones automáticos de una integración |
| `bedrock-form` / `bedrock-command` | true / – | Ver [Bedrock](HoloMenu-Bedrock.md) |
| `preview`, `preview-side`, `preview-width`, `preview-height`, `preview-gap`, `preview-offset-y` | | Panel de vista previa |
| `stay-open` | auto | No cerrar por tiempo/distancia |
| `sections` | | Bloques de texto con título encima de los botones (ver abajo). Con secciones, `rows` puede ser 0 |
| `text-scale` / `text-width` | 0.36 / – | Tamaño de la letra de las secciones y ancho mínimo de la zona de texto (bloques) |
| `buttons` | | Botones |

### Secciones de texto

Para wikis, reglas o información. El texto se parte en líneas solo, alineado a la izquierda. Cada sección lleva una cinta con su título (color `header` del tema).

```yaml
sections:
  - title: "&f&lDescripción"
    text: "Texto largo que se reparte en varias líneas según el ancho del panel."
  - title: "&f&lEstadísticas"
    text:
      - "&c❤ Vida: &f1200"
      - "&c⚔ Ataque: &f45"
rows: 1          # botones debajo del texto (0 = ninguno)
```
En Bedrock, las secciones aparecen como texto del formulario.

### Opciones de un botón

| Clave | Qué hace |
|---|---|
| `icon` | Icono (ver abajo) |
| `name` | Texto bajo el icono |
| `tooltip` | Actionbar al mirarlo |
| `actions` (o `action`) | Lista de acciones |
| `permission` | Permiso para pulsarlo (si no lo tiene, se ve apagado) |
| `hide-without-permission` | Ocultarlo sin permiso |
| `no-permission-tooltip` | Tooltip cuando no tiene permiso |
| `span` | Columnas que ocupa |
| `pinned` | Se repite en todas las páginas |
| `live` | Aspecto dinámico de una integración (`kit:vip`, `crate:basica`…) |
| `bedrock-icon` | Textura Bedrock (`textures/items/diamond`) o URL |
| `preview` | Mob/modelo al mirar este botón |

### Iconos

```yaml
icon: DIAMOND                 # material
icon: "qstexturs:icono_tienda"  # o "nexo:icono_tienda" / "qst:..."
icon:
  material: PAPER
  item-model: "nexo:icono_tienda"   # 1.21.4+
  custom-model-data: 1001
  qstexturs: "icono_tienda"         # (o nexo:) busca primero en QSTexturs, luego en Nexo
  head: "<base64 / url / nombre>"   # admite placeholders: "%player_name%"
  glow: true
  scale: 1.2
```

`PLAYER_HEAD` sin `head` muestra la cabeza del propio jugador.

### Textos

Todos los textos admiten a la vez `&a`, `&#FFAA00`, MiniMessage (`<gradient:…>`, `<b>`, `<rainbow>`), PlaceholderAPI y glifos de QSTexturs (`:icono:`, `<glyph:id>`, `<shift:N>`).

### Acciones de los botones

Ver [Sistema de acciones](Acciones.md). Resumen:

```yaml
actions:
  - "[open] kits"          # otro menú dentro del panel (con Volver)
  - "[open] kit:vip"       # panel generado por una integración
  - "[replace] wiki:e:x:1" # como [open] pero sin guardar el panel actual en el historial (pasar página)
  - "[preview-anim] roar"  # animación del modelo de la vista previa ([preview-rotate] 45, [preview-zoom] 1.25)
  - "[back]"
  - "[next]" / "[prev]" / "[page] 2"
  - "[close]"
  - "[refresh]"
  - "[kit-claim] vip"      # acción de integración / addon
  - "[console] eco give %player% 100"
  - "spawn"                # sin corchetes = comando del jugador
```

### Ejemplo completo

```yaml
principal:
  theme: naranja
  title: "<gradient:#FFE29A:#FF8A1F><b>MI SERVIDOR</b></gradient>"
  title-icon: ENDER_EYE
  subtitle: "<#FFC266><b>Menú"
  columns: 5
  rows: 2
  bedrock-command: "menu"
  buttons:
    warps:
      icon: COMPASS
      name: "Warps"
      tooltip: "&eLugares del servidor"
      actions: ["[close]", "warps"]
    kits:
      icon: CHEST
      name: "Kits"
      tooltip: "&6Equipamiento"
      actions: ["[open] kits"]
    vip:
      icon: { material: DIAMOND, glow: true }
      name: "VIP"
      permission: "rango.vip"
      no-permission-tooltip: "&cSolo VIP"
      actions: ["[close]", "[console] kit vip %player%"]
```
