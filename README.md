# QSUtils

entity["software","QSUtils","Minecraft plugin utilitario avanzado"] es un plugin utilitario avanzado para servidores Minecraft diseñado para la traducción de placeholders incompatibles, conversión de colores modernos (HEX / MiniMessage) a legacy y un potente sistema de automatización de anuncios y eventos integrando Discord y Minecraft.

---

## 🚀 Características principales

### 🎨 Conversión de colores inteligente

QSUtils detecta y convierte automáticamente:

* HEX estilo Minecraft (`§x§F§F§A§A§0§0`)
* MiniMessage HEX (`<#ffaa00>`)
* MiniMessage con nombres (`<gold>`, `<gray>`, `<green>`)

➡️ Todo se convierte a formato legacy (`§6`, `§7`, `§a`)

---

### 💬 Sistema de Discord

Integración directa con Webhooks de Discord

* Anuncios simples
* Broadcasts configurables
* Embeds completos
* Placeholders compatibles (PlaceholderAPI)
* Envío simultáneo a Minecraft

**Comandos:**

```
/qsutils discord announce <mensaje>
/qsutils discord broadcast <tipo>
```

---

### ⏰ Scheduler avanzado

Sistema de automatización de tareas:

* ONCE (una vez)
* DAILY (diario)
* WEEKLY (semanal)
* MONTHLY (mensual)
* INTERVAL (cada X tiempo)
* COUNTDOWN (nuevo 🔥)

Soporta zona horaria:

```yml
timezone: "America/Guayaquil"
```

---

### 🔥 COUNTDOWN (nuevo sistema)

Permite ejecutar acciones antes de eventos importantes:

* Reinicios automáticos
* Eventos programados
* Mantenimientos

Placeholder dinámico:

```
%qsutils_countdown_<task>%
```

Ejemplo:

```
Tiempo restante: 5m 30s
```

---

### 📢 Broadcast inteligente

Sistema anti-spam automático:

* 30m, 15m, 5m
* 3m, 2m, 1m
* 30s, 10s, 5s

✔ Ideal para servidores grandes

---

### 🔁 Intervalos automáticos

```yml
type: INTERVAL
every: 10m
run-on-start: true
```

Soporta:

* segundos (10s)
* minutos (5m)
* horas (2h)
* días (1d)

---

## 🧩 Compatibilidad

* PlaceholderAPI
* DecentHolograms
* HolographicDisplays
* FancyHolograms
* Plugins HEX / MiniMessage
* Paper 1.21+

---

## 📦 Instalación

**Requisitos:**

* Java 21+
* Paper 1.21+
* PlaceholderAPI

**Instalación:**

1. Coloca `QSUtils.jar` en `/plugins/`
2. Reinicia el servidor

---

## 📜 Comandos

```
/qsutils version
/qsutils reload

/qsutils item <categoria> <item>
/qsutils item <categoria> all
/qsutils give <player> <cat> <item> [amount]

/qsutils discord announce <msg>
/qsutils discord broadcast <type>

/qsutils scheduler reset <task>
```

---

## 🔐 Permisos

```
qsutils.use
qsutils.item
qsutils.give
qsutils.debug
qsutils.scheduler
qsutils.reload
```

---

## 🎒 Sistema de Items

```yml
items:
  gema_titan:
    material: DIAMOND
    name: "&#ff4444✦ Gema del Titán"
    lore:
      - "&7Una reliquia poderosa."
```

### Opciones:

* material
* name
* lore
* enchants
* glow
* flags
* custom-model-data
* unbreakable

---

## 🧠 Placeholders

```
%qsutils_color_<text>%
%qsutils_strip_<text>%
%qsutils_upper_<text>%
%qsutils_lower_<text>%
%qsutils_raw_<text>%
```

---

## 👨‍💻 Autor

QUESITO_ECU

Discord: [https://dsc.gg/quesitosvr](https://dsc.gg/quesitosvr)

---

## ⭐ Recomendado para

* Survival RPG
* Crates
* Bosses
* Eventos automáticos
* Hologramas dinámicos
* Servidores grandes
