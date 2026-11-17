# HoloMenu: jugadores de Bedrock

[← HoloMenu](HoloMenu.md)

Bedrock (Geyser) no puede ver los paneles de Display entities, así que con **Floodgate** instalado recibe el **mismo menú como formulario** (`SimpleForm`): título, subtítulo y los mismos botones con su icono, estado *live*, permisos y acciones. `[open]` y *Volver* funcionan igual; `[next]/[prev]/[page]` no hacen falta (todo sale en una lista).

## Config (`holomenus.yml → bedrock`)

```yaml
bedrock:
  mode: form            # form = formulario · command = ejecutar bedrock-command del menú
  install-pack: true    # generar QsHoloForms.mcpack en Geyser-Spigot/packs
  nexo-icons: true      # meter en el pack los iconos de los items de Nexo
  show-description: true
  back-label: "&e↩ &fVolver"
  close-label: "&c✖ &fCerrar"
  back-icon: "textures/ui/arrow_left"
  close-icon: "textures/ui/cancel"
  default-icon: ""
  icons: {}             # DIAMOND: "textures/items/emerald"
```

Por menú: `bedrock-form: false` + `bedrock-command: "menu"` para mandar al jugador a otro comando.
Por botón: `bedrock-icon: "textures/items/diamond"` o una URL `https://…`.

## El pack QsHoloForms

- Lo **genera qsutils** al arrancar y en `/holomenu reload` (`BedrockPack`) y lo copia a `Geyser-Spigot/packs`.
- Restyla el formulario como un panel con cuadrícula de 2 columnas y los colores de cada tema. El título lleva una marca invisible (`§q§s§q`) para que sólo afecte a estos formularios.
- La versión del pack sube sola (`plugins/qsutils/bedrock-pack.properties`) cuando cambia el contenido.
- Iconos: los materiales Java se traducen con `bedrock/bedrock_icons.properties`; los items de Nexo con textura y los PNG de `plugins/qsutils/icons/**` se meten en el pack (y estos últimos también se convierten en items de Nexo `qsu_<carpeta>_<nombre>` para Java).
