# Guía para desarrolladores: addons de menús 3D

[← Inicio](Home.md) · [Cómo funciona HoloMenu](HoloMenu.md)

Esta página es para un **programador que quiere conectar su propio plugin** con los menús 3D de QSUtils: crear menús desde código, botones automáticos con datos de su plugin, botones que cambian en vivo, paneles generados y acciones propias (`[miplugin-algo]`). Todo funciona también para jugadores de **Bedrock** sin hacer nada extra.

---

## 1. Preparar el proyecto

### `plugin.yml` del addon

```yaml
name: MiAddon
main: com.amigo.miaddon.MiAddon
api-version: '1.21'
depend: [qsutils]        # o softdepend si el addon funciona sin qsutils
```

### Dependencia (Maven)

QSUtils no está en un repositorio Maven: añade el jar como dependencia `provided` / `system`.

```xml
<dependency>
    <groupId>org.qs</groupId>
    <artifactId>qsutils</artifactId>
    <version>3.3</version>
    <scope>system</scope>
    <systemPath>${project.basedir}/libs/qsutils.jar</systemPath>
</dependency>
```

(Gradle: `compileOnly(files("libs/qsutils.jar"))`.) **No** lo metas dentro de tu jar (no lo *shadees*).

### Dónde se instala: `plugins/qsutils/addons/`

Para no llenar `plugins/` de jars, los addons van **dentro de la carpeta de qsutils**:

```
plugins/
├── qsutils.jar
└── qsutils/
    └── addons/
        ├── QsCasas.jar          ← el addon
        └── QsCasas/             ← su config y datos (se crea sola)
            └── config.yml
```

- qsutils carga cada `addons/*.jar` (orden alfabético) **al final de su `onEnable`**, cuando la API ya está lista. Paper llama al `onLoad()` y `onEnable()` del addon como a cualquier plugin.
- Al apagarse, qsutils apaga primero sus addons.
- La carpeta de datos del addon (`getDataFolder()`, `saveDefaultConfig()`…) pasa a ser `plugins/qsutils/addons/<Nombre>/`. Si ya existía una `plugins/<Nombre>/` con datos, se sigue usando esa.
- `/qsutils addons` lista los addons cargados.
- Para actualizar un addon: reemplaza su jar en `addons/` y **reinicia** (no uses `/reload`; `plugins/update/` no sirve para los jars de `addons/`).
- Si el mismo addon está también en `plugins/`, gana el de `plugins/` y el de `addons/` se ignora (sale un aviso).
- Sigue siendo un plugin normal: aparece en `/plugins`, registra sus comandos en su `plugin.yml`, y también funciona si alguien lo pone en `plugins/` directamente.

Ejemplo completo y real: el addon **QsCasas** (`proyectos/QsCasas`), casas con límite por permisos, menú de cofre y menú 3D.

---

## 2. La API en 30 segundos

Todo está en **`org.qs.qsutils.api.HoloMenuAPI`** (métodos estáticos, llamar desde el hilo principal):

| Método | Qué hace |
|---|---|
| `isAvailable()` | ¿qsutils activo y con menús 3D cargados? |
| `registerIntegration(Plugin, HoloIntegration)` | Conecta tu integración (source / live / paneles / acciones) |
| `unregisterIntegration(String id)` | La quita |
| `registerMenu(Plugin, String id, ConfigurationSection)` | Registra un menú con el mismo formato que `holomenus.yml` |
| `registerMenusFromResource(Plugin, "menus.yml")` | Registra todos los menús de un `.yml` dentro de tu jar |
| `unregisterMenu(String id)` | Quita un menú tuyo |
| `parseMenu(String id, ConfigurationSection)` | Convierte YAML en `HoloMenu` sin registrarlo |
| `getMenu(id)` / `getMenuIds()` / `getIntegrationIds()` | Consultas |
| `open(Player, "menu")` | Abre un menú (o panel generado `"pref:clave"`). Java = 3D, Bedrock = formulario |
| `close(Player)` / `hasOpen(Player)` / `getOpenMenuId(Player)` | Estado |
| `refresh(Player)` | Vuelve a pedir el aspecto de los botones *live* |
| `runActions(Player, List<String>)` | Ejecuta acciones de menú (`[open] x`, `[console] …`, `[tu-accion] …`) |
| `manager()` | El `HoloMenuManager` (avanzado) |

**Reglas importantes:**

- Lo que registras **sobrevive a `/holomenu reload`** y **se borra solo cuando tu plugin se desactiva** (no hace falta limpiar en `onDisable`, aunque puedes).
- Si el admin pone en `holomenus.yml` (o `holomenus/*.yml`) un menú con **el mismo id** que el tuyo, **gana el del admin**. Así puede personalizar tus menús sin tocar tu código.
- Una integración con el mismo `id()` que una de qsutils la **reemplaza** (sale un aviso en el log).

---

## 3. Registrar un menú desde tu plugin

### Opción A: un `.yml` dentro de tu jar (recomendado)

`src/main/resources/menus3d.yml`:

```yaml
menus:
  miaddon_principal:
    theme: morado
    title: "<gradient:#F3E6FF:#B266FF><b>MI ADDON</b></gradient>"
    title-icon: NETHER_STAR
    subtitle: "&7Hecho por un amigo"
    columns: 4
    rows: 2
    buttons:
      info:
        icon: BOOK
        name: "Info"
        tooltip: "&7Abre la info del addon"
        actions: ["[close]", "[command] miaddon info"]
      lista:
        icon: CHEST
        name: "Mis cosas"
        actions: ["[open] miaddon_cosas"]
  miaddon_cosas:
    theme: morado
    title: "&dMIS COSAS"
    source: miaddon            # botones automáticos de tu integración
    back: miaddon_principal
```

```java
@Override
public void onEnable() {
    if (!HoloMenuAPI.isAvailable()) {
        getLogger().warning("qsutils no está: sin menús 3D");
        return;
    }
    int n = HoloMenuAPI.registerMenusFromResource(this, "menus3d.yml");
    getLogger().info(n + " menús 3D registrados");
}
```

Se abre con `/holomenu open miaddon_principal` o `HoloMenuAPI.open(player, "miaddon_principal")`, y otro menú puede enlazarlo con `[open] miaddon_principal`.

### Opción B: construido en código

```java
YamlConfiguration y = new YamlConfiguration();
y.set("title", "&aTIENDA RÁPIDA");
y.set("theme", "verde");
y.set("columns", 3);
y.set("rows", 1);
y.set("buttons.pan.icon", "BREAD");
y.set("buttons.pan.name", "Pan x16");
y.set("buttons.pan.actions", List.of("[console] give %player% bread 16"));
HoloMenuAPI.registerMenu(this, "tienda_rapida", y);
```

---

## 4. Crear una integración

Una integración es una clase que implementa **`org.qs.qsutils.holomenu.integration.HoloIntegration`**. Sólo `id()` y `prefix()` son obligatorios; los demás métodos tienen versión vacía.

```java
public interface HoloIntegration {
    String id();       // nombre en "source: <id>" y en integrations.<id> de holomenus.yml
    String prefix();   // para "live: <prefix>:clave", "[open] <prefix>:clave" y "[<prefix>-accion]"

    default List<HoloMenu.Button> source(Player p, ConfigurationSection options) { return List.of(); }
    default HoloLook look(Player p, String key) { return null; }
    default HoloMenu menu(Player p, String key) { return null; }
    default boolean action(Player p, String tag, String arg) { return false; }
    default void reload(ConfigurationSection config) { }
}
```

| Método | Cuándo se llama | Qué devolver |
|---|---|---|
| `source(p, options)` | Al dibujar un menú con `source: <id>`. `options` = su `source-options` (puede ser `null`) | Lista de botones. Se ponen **antes** de los `buttons` del YAML |
| `look(p, key)` | Para cada botón con `live: "<prefix>:<key>"`, al abrir y cada `live-refresh-ticks` | `HoloLook` con icono, texto, tooltip, si está desactivado/apagado; `null` si la clave no existe |
| `menu(p, key)` | Con `[open] <prefix>:<key>` o `open(p, "<prefix>:<key>")` | Un `HoloMenu` generado al vuelo; `null` si no existe |
| `action(p, tag, arg)` | Con `[<tag>] <arg>`, donde `tag` = `<prefix>-algo` en minúsculas | `true` si la has gestionado |
| `reload(config)` | Al registrarla y en cada `/holomenu reload` | — Recibe `integrations.<id>` de `holomenus.yml` (nunca `null`) |

> **Las acciones deben llevar guion**: `[eco-pay] 100` ✔, `[ecopay] 100` ✘ (sin guion se trata como acción normal y no llega a tu integración). El prefijo antes del guion debería ser tu `prefix()` o tu `id()`; si no coincide igualmente se te pregunta, pero después de la integración dueña de ese prefijo.

### `HoloLook` (aspecto de un botón live)

```java
new HoloLook(icon, label, tooltip, disabled, dim)
new HoloLook(icon, label, tooltip, tooltipComponent, disabled, dim)
```

| Campo | Qué es |
|---|---|
| `icon` | `ItemStack` que se muestra (null = sin icono) |
| `label` | Texto bajo el icono (colores admitidos) |
| `tooltip` | Actionbar al mirarlo (String) |
| `tooltipC` | Alternativa `Component` (para nombres traducidos de items); tiene prioridad |
| `disabled` | No se puede pulsar (suena *deny* y enseña el tooltip) |
| `dim` | Se ve apagado pero se puede pulsar |

QSUtils compara `signature()` para no redibujar si nada cambió, así que devolver siempre un objeto nuevo es correcto.

### `HoloMenu.Button` (campos públicos)

| Campo | Equivale en YAML |
|---|---|
| `id`, `name`, `tooltip` | `name`, `tooltip` |
| `icon` (`HoloIcon`) **o** `stack` (`ItemStack` directo) | `icon` |
| `actions` (`List<String>`) | `actions` |
| `permission`, `hideWithoutPermission`, `noPermissionTooltip` | igual |
| `span`, `pinned` | igual |
| `live` | `live` |
| `tooltipC` (`Component`) | – |
| `bedrockIcon` | `bedrock-icon` |
| `preview` (`HoloPreview`) | `preview` |

Para el icono: `b.icon = HoloIcon.of(Material.DIAMOND)` o `b.stack = miItemStack` (respeta nombre, CustomModelData, item-model…).

### `BaseIntegration` (opcional, con utilidades)

Puedes extender `org.qs.qsutils.holomenu.integration.BaseIntegration` para tener a mano:

- `cfg` → la sección `integrations.<id>` de `holomenus.yml` (se actualiza en cada reload).
- `text(path, def, Map<String,String> ph)` → texto de la config con `{placeholders}` reemplazados.
- `template(path, id, ph, defaults)` → un `HoloMenu` desde una plantilla de la config (para paneles generados que el admin puede personalizar).
- `button(id, live, acciones...)`, `glow(item)`, `material(nombre, def)`, `withModel(mat, cmd)`, `time(segundos)` → `"1h 2m"`, `money(double)`, `pretty("mi_id")` → `"Mi id"`, `itemName(item)`.

```java
public class MiIntegracion extends BaseIntegration {
    public MiIntegracion() { super(HoloMenuAPI.manager()); }
    ...
}
```

---

## 5. Ejemplo completo: addon de "Warps"

Un plugin de warps que quiere un menú 3D con un botón por warp, que muestra el **coste en vivo** (gris si no te llega el dinero) y un panel de detalle por warp.

### `WarpsAddon.java`

```java
package com.amigo.warps;

import org.bukkit.plugin.java.JavaPlugin;
import org.qs.qsutils.api.HoloMenuAPI;

public final class WarpsAddon extends JavaPlugin {

    private WarpStore store; // tu propia lógica

    @Override
    public void onEnable() {
        store = new WarpStore(this);
        if (getServer().getPluginManager().isPluginEnabled("qsutils") && HoloMenuAPI.isAvailable()) {
            HoloMenuAPI.registerIntegration(this, new WarpIntegration(store));
            HoloMenuAPI.registerMenusFromResource(this, "menus3d.yml");
        }
    }
}
```

### `WarpIntegration.java`

```java
package com.amigo.warps;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.qs.qsutils.api.HoloMenuAPI;
import org.qs.qsutils.holomenu.HoloMenu;
import org.qs.qsutils.holomenu.integration.HoloIntegration;
import org.qs.qsutils.holomenu.integration.HoloLook;

import java.util.ArrayList;
import java.util.List;

public final class WarpIntegration implements HoloIntegration {

    private final WarpStore store;
    private ConfigurationSection cfg;

    public WarpIntegration(WarpStore store) {
        this.store = store;
    }

    @Override public String id()     { return "warps"; }   // source: warps
    @Override public String prefix() { return "warp"; }    // live: warp:x · [open] warp:x · [warp-go] x

    @Override
    public void reload(ConfigurationSection config) {
        this.cfg = config;   // integrations.warps de holomenus.yml (el admin puede añadir textos)
    }

    /** source: warps -> un botón por warp. */
    @Override
    public List<HoloMenu.Button> source(Player p, ConfigurationSection options) {
        boolean direct = options != null && "go".equalsIgnoreCase(options.getString("click"));
        List<HoloMenu.Button> out = new ArrayList<>();
        for (Warp w : store.all()) {
            HoloMenu.Button b = new HoloMenu.Button();
            b.id = "warp_" + w.id();
            b.live = "warp:" + w.id();                    // aspecto en vivo con look()
            b.actions = new ArrayList<>(List.of(direct ? "[warp-go] " + w.id() : "[open] warp:" + w.id()));
            b.permission = "warps.use." + w.id();
            out.add(b);
        }
        return out;
    }

    /** live: warp:<id> */
    @Override
    public HoloLook look(Player p, String key) {
        Warp w = store.get(key);
        if (w == null) return null;
        boolean canPay = store.balance(p) >= w.price();
        String fmt = cfg == null ? "&e{price}$" : cfg.getString("price-label", "&e{price}$");
        return new HoloLook(
                new ItemStack(w.icon()),
                (canPay ? "&a" : "&7") + w.name(),
                "&f" + w.name() + " &8· " + fmt.replace("{price}", String.valueOf(w.price())),
                false,          // disabled
                !canPay);       // dim: se ve apagado si no te llega
    }

    /** [open] warp:<id> -> panel de detalle generado al vuelo. */
    @Override
    public HoloMenu menu(Player p, String key) {
        Warp w = store.get(key);
        if (w == null) return null;
        YamlConfiguration y = new YamlConfiguration();
        y.set("theme", "hielo");
        y.set("title", "&b" + w.name());
        y.set("subtitle", "&7Coste: &e" + w.price() + "$");
        y.set("columns", 3);
        y.set("rows", 1);
        y.set("back", "warps_menu");
        y.set("preview.entity", "ALLAY");
        y.set("preview.title", "&b" + w.name());
        y.set("preview.description", List.of("&7" + w.description()));
        y.set("buttons.ir.icon", "ENDER_PEARL");
        y.set("buttons.ir.name", "&a&lIR");
        y.set("buttons.ir.span", 2);
        y.set("buttons.ir.actions", List.of("[close]", "[warp-go] " + w.id()));
        return HoloMenuAPI.parseMenu("warp:" + w.id(), y);
    }

    /** [warp-go] <id> */
    @Override
    public boolean action(Player p, String tag, String arg) {
        if (!tag.equals("warp-go")) return false;
        Warp w = store.get(arg);
        if (w == null) {
            p.sendMessage("§cEse warp no existe");
            return true;
        }
        if (!store.charge(p, w.price())) {
            p.sendMessage("§cNo tienes dinero suficiente");
            return true;
        }
        p.teleport(w.location());
        return true;
    }
}
```

### `src/main/resources/menus3d.yml`

```yaml
menus:
  warps_menu:
    theme: hielo
    title: "<gradient:#E0FAFF:#4FD8FF><b>WARPS</b></gradient>"
    title-icon: COMPASS
    subtitle: "&7Elige un destino"
    columns: 5
    rows: 2
    source: warps
    source-options:
      click: preview        # o "go" para ir directamente
    buttons:
      cerrar_todo:
        icon: BARRIER
        name: "Salir"
        pinned: true
        actions: ["[close]"]
```

### Y el admin del servidor puede...

```yaml
# holomenus.yml (servidor) — enlazarlo desde el menú principal
principal:
  buttons:
    warps:
      icon: COMPASS
      name: "Warps"
      actions: ["[open] warps_menu"]

# personalizar los textos de tu integración
integrations:
  warps:
    enabled: true
    price-label: "&6{price} monedas"
```

o redefinir `warps_menu` entero en `holomenus/warps_menu.yml` (gana el suyo).

---

## 6. Eventos

En `org.qs.qsutils.api.event`. Se registran como cualquier listener de Bukkit.

### `HoloMenuOpenEvent` (cancelable)

Antes de abrir un menú (también al navegar con `[open]` y para Bedrock).

```java
@EventHandler
public void onOpen(HoloMenuOpenEvent e) {
    if (e.getMenuId().equals("warps_menu") && e.getPlayer().getWorld().getName().equals("eventos")) {
        e.setCancelled(true);
        e.getPlayer().sendMessage("§cNo puedes usar warps en eventos");
    }
}
```

`getPlayer()`, `getMenu()`, `getMenuId()`, `isBedrock()`.

### `HoloButtonClickEvent` (cancelable)

Al pulsar un botón de contenido (no ◀ ▶ Cerrar/Volver), en Java y en Bedrock, **antes** de ejecutar sus acciones. `getActions()` es modificable.

```java
@EventHandler
public void onClick(HoloButtonClickEvent e) {
    getLogger().info(e.getPlayer().getName() + " pulsó " + e.getButtonId() + " en " + e.getMenuId());
}
```

`getPlayer()`, `getMenu()`, `getMenuId()`, `getButton()`, `getButtonId()`, `getActions()`, `isBedrock()`.

---

## 7. Buenas prácticas

- **Hilo principal**: todos los métodos de la integración se llaman en el hilo principal; no bloquees (nada de SQL síncrono lento en `look()`, que se llama cada segundo por botón live). Cachea.
- **No lances excepciones**: QSUtils las captura y lo registra en el log, pero el botón/panel no se verá.
- **`look()` barato**: si tu dato cambia por un evento (compra, cooldown), llama a `HoloMenuAPI.refresh(player)` para actualizar al momento en vez de esperar.
- **Bedrock**: los botones de `source()` salen igual en el formulario. Si tu icono es un item custom, pon `b.bedrockIcon = "textures/items/…"` o una URL.
- **Ids únicos**: prefija tus menús (`miaddon_…`) para no chocar con los del servidor.
- **Paneles generados**: devuelve un `HoloMenu` nuevo cada vez (QSUtils le pone `id` y `generated = true`).
- **Permisos**: usa `b.permission` / `hideWithoutPermission` en vez de filtrar a mano, así Bedrock y Java se comportan igual.
- **softdepend**: si qsutils es opcional, aísla las clases que lo usan en un paquete aparte y sólo cárgalas si `isPluginEnabled("qsutils")`, como hace QSUtils con BetterModel/ModelEngine.

## 8. Problemas típicos

| Síntoma | Causa |
|---|---|
| `IllegalStateException: qsutils (menús 3D) no está cargado` | Llamas antes de que qsutils cargue → añade `depend: [qsutils]` |
| Tu acción `[algo]` hace un comando en vez de llegar a tu integración | Le falta el guion (`[miaddon-algo]`) |
| `source: x` no pinta botones | `id()` no coincide, o `integrations.x.enabled: false`, o `source()` lanzó excepción (mira el log) |
| Tu menú no sale como lo registraste | El admin tiene un menú con el mismo id en el YAML (gana el suyo) |
| Botón live vacío | `look()` devolvió `null` (clave desconocida) |
