package org.qs.qsutils.elevator;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.util.ColorUtil2;

import java.sql.*;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ElevatorManager {

    public static final class ElevatorBlockDef {
        private final String id;
        private final Material material;
        private final String name;
        private final int customModelData;

        public ElevatorBlockDef(String id, Material material, String name, int customModelData) {
            this.id = id;
            this.material = material;
            this.name = name;
            this.customModelData = customModelData;
        }

        public String getId() {
            return id;
        }

        public Material getMaterial() {
            return material;
        }

        public String getName() {
            return name;
        }

        public int getCustomModelData() {
            return customModelData;
        }
    }

    public record ElevatorBlockData(
            String id,
            String world,
            int x,
            int y,
            int z,
            String material,
            String sourceId,
            String owner,
            String itemData
    ) {}

    private final Qsutils plugin;
    private final Map<String, ElevatorBlockDef> blockDefs = new HashMap<>();
    private final Set<Material> blockMaterials = new HashSet<>();

    // =====================================================
    // REGISTRO PERSISTENTE (key -> world|x|y|z)
    // =====================================================
    private final Map<String, ElevatorBlockData> blockRegistry = new HashMap<>();

    private boolean enabled;
    private boolean materialDetect;
    private String soundName;
    private float soundVolume;
    private float soundPitch;
    private Material activatorMaterial;
    private int defaultLimit;
    private String message;
    private String noUpMessage;
    private String noDownMessage;
    private String removedMessage;
    private String breakNotSneakingMessage;
    private String breakNotOwnerMessage;
    private String activatedMessage;
    private String notConfigBlockMessage;
    private String alreadyRegisteredMessage;
    private String limitReachedMessage;

    private Connection connection;

    public ElevatorManager(Qsutils plugin, Connection connection) {
        this.plugin = plugin;
        this.connection = connection;
        reload();
    }

    public void setConnection(Connection connection) {
        this.connection = connection;
    }

    // =====================================================
    // RELOAD
    // =====================================================
    public void reload() {
        loadConfig();
        if (connection != null) {
            loadBlocks();
        }
    }

    private void loadConfig() {
        blockDefs.clear();
        blockMaterials.clear();

        enabled = plugin.getConfig().getBoolean("elevator.enabled", true);
        materialDetect = plugin.getConfig().getBoolean("elevator.material-detect", false);

        // =====================================================
        // BLOQUES CUSTOM (definiciones del ITEM, no deteccion)
        // =====================================================
        ConfigurationSection blocks = plugin.getConfig().getConfigurationSection("elevator.blocks");

        if (blocks != null) {
            for (String id : blocks.getKeys(false)) {
                String basePath = "elevator.blocks." + id;

                String rawMaterial = plugin.getConfig().getString(basePath + ".material");

                if (rawMaterial == null || rawMaterial.isEmpty()) {
                    plugin.getLogger().warning("[Ascensor] '" + id + "' no tiene material configurado.");
                    continue;
                }

                Material material;
                try {
                    material = Material.valueOf(rawMaterial.toUpperCase().replace(" ", "_"));
                } catch (Exception e) {
                    plugin.getLogger().warning("[Ascensor] Material invalido en '" + id + "': " + rawMaterial);
                    continue;
                }

                String name = plugin.getConfig().getString(basePath + ".name", rawMaterial);
                int customModelData = plugin.getConfig().getInt(basePath + ".custom-model-data", 0);

                blockDefs.put(id, new ElevatorBlockDef(id, material, name, customModelData));
                blockMaterials.add(material);
            }
        }

        // =====================================================
        // ACTIVADOR (herramienta para convertir bloque en ascensor)
        // =====================================================
        String rawActivator = plugin.getConfig().getString("elevator.activator-material", "STICK");
        try {
            activatorMaterial = Material.valueOf(rawActivator.toUpperCase().replace(" ", "_"));
        } catch (Exception e) {
            activatorMaterial = Material.STICK;
            plugin.getLogger().warning("[Ascensor] Material inválido para activador: " + rawActivator);
        }

        defaultLimit = plugin.getConfig().getInt("elevator.limit.default", 50);

        // =====================================================
        // SONIDO
        // =====================================================
        String[] sound = plugin.getConfig()
                .getString("elevator.sound", "ENTITY_ENDERMAN_TELEPORT;1;1")
                .split(";");

        soundName = sound[0];
        soundVolume = sound.length > 1 ? parseFloat(sound[1], 1F) : 1F;
        soundPitch = sound.length > 2 ? parseFloat(sound[2], 1F) : 1F;

        // =====================================================
        // MENSAJES
        // =====================================================
        message = plugin.getConfig().getString("elevator.message", "&aAscensor &7> &fPiso {floor}");
        noUpMessage = plugin.getConfig().getString("elevator.messages.no-up", "");
        noDownMessage = plugin.getConfig().getString("elevator.messages.no-down", "");
        removedMessage = plugin.getConfig().getString("elevator.messages.removed", "&cBloque de ascensor eliminado.");
        breakNotSneakingMessage = plugin.getConfig().getString("elevator.messages.break-not-sneaking", "&cAgáchate (shift) y pica para romper el bloque de ascensor.");
        breakNotOwnerMessage = plugin.getConfig().getString("elevator.messages.break-not-owner", "&cEste ascensor es de otro jugador, solo su dueño puede romperlo.");
        activatedMessage = plugin.getConfig().getString("elevator.messages.activated", "&aBloque registrado como ascensor: &e{id}");
        notConfigBlockMessage = plugin.getConfig().getString("elevator.messages.not-config-block", "&cEse bloque no está configurado como ascensor.");
        alreadyRegisteredMessage = plugin.getConfig().getString("elevator.messages.already-registered", "&cEste bloque ya es un ascensor.");
        limitReachedMessage = plugin.getConfig().getString("elevator.messages.limit-reached", "&cAlcanzaste el límite de ascensores ({limit}).");
    }

    private float parseFloat(String value, float def) {
        try {
            return Float.parseFloat(value);
        } catch (Exception e) {
            return def;
        }
    }

    // =====================================================
    // SQLITE
    // =====================================================
    private void loadBlocks() {
        try (Statement st = connection.createStatement()) {

            st.execute("""
                CREATE TABLE IF NOT EXISTS elevator_blocks (
                    id TEXT PRIMARY KEY,
                    world TEXT NOT NULL,
                    x INTEGER NOT NULL,
                    y INTEGER NOT NULL,
                    z INTEGER NOT NULL,
                    material TEXT NOT NULL,
                    item_id TEXT,
                    owner TEXT,
                    item_data TEXT
                )
            """);

            // migracion: agregar columnas que falten (tabla ya existente)
            boolean hasItemColumn = false;
            boolean hasOwnerColumn = false;
            boolean hasItemDataColumn = false;
            try (ResultSet rs = st.executeQuery("PRAGMA table_info(elevator_blocks)")) {
                while (rs.next()) {
                    String name = rs.getString("name");
                    if (name.equalsIgnoreCase("item_id")) hasItemColumn = true;
                    if (name.equalsIgnoreCase("owner")) hasOwnerColumn = true;
                    if (name.equalsIgnoreCase("item_data")) hasItemDataColumn = true;
                }
            }
            if (!hasItemColumn) {
                st.execute("ALTER TABLE elevator_blocks ADD COLUMN item_id TEXT");
            }
            if (!hasOwnerColumn) {
                st.execute("ALTER TABLE elevator_blocks ADD COLUMN owner TEXT");
            }
            if (!hasItemDataColumn) {
                st.execute("ALTER TABLE elevator_blocks ADD COLUMN item_data TEXT");
            }

        } catch (SQLException e) {
            plugin.getLogger().warning("[Ascensor] Error creando tabla elevator_blocks.");
            e.printStackTrace();
        }

        blockRegistry.clear();

        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT * FROM elevator_blocks"
        )) {
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                ElevatorBlockData data = new ElevatorBlockData(
                        rs.getString("id"),
                        rs.getString("world"),
                        rs.getInt("x"),
                        rs.getInt("y"),
                        rs.getInt("z"),
                        rs.getString("material"),
                        rs.getString("item_id"),
                        rs.getString("owner"),
                        rs.getString("item_data")
                );

                blockRegistry.put(keyOf(data.world(), data.x(), data.y(), data.z()), data);
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("[Ascensor] Error cargando bloques registrados.");
            e.printStackTrace();
        }

        Bukkit.getLogger().info(
                "[Ascensor] Bloques registrados cargados: " + blockRegistry.size()
        );
    }

    // =====================================================
    // REGISTRO DE BLOQUES
    //    id == null  -> se genera automaticamente
    // =====================================================
    public String registerBlock(Block block, String id) {
        return registerBlock(block, id, null, null, null);
    }

    public String registerBlock(Block block, String id, String sourceId) {
        return registerBlock(block, id, sourceId, null, null);
    }

    public String registerBlock(Block block, String id, String sourceId, String owner) {
        return registerBlock(block, id, sourceId, owner, null);
    }

    public String registerBlock(Block block, String id, String sourceId, String owner, String itemData) {
        if (id == null || id.isEmpty()) {
            id = "elevator-" + System.currentTimeMillis();
        }

        String world = block.getWorld().getName();
        int x = block.getX();
        int y = block.getY();
        int z = block.getZ();

        ElevatorBlockData data = new ElevatorBlockData(
                id, world, x, y, z, block.getType().name(), sourceId, owner, itemData
        );

        blockRegistry.put(keyOf(world, x, y, z), data);

        try (PreparedStatement ps = connection.prepareStatement("""
            INSERT OR REPLACE INTO elevator_blocks
            (id, world, x, y, z, material, item_id, owner, item_data)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        """)) {
            ps.setString(1, id);
            ps.setString(2, world);
            ps.setInt(3, x);
            ps.setInt(4, y);
            ps.setInt(5, z);
            ps.setString(6, block.getType().name());
            ps.setString(7, sourceId);
            ps.setString(8, owner);
            ps.setString(9, itemData);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("[Ascensor] Error guardando bloque " + id + ".");
            e.printStackTrace();
        }

        return id;
    }

    public boolean unregisterBlock(Block block) {
        ElevatorBlockData data = blockRegistry.remove(
                keyOf(block.getWorld().getName(), block.getX(), block.getY(), block.getZ())
        );
        if (data == null) return false;

        try (PreparedStatement ps = connection.prepareStatement("""
            DELETE FROM elevator_blocks
            WHERE world = ? AND x = ? AND y = ? AND z = ?
        """)) {
            ps.setString(1, data.world());
            ps.setInt(2, data.x());
            ps.setInt(3, data.y());
            ps.setInt(4, data.z());
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return true;
    }

    public boolean unregisterBlockById(String id) {
        for (Map.Entry<String, ElevatorBlockData> entry : blockRegistry.entrySet()) {
            if (entry.getValue().id().equalsIgnoreCase(id)) {
                blockRegistry.remove(entry.getKey());

                try (PreparedStatement ps = connection.prepareStatement(
                        "DELETE FROM elevator_blocks WHERE id = ?"
                )) {
                    ps.setString(1, entry.getValue().id());
                    ps.executeUpdate();
                } catch (SQLException e) {
                    e.printStackTrace();
                }

                return true;
            }
        }
        return false;
    }

    public boolean isRegisteredBlock(Block block) {
        return blockRegistry.containsKey(
                keyOf(block.getWorld().getName(), block.getX(), block.getY(), block.getZ())
        );
    }

    public ElevatorBlockData getElevatorBlockData(Block block) {
        return blockRegistry.get(
                keyOf(block.getWorld().getName(), block.getX(), block.getY(), block.getZ())
        );
    }

    public Collection<ElevatorBlockData> getRegisteredBlocks() {
        return blockRegistry.values();
    }

    private String keyOf(String world, int x, int y, int z) {
        return world + "|" + x + "|" + y + "|" + z;
    }

    public boolean isEnabled() {
        return enabled;
    }

    // =====================================================
    // DETECCION (registro persistente + opcional material)
    // =====================================================
    public boolean isElevatorAt(Block block) {
        if (isRegisteredBlock(block)) return true;

        if (materialDetect) {
            return blockMaterials.contains(block.getType());
        }

        return false;
    }

    // =====================================================
    // ITEMS
    // =====================================================
    public ItemStack buildItem(String id) {
        ElevatorBlockDef def = blockDefs.get(id.toLowerCase());
        if (def == null) return new ItemStack(Material.BARRIER);

        ItemStack item = new ItemStack(def.getMaterial());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        if (def.getName() != null && !def.getName().isEmpty()) {
            meta.displayName(ColorUtil2.parse(def.getName()));
        }
        if (def.getCustomModelData() > 0) {
            meta.setCustomModelData(def.getCustomModelData());
        }

        item.setItemMeta(meta);
        return item;
    }

    // =====================================================
    // IDS DISPONIBLES PARA /give (definidos en config)
    // =====================================================
    public Set<String> getGiveIds() {
        return blockDefs.keySet();
    }

    // =====================================================
    // ACTIVADOR / LIMITES
    // =====================================================
    public Material getActivatorMaterial() {
        return activatorMaterial;
    }

    public int getDefaultLimit() {
        return defaultLimit;
    }

    public boolean isConfiguredMaterial(Material material) {
        return blockMaterials.contains(material);
    }

    public ItemStack buildItemForMaterial(Material material) {
        for (ElevatorBlockDef def : blockDefs.values()) {
            if (def.getMaterial() == material) {
                return buildItem(def.getId());
            }
        }
        return null;
    }

    public int countOwnedBlocks(String ownerUuid) {
        int count = 0;
        for (ElevatorBlockData data : blockRegistry.values()) {
            if (ownerUuid.equalsIgnoreCase(data.owner())) count++;
        }
        return count;
    }

    public int getMaxBlocks(Player player) {
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            String perm = info.getPermission().toLowerCase();
            if (perm.equals("qsutils.elevator.limit.unlimited")) return Integer.MAX_VALUE;
        }
        int max = defaultLimit;
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            String perm = info.getPermission().toLowerCase();
            String prefix = "qsutils.elevator.limit.";
            if (perm.startsWith(prefix)) {
                String value = perm.substring(prefix.length());
                try {
                    int n = Integer.parseInt(value);
                    if (n > max) max = n;
                } catch (NumberFormatException ignored) {}
            }
        }
        return max;
    }

    public ElevatorBlockDef getBlockDef(String id) {
        return blockDefs.get(id.toLowerCase());
    }

    public Set<String> getBlockIds() {
        return blockDefs.keySet();
    }

    // =========================================================
    // ENCONTRAR PISO
    // direction: +1 subir | -1 bajar
    // Busca el siguiente bloque de ascensor en la MISMA linea
    // vertical (misma X y Z) y devuelve donde colocar al jugador.
    // =========================================================
    public Location findFloor(Player player, int direction) {
        if (!enabled) return null;

        Location feet = player.getLocation();
        World world = player.getWorld();

        int x = feet.getBlockX();
        int z = feet.getBlockZ();
        int startY = feet.getBlockY() - 1;
        int min = world.getMinHeight();
        int max = world.getMaxHeight();

        for (int y = startY + direction;
             y >= min && y < max;
             y += direction) {

            Block block = world.getBlockAt(x, y, z);

            if (!isElevatorAt(block)) continue;

            // espacio libre para el jugador encima del bloque
            if (!isPassable(x, y + 1, z, world)) continue;
            if (!isPassable(x, y + 2, z, world)) continue;

            return new Location(
                    world,
                    x + 0.5,
                    y + 1.0,
                    z + 0.5,
                    feet.getYaw(),
                    0f
            );
        }

        return null;
    }

    private boolean isPassable(int x, int y, int z, World world) {
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) return false;

        Material material = world.getBlockAt(x, y, z).getType();
        return material.isAir() || !material.isCollidable();
    }

    // =========================================================
    // GETTERS
    // =========================================================
    public String getSoundName() {
        return soundName;
    }

    public float getSoundVolume() {
        return soundVolume;
    }

    public float getSoundPitch() {
        return soundPitch;
    }

    public String getMessage() {
        return message;
    }

    public String getNoUpMessage() {
        return noUpMessage;
    }

    public String getNoDownMessage() {
        return noDownMessage;
    }

    public String getRemovedMessage() {
        return removedMessage;
    }

    public String getBreakNotSneakingMessage() {
        return breakNotSneakingMessage;
    }

    public String getBreakNotOwnerMessage() {
        return breakNotOwnerMessage;
    }

    public String getActivatedMessage() {
        return activatedMessage;
    }

    public String getNotConfigBlockMessage() {
        return notConfigBlockMessage;
    }

    public String getAlreadyRegisteredMessage() {
        return alreadyRegisteredMessage;
    }

    public String getLimitReachedMessage() {
        return limitReachedMessage;
    }
}