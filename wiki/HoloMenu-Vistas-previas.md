# HoloMenu: vistas previas 3D

[← HoloMenu](HoloMenu.md)

Un panel extra al lado del menú con un **mob** o un **modelo 3D** girando, más título y descripción.

- `preview` en el **menú** → se ve al abrir.
- `preview` en un **botón** → se ve al mirar ese botón.

Bedrock no ve la vista previa (recibe el formulario normal).

## Formatos

```yaml
preview: ZOMBIE            # mob vanilla
preview: "forestpets_owl"  # modelo: se busca en BetterModel y, si no está, en ModelEngine
preview: "meg:dragon"      # forzar ModelEngine   (también "modelengine:dragon")
preview: "bm:forestpets_owl"  # forzar BetterModel (también "bettermodel:...")
preview:
  item: DIAMOND_SWORD     # un item grande (admite "qstexturs:id"), sin mob ni modelo

preview:
  entity: ALLAY            # o  model: "dragon"
  engine: auto             # auto | bettermodel | modelengine  (solo con model)
  animation: idle          # por defecto "idle" si el modelo la tiene
  scale: 1.0               # multiplica el tamaño (ya se ajusta solo al hueco)
  fit: true                # false = "scale" es el tamaño real
  offset-x: 0              # mover dentro del panel (derecha / arriba / hacia ti)
  offset-y: 0
  offset-z: 0
  rotate: 1.5              # grados por tick (0 = quieto)
  yaw: 0                   # giro inicial
  baby: false              # solo mobs
  title: "&6Allay"
  description:
    - "&7Línea 1"
    - "&7Línea 2"
  title-scale: 0.62
  description-scale: 0.42
```

En el **menú** además: `preview-side: left|right`, `preview-width`, `preview-height` (-1 = alto del menú), `preview-gap`, `preview-offset-y`, `stay-open`.
Valores por defecto en `settings.preview` (incluye `max-distance`: con vista previa el menú sólo se cierra si te alejas más que esto).

## Motores de modelos

| Motor | Cómo se muestra | Sólo lo ve el jugador |
|---|---|---|
| **Mob vanilla** | Entidad real sin IA, muda, invulnerable, sin gravedad, escalada con el atributo `scale` | `setVisibleByDefault(false)` + `showEntity` |
| **BetterModel** | `DummyTracker` (`HoloModelBridge`) | `tracker.spawn(player)` |
| **ModelEngine R4** | `Dummy` + `ModeledEntity` + `ActiveModel` (`HoloMegBridge`) | `setDetectingPlayers(false)` + `setForceViewing(player, true)` |

Con `fit: true` el tamaño se calcula leyendo el `.bbmodel` (en `BetterModel/models` o `ModelEngine/blueprints`): se mide el modelo entero, alas y cola incluidas, y se ajusta al alto y al ancho que barre al girar. Si no encuentra el archivo, usa la altura del hitbox. Para verlo más grande, sube `scale`.

Con `engine: auto`: si BetterModel está activo y tiene ese modelo se usa BetterModel; si no, ModelEngine. El tamaño se ajusta al hueco usando la altura del modelo (en ModelEngine, la del *hitbox* principal del blueprint).

Los mobs de vista previa no reciben daño, no arden, no son objetivo de otros mobs y no se pueden clicar.

## Probar sin entrar

```
/holomenu probar <menu>
```

Hace aparecer un instante cada mob/modelo en el spawn del mundo principal y dice si funciona, su tamaño, escala, animación y qué motor usa (o modelos parecidos si escribiste mal el nombre).

## Animar, girar y acercar

- `preview-controls: true` en el menú añade botones **◀ ▶ + −** en el lado interior del panel de vista previa.
- Acciones para tus propios botones:
  - `[preview-anim] attack` reproduce una vez esa animación del modelo (BetterModel o ModelEngine).
  - `[preview-rotate] 45` gira el modelo; deja de girar solo.
  - `[preview-zoom] 1.25` lo acerca o aleja (×0.3 a ×3).
