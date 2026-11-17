# HoloMenu: integraciones

[← HoloMenu](HoloMenu.md)

Una **integración** conecta los menús 3D con otro plugin. Cada una puede aportar cuatro cosas:

| Pieza | En el YAML | Ejemplo |
|---|---|---|
| **source** — botones automáticos | `source: qskit` en un menú | un botón por kit |
| **live** — aspecto dinámico de un botón | `live: "kit:vip"` | "⌚ 2h 5m" mientras hay cooldown |
| **menú generado** — panel creado al vuelo | `[open] kit:vip` | items del kit + botón Reclamar |
| **acciones** propias | `[kit-claim] vip` | reclama el kit |

Se activan solas si el plugin está instalado. Para apagar una: `integrations.<id>.enabled: false`. Al arrancar el log dice `Menús 3D conectados con: …`.

Los textos de cada integración se cambian en `holomenus.yml → integrations.<id>` con sus `{placeholders}`.

---

## QsKit — `qskit` (prefijo `kit`)

- `source: qskit` — `source-options`: `kits: []` (vacío = todos), `click: preview|claim`, `hide-no-permission`, `span`.
- `live: "kit:<kit>"` — estados `available`, `cooldown`, `no-permission`, `claimed`, `requirements`.
- `[open] kit:<kit>` — panel con los items del kit + botón **RECLAMAR** (`claim-button`).
- `[kit-claim] <kit>`
- Placeholders: `{name} {kit} {time} {price} {items} {requirements}`

## QsCrates — `qscrates` (prefijo `crate`)

- `source: qscrates` — `crates: []`, `hide-disabled`.
- `live: "crate:<caja>"` — muestra tus llaves.
- `[open] crate:<caja>` — todos los premios con su probabilidad + botón **ABRIR**.
- `[crate-open] <caja>` — gasta llave/dinero.
- Config: `sort: none|rare-first|common-first`, `dim-without-keys`, `icons: { basica: { nexo: "caja_basica" } }`.
- Placeholders: `{name} {crate} {keys} {price} {rewards}`

## QsPets — `qspets` (prefijo `pet`)

- `source: qspets` — `show-locked`, `categories: []`.
- `live: "pet:active"` — tu mascota invocada.
- `[pet-toggle] <id>`, `[pet-summon] <id>`, `[pet-store]`.
- Estados `active`, `stored`, `locked`. Placeholders: `{name} {level} {max} {rarity} {xp}`

## QsClan — `qsclan` (prefijo `clan`)

- `source: qsclan` — `type: ranks` (elegir rango del gremio y luego sus misiones), `type: missions` (`rango: actual|todos|<id>`), `type: clans` (ranking, `limit`).
- `live`: `clan:info`, `clan:bank`, `clan:gremio`, `clan:mision=<id>`, `clan:rango=<id>`, `clan:eventos`, `clan:evento=<id>`.
- Acciones: `[clan-open] menu|members|homes|bank|roles|vault|info|clanes`, `[mision-start] <id>`, `[mision-cancel] <id>`.
- Placeholders clan `{name} {owner} {members} {max} {points} {kills} {deaths} {balance} {role}` · gremio `{rank} {level} {xp} {reputation} {done}` · misiones `{name} {progress} {total} {time} {reward} {reason}`.

## qsjobs — `qsjobs` (prefijo `job`)

- `source: qsjobs` — `jobs: []`, `click: preview|toggle|detail`, `hide-no-permission`.
- `live: "job:<trabajo>"`.
- `[open] job:<trabajo>` — todo lo que paga (bloques, mobs, pesca…) + **UNIRSE/SALIR**.
- `[job-toggle] <trabajo>`, `[job-join]`, `[job-leave]`, `[job-menu]`.
- Config `sort: money|xp|none`, `max-entries`. Placeholders `{name} {level} {max} {xp} {required} {bar} {jobs} {max_jobs}`, pagos `{action} {target} {money} {xp}`.

## QsCosmetics — `qscosmetics` (prefijo `cos`)

- `source: qscosmetics` — `categories: []` o `category: alas` para listar una directamente.
- `live`: `cos:cat=<categoria>`, `cos:<id>`.
- `[open] cos:<categoria>`, `[cos-toggle] <id>`, `[cos-unequip] <categoria|all>`, `[cos-hide]`.
- Config `hide-locked`, `categories.<id>.name/icon`. Placeholders `{name} {category} {equipped} {count}`.

## QsProteccion — `qsproteccion` (prefijo `prot`) — necesita también ProtectionStones

- `source: qsproteccion` — `click: manage|home`.
- `live: "prot:count"`.
- `[prot-manage] <id>`, `[prot-home] <id>`, `[prot-menu]`.
- Placeholders `{name} {id} {role} {level} {world} {x} {y} {z} {members} {count}`.

## QsRecompensas — `qsrecompensas` (prefijo `rec`)

- `source: qsrecompensas` — `types: [DIARIA, SEMANAL…]`, `rewards: [diaria…]`, `click: auto|claim|preview`.
- `live: "rec:<id>"`.
- `[open] rec:<id>`, `[rec-claim] <id>`, `[rec-menu]`.

---

## ¿Cómo se enruta una acción?

Para `[kit-claim] vip`:

1. Se toma la etiqueta `kit-claim` y lo que va antes del primer `-` (`kit`).
2. Se busca la integración cuyo `prefix()` o `id()` sea `kit` y se llama a `action(player, "kit-claim", "vip")`.
3. Si no la gestiona, se prueba con **todas** las demás (por eso `[mision-start]` llega a QsClan aunque su prefijo sea `clan`).
4. Si nadie la gestiona, se ejecuta como acción normal (`[message]`, `[console]`…).

¿Quieres crear la tuya? → [Guía para desarrolladores](Desarrolladores-Addons.md).
