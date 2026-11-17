# Anuncios y pósters

[← Inicio](Home.md)

Imágenes (PNG/JPG o URL) dibujadas en **marcos con mapas** (128×128 px por mapa), con varias páginas, botones clicables y una tienda donde los jugadores compran espacio publicitario.

## Carteles de anuncios — `/ads` (`qsutils.ads.admin`)

### Crear uno

1. `/ads wand` → herramienta de selección; marca las dos esquinas de la pared.
2. `/ads create <id>` → crea el anuncio en la selección.
3. `/ads addimage <id> <archivo.png | url>` → añade una imagen (cada imagen = una página).
4. `/ads render <id>` → dibuja.

### Comandos

| Comando | Qué hace |
|---|---|
| `create`, `remove`, `clear`, `render`, `move`, `tp`, `list` | Gestión del cartel |
| `addimage <id> <img>` | Añadir imagen/página |
| `setcategory <id> <categoría>` | Categoría (para la tienda) |
| `addbutton` / `editbutton` / `removebutton` / `buttons <id>` | Botones del cartel |
| `setvisible <id> <botón> true\|false`, `setaction <id> <botón> <acción>` | Ajustar botones |
| `zone <id> <nombre> <x1> <y1> <x2> <y2> [acción]` / `zones <id>` | Zonas clicables por coordenadas de mapa (ej. `ad_next`, `ad_prev`) |
| `editor`, `images` | Editores visuales |
| `shop <categoría>` | Tienda de anuncios |
| `reload` | Recargar |

Debajo de cada cartel con varias imágenes aparece un indicador "Página X/Y" (`config.yml → ads.page-indicator`: formato, puntos, escala, `offset-y`, fondo).

`/qsutils clearframes` limpia y recrea todos los marcos si se buguean.

## Tienda de anuncios (`qsutils.ads.user`)

Los jugadores compran tiempo en un cartel desde `/ads shop <categoría>`: eligen hueco, tiempo (escrito en el chat) y la imagen (URL en el chat). Se cobra con Vault.

## Pósters para jugadores — `/ads item` (`qsutils.ads.item`)

```
/ads item <imagen.png | url> <ancho>x<alto> [jugador] [nombre]
/ads item <preset> [jugador] [nombre]
```

Da un item que el jugador pega en la pared. Config en `config.yml → ad-items`:

- `default-size`, `max-size`, `resize-mode` (`COVER`, `CONTAIN`, `STRETCH`, `SMART`), `consume-on-place`, `button-cooldown`.
- `buttons.<imagen>`: botones sobre el póster (`x`, `y`, `material`, `model`, `action`: `command:`, `player_command:`, `message:`, `broadcast:`; `<player>` = quien hace clic).
- `presets`: tamaños y nombres predefinidos.
- `/ads images` edita nombre, descripción, tamaño y ajuste de cada imagen de `images/` (se guarda en `posters-images.yml`).
