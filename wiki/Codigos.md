# Códigos y eventos

[← Inicio](Home.md)

Sistema de **códigos canjeables**: cada *evento* tiene una lista de acciones (premio) y genera códigos que los jugadores canjean con `/code use <código>`.

## `events.yml`

```yaml
eventos:
  welcome_event:
    enabled: true                 # false = sus códigos no se pueden canjear
    actions:
      - "[CONSOLE] give %player% diamond 5"
      - "[CONSOLE] eco give %player% 1000"
      - "[MESSAGE] &aCódigo reclamado!"
      - "[TITLE] &e¡Felicidades!;&aRecompensa recibida"

  twitch_sub:
    reusable: true                # el mismo código vale para varios jugadores
    enabled: true
    actions: ["[CONSOLE] eco give %player% 5000"]
    codigos: ["TWITCHSUB"]        # códigos fijos
```

Otras opciones por evento (editables con `/admincode`): máximo de usos (`setmaxuses`, `-1` = ilimitado), peso para sorteos (`setweight`), incluir en "all" (`setincludeinall`).

## Comandos de jugadores / generación — `/code`

| Comando | Qué hace |
|---|---|
| `/code use <código>` | Canjear |
| `/code generate <jugador> <evento\|all> [cantidad]` | Generar códigos para un jugador |
| `/code generateall <evento\|all> [cantidad]` | Generar para todos |
| `/code list` | Ver códigos |
| `/code remove <jugador>` · `remove all` · `remove all <evento>` | Borrar |
| `/code shop` | Tienda de códigos |

## Administración — `/admincode` (`qsutils.code.admin`)

`menu` (menú visual) · `list` · `create <nombre>` · `delete <nombre>` · `setreusable` · `setmaxuses` · `setweight` · `setincludeinall` · `setenabled` · `addaction <evento> <[TIPO] contenido>` · `addcode <evento> <código>` · `resetplayer <jugador> [evento]` · `resetevent <evento>` · `resetall` · `reload`.

El menú visual permite crear/editar eventos, acciones y códigos sin tocar el YAML (la edición de textos se hace escribiendo en el chat).
