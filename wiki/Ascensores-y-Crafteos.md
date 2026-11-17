# Ascensores y crafteos

[← Inicio](Home.md)

## Ascensores (`config.yml → elevator`)

Bloques que teletransportan entre pisos: **saltar = subir**, **agacharse = bajar**. Todos los pisos deben estar en la misma columna (misma X y Z) y ser del mismo material.

1. Da el bloque: `/qsutils elevator give <id> [jugador]`.
2. El jugador lo coloca y hace **shift + clic derecho** con la herramienta (`activator-material`, por defecto `STICK`) para activarlo. Queda registrado con su dueño en `data.db`.
3. Para quitarlo, el dueño se agacha y lo pica (le devuelve el item). Nadie más puede romperlo.

```yaml
elevator:
  enabled: true
  blocks:
    ascensor_blanco: { material: QUARTZ_BLOCK, name: "&fBloque de Ascensor" }
  activator-material: STICK
  limit:
    default: 3          # + permisos qsutils.elevator.limit.<n> / .unlimited
  sound: "ENTITY_ENDERMAN_TELEPORT;1;1"
  message: "&aAscensor &7> &fPiso {floor}"
  messages: { no-up: ..., no-down: ..., activated: ..., limit-reached: ..., ... }
```

Admin: `/qsutils elevator set <id>` (registra el bloque que miras), `unset [id]`, `list`, `blocks`.

## Crafteos (`crafts.yml`)

Recetas **propias** (no aparecen en la mesa de crafteo) que se usan desde `/qsutils craft`. Se crean a mano o con el editor `/qsutils craftadmin`.

Cada receta puede pedir:

- **Materiales** del inventario (`MATERIAL:cantidad`, `elevator:<id>`, `saved:<id>:<cant>`, `base64:<datos>:<cant>`), en ranuras exactas (`0..8`) o en lista.
- **Dinero** (Vault) y/o **permiso**.
- **Requisitos** con PlaceholderAPI: `"%statistic_mine_block:stone% >= 100"`, con texto bonito `"&7Pica 100 piedra | %…% >= 100"`. Operadores `>= <= > < == != =`; sin operador = verdadero/falso.
- **Tiempo** (`time: 30`, `5m`, `"1h 30m"`, `3d`, `1mes`, `1año`, `0`): si es mayor que 0, se consumen los materiales y el jugador vuelve al menú a **reclamar** el resultado cuando termine (cola de crafteo).

`saved:<id>` usa items guardados con `/qsutils saveitem <id>` (útil para items custom con NBT).
