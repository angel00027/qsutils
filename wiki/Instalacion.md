# Instalación y compilación

[← Inicio](Home.md)

## Instalar en el servidor

1. Copia `qsutils.jar` a `plugins/`.
2. Arranca el servidor: se crean `plugins/qsutils/config.yml`, `holomenus.yml`, `chat.yml`, etc.
3. Edita lo que necesites y recarga (`/qsutils reload all`, `/holomenu reload`, `/chat reload`, `/placa reload`).

## Dependencias (todas opcionales — `softdepend`)

| Plugin | Para qué |
|---|---|
| **PlaceholderAPI** | `%placeholders%` en textos y expansión `%qsutils_…%` |
| **Vault** (+ economía y LuckPerms) | dinero en crafteos/anuncios, `{dinero}`, `{rango}` |
| **floodgate** (+ Geyser) | menús 3D como formularios para Bedrock |
| **Nexo** / **QSTexturs** | iconos personalizados, glifos, fuentes de placas |
| **BetterModel** | modelos 3D en las vistas previas de los menús |
| **ModelEngine** (R4) | modelos 3D en las vistas previas de los menús |
| Qskit, QsCrates, QsPets, QsClan, qsjobs, QsCosmetics, QsProteccion (+ProtectionStones), QsRecompensas | integraciones de los menús 3D |

Si un plugin no está, su parte simplemente no se activa (el resto funciona).

## Compilar

Requisitos: **JDK 21+** y **Maven**.

```bash
mvn -q -o package -DskipTests
```

Sale `target/qsutils-1.0.jar`. Para desplegar, cópialo a `plugins/qsutils.jar` del servidor (guarda una copia `.bak` del anterior).

### Carpeta `libs/`

Las APIs de los plugins propios y de terceros que no están en Maven se compilan desde jars en `libs/` (dependencias `system` en `pom.xml`):

```
libs/Qskit.jar  QsCrates.jar  QsPets.jar  QsClan.jar  qsjobs.jar  QsCosmetics.jar
     QsProteccion.jar  ProtectionStones.jar  QsRecompensas.jar
     floodgate.jar  bettermodel-api-3.6.0.jar  ModelEngine.jar
```

Si cambia la API de uno de esos plugins, vuelve a copiar su jar desde `plugins/` del servidor a `libs/`.

> El código usa **reflexión** para APIs de 1.21.4+ (por ejemplo `ItemMeta#setItemModel`), porque compila contra `paper-api 1.21`.

## Notas de arquitectura

- Todas las clases que tocan un plugin opcional están **aisladas** (p. ej. `HoloModelBridge` para BetterModel, `HoloMegBridge` para ModelEngine, `BedrockForms` para Floodgate) y se cargan sólo si ese plugin está activo. Así qsutils arranca aunque falten.
- Las integraciones de menús 3D se instancian por nombre de clase (`Class.forName`) sólo si el plugin correspondiente está habilitado.
