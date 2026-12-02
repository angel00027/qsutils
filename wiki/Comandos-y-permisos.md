# Comandos y permisos

[← Inicio](Home.md)

## `/qsutils` (permiso `qsutils.use`)

| Subcomando | Descripción |
|---|---|
| `version` | Versión del plugin y del servidor |
| `addons` | Lista los addons cargados desde `plugins/qsutils/addons/` ([guía](Desarrolladores-Addons.md)) |
| `parse <texto>` / `debug` | Prueba de conversión de colores/placeholders (`qsutils.debug`) |
| `reload <config\|items\|scheduler\|all>` | Recargar |
| `item <categoria> <item>` | Darte un item de `items/*.yml` |
| `give <jugador> <categoria> <item> [cantidad]` | Dar item a otro |
| `saveitem <id>` / `replaceitem <id>` / `getitem <id>` | Guardar el item de la mano para usarlo como `saved:<id>` |
| `gui` | Almacén de items guardados |
| `scheduler <reset\|run\|stop> <tarea>` | Controlar tareas programadas |
| `streamer <addvote\|resetvotes\|votes> <dueño>` | Votos de streamers |
| `discord announce <mensaje>` / `discord broadcast <tipo>` | Enviar a Discord |
| `craft` / `craftadmin` | Menú de crafteo / editor de recetas |
| `elevator <give\|set\|unset\|list\|blocks>` | Ascensores |
| `clearframes` | Limpia y recrea todos los marcos de anuncios |
| `debugcount <radio>` / `debugkill <radio> [tipo]` | Contar / eliminar entidades bugeadas |

## Otros comandos

| Comando | Alias | Permiso | Descripción |
|---|---|---|---|
| `/holomenu open <menu> [jugador]` | `menu3d`, `hmenu` | abrir a otro: `qsutils.holomenu.admin` | Abre un menú 3D (o panel generado `kit:vip`) |
| `/holomenu close [jugador]` · `list` · `reload` · `probar <menu>` | | `qsutils.holomenu.admin` | Gestión de menús 3D |
| `/ads …` | | `qsutils.ads.admin` / `qsutils.ads.user` / `qsutils.ads.item` | Anuncios ([ver](Anuncios.md)) |
| `/live <plataforma>` | | `qsutils.live` | Anunciar que estás en directo |
| `/streamers` | | `qsutils.streamer.view` | Lista de streamers |
| `/editstream`, `/adminstreamer <edit\|create>` | | `qsutils.streamer.admin` | Administrar streamers |
| `/points <info\|give\|take\|set>` | | `qsutils.streamer.view` | Puntos de canjeo |
| `/code <generate\|generateall\|use\|list\|remove\|shop>` | | `qsutils.code.generate` (generar) | Códigos ([ver](Codigos.md)) |
| `/admincode …` | | `qsutils.code.admin` | Administrar eventos de códigos |
| `/schedadmin` | | `qsutils.scheduler` | Menú del scheduler |
| `/placa [lista\|set\|quitar\|ver\|reload\|ayuda]` | `nameplate(s)`, `placas` | `qsutils.nameplate.admin` (admin) | Placas de nombre |
| `/qsbar [toggle\|reload]` | | | Mostrar/ocultar bossbars |
| `/chat [admin\|canal\|color\|tag\|anuncios\|limpiar\|silenciar\|lento\|anuncio\|reload]` | `qchat` | `qsutils.chat.admin` (staff) | Chat |
| `/tags` · `/chatcolor` · `/canal [id]` | `tag` · `colorchat` · `channel`, `ch` | | Atajos del chat |

## Permisos

| Permiso | Por defecto | Qué permite |
|---|---|---|
| `qsutils.use` | op | Comandos básicos de `/qsutils` |
| `qsutils.debug` | op | parse / debug |
| `qsutils.live` | op | `/live` |
| `qsutils.streamer.view` | todos | Ver streamers, `/points` |
| `qsutils.streamer.admin` | op | Administrar streamers |
| `qsutils.code.generate` / `qsutils.code.admin` | op | Generar / administrar códigos |
| `qsutils.scheduler` | op | `/schedadmin` |
| `qsutils.ads.user` | todos | Comprar anuncios |
| `qsutils.ads.admin` / `qsutils.ads.item` | op | Administrar anuncios / dar pósters |
| `qsutils.elevator` | todos | Usar ascensores |
| `qsutils.elevator.admin` | op | Administrar ascensores |
| `qsutils.elevator.limit.<n>` / `.unlimited` | no | Límite de ascensores (10, 25, 50, 100 o cualquier número) |
| `qsutils.craft` / `qsutils.craft.admin` | todos / op | Craftear / editar recetas |
| `qsutils.holomenu.admin` | op | Abrir menús 3D a otros, recargar, listar, probar |
| `qsutils.nameplate.admin` | op | Recargar placas/bossbars, poner placa a otros |
| `qsutils.nameplate.estilo.<id>` (`.*`) | op | Usar un estilo de placa |
| `qsutils.chat.admin` | op | Herramientas de staff del chat |
| `qsutils.chat.staff` | op | Canal staff |
| `qsutils.chat.bypass` | op | Ignorar silencio / modo lento / limpieza |
| `qsutils.chat.colores` | op | `&colores` en mensajes |
| `qsutils.chat.iconos` | todos | `:icono:` en mensajes |
| `qsutils.chat.formato.staff` | op | Formato de chat de staff |
| `qsutils.chat.tag.<id>` (`.*`) · `qsutils.chat.color.<id>` (`.*`) | op | Tags y colores de chat |

Los menús 3D y sus botones pueden pedir **cualquier permiso propio** (`permission:` en el YAML).

## `/comandos` (alias `/cmds`)

Comandos que puede usar cada grupo, en el autocompletado y al ejecutarlos. Ver [Comandos por grupo](Comandos-por-grupo.md). Permisos: `qsutils.comandos.grupo.<grupo>`, `qsutils.comandos.bypass` (op) y `qsutils.comandos.admin` (op).
