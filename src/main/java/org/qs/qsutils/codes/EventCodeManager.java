package org.qs.qsutils.codes;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.action.ActionContext;
import org.qs.qsutils.action.ActionExecutor;
import org.qs.qsutils.shop.ShopItem;

import java.io.File;
import java.sql.*;
import java.util.*;

public class EventCodeManager {

    // =========================
    // MEMORY (EVENTS ONLY)
    // =========================
    private final Map<String, EventCodeData> events = new HashMap<>();
    private final Qsutils plugin;
    private final Map<String, ShopItem> shopItems = new HashMap<>();
    private Material closeMaterial;
    private int closeSlot;
    private String closeName;
    private List<String> closeLore;
    private String shopTitle;
    private int shopSize;
    // =========================
    // SQLITE
    // =========================
    private Connection connection;

    public EventCodeManager(Qsutils plugin, Connection connection) {
        this.plugin = plugin;
        this.connection = connection;
    }
    // =====================================================
    // LOAD
    // =====================================================
    public void load() {
        loadSQLite();
        loadEvents();
        loadShop();
        repopulateCodesFromDatabase(); // <--- ¡Añadimos esta llamada fundamental!
        Bukkit.getLogger().info(
                "Loaded " + events.size() + " events"
        );
    }


    /**
     * Sincroniza la base de datos con la memoria RAM al iniciar el servidor,
     * asignando los códigos guardados a sus respectivos eventos según su prefijo.
     */
    private void repopulateCodesFromDatabase() {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT DISTINCT code FROM player_codes")) {

            int repopulatedCount = 0;

            while (rs.next()) {
                String code = rs.getString("code").toUpperCase();

                // Buscamos si existe algún evento configurado cuyo nombre empiece
                // con las mismas letras iniciales del prefijo del código (ej: TWI -> twitch_sub)
                for (EventCodeData event : events.values()) {
                    String eventName = event.getEventName();
                    String prefix = eventName.substring(0, Math.min(eventName.length(), 3)).toUpperCase();

                    if (code.startsWith(prefix + "-")) {
                        // Si el código no está en la memoria del evento, lo reinyectamos
                        if (!event.getCodes().contains(code)) {
                            event.getCodes().add(code);
                            repopulatedCount++;
                        }
                        break; // Código emparejado, pasamos al siguiente
                    }
                }
            }

            if (repopulatedCount > 0) {
                Bukkit.getLogger().info("[Qsutils] Sincronizados " + repopulatedCount + " códigos dinámicos desde SQLite a la memoria RAM.");
            }

        } catch (SQLException e) {
            Bukkit.getLogger().severe("[Qsutils] Error al repoblar los códigos desde la base de datos.");
            e.printStackTrace();
        }
    }

    private void loadShop() {
        File file = new File("plugins/qsutils", "shop.yml");

        if (!file.exists()) {
            plugin.saveResource("shop.yml", false);
        }

        var config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        shopItems.clear();

        // =========================
        // SHOP SETTINGS
        // =========================
        shopTitle = config.getString("shop.title", "Shop de Puntos");
        shopSize = config.getInt("shop.size", 27);

        var close = config.getConfigurationSection("shop.close-button");
        if (close != null) {
            closeMaterial = Material.valueOf(close.getString("material", "BARRIER"));
            closeSlot = close.getInt("slot", 22);
            closeName = close.getString("name", "§cCerrar tienda");
            closeLore = close.getStringList("lore");
        }

        // =========================
        // ITEMS
        // =========================
        var section = config.getConfigurationSection("shop.items");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            String path = "shop.items." + id;
            int slot = config.getInt(path + ".slot");
            int price = config.getInt(path + ".price");

            Material material = Material.valueOf(
                    config.getString(path + ".material", "STONE")
            );

            String name = config.getString(path + ".name", id);
            List<String> lore = config.getStringList(path + ".lore");
            List<String> actions = config.getStringList(path + ".actions");

            shopItems.put(
                    id.toLowerCase(),
                    new ShopItem(id, slot, price, material, name, lore, actions)
            );
        }
    }

    public String getShopTitle() { return shopTitle; }
    public int getShopSize() { return shopSize; }

    public boolean buyItem(Player player, String id) {
        ShopItem item = shopItems.get(id.toLowerCase());
        if (item == null) return false;

        int points = getPoints(player.getName());
        if (points < item.getPrice()) return false;

        removePoints(player.getName(), item.getPrice());

        ActionContext context = new ActionContext(plugin, player, player);
        ActionExecutor.execute(context, item.getActions());

        return true;
    }

    public ShopItem getShopItemBySlot(int slot) {
        for (ShopItem item : shopItems.values()) {
            if (item.getSlot() == slot) {
                return item;
            }
        }
        return null;
    }

    public Collection<ShopItem> getShopItems() { return shopItems.values(); }

    // =====================================================
    // SQLITE INIT
    // =====================================================
    private void loadSQLite() {
        try {
            File dbFile = new File("plugins/qsutils", "data.db");

            if (!dbFile.getParentFile().exists()) {
                dbFile.getParentFile().mkdirs();
            }

            connection = DriverManager.getConnection(
                    "jdbc:sqlite:" + dbFile.getAbsolutePath()
            );

            try (Statement st = connection.createStatement()) {
                st.execute("""
                    CREATE TABLE IF NOT EXISTS player_codes (
                        player TEXT NOT NULL,
                        code TEXT NOT NULL,
                        PRIMARY KEY(player, code)
                    )
                """);

                st.execute("""
                    CREATE TABLE IF NOT EXISTS player_points (
                        player TEXT PRIMARY KEY,
                        points INTEGER NOT NULL
                    )
                """);

                st.execute("""
                    CREATE TABLE IF NOT EXISTS redeemed_reusable_codes (
                        player TEXT NOT NULL,
                        code TEXT NOT NULL,
                        PRIMARY KEY(player, code)
                    )
                """);

                st.execute("""
                    CREATE TABLE IF NOT EXISTS code_limits (
                        code TEXT PRIMARY KEY,
                        maxUses INTEGER NOT NULL
                    )
                """);

                st.execute("""
                    CREATE TABLE IF NOT EXISTS disabled_codes (
                        code TEXT PRIMARY KEY
                    )
                """);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public int getPoints(String player) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT points FROM player_points WHERE player = ?"
        )) {
            ps.setString(1, player.toLowerCase());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt("points");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public void addPoints(String player, int amount) {
        try (PreparedStatement ps = connection.prepareStatement("""
            INSERT INTO player_points (player, points)
            VALUES (?, ?)
            ON CONFLICT(player) DO UPDATE SET points = points + ?
        """)) {
            ps.setString(1, player.toLowerCase());
            ps.setInt(2, amount);
            ps.setInt(3, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public boolean hasUsedReusableCode(String player, String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM redeemed_reusable_codes WHERE player = ? AND code = ?"
        )) {
            ps.setString(1, player.toLowerCase());
            ps.setString(2, code.toUpperCase());
            ResultSet rs = ps.executeQuery();
            return rs.next();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public void setReusableCodeUsed(String player, String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO redeemed_reusable_codes (player, code) VALUES (?, ?)"
        )) {
            ps.setString(1, player.toLowerCase());
            ps.setString(2, code.toUpperCase());
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // CAPACIDAD POR CODIGO (code_limits)
    // =====================================================
    private static final int NO_OVERRIDE = Integer.MIN_VALUE;

    /**
     * Devuelve la capacidad personalizada de un codigo concreto.
     * Si el codigo no tiene override devuelve NO_OVERRIDE.
     */
    public int getCodeLimitOverride(String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT maxUses FROM code_limits WHERE code = ?"
        )) {
            ps.setString(1, code.toUpperCase());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt("maxUses");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return NO_OVERRIDE;
    }

    public boolean hasCodeLimitOverride(String code) {
        return getCodeLimitOverride(code) != NO_OVERRIDE;
    }

    /**
     * Capacidad efectiva de un codigo: la override individual si existe,
     * si no, la del evento (-1 = ilimitado).
     */
    public int getCodeCapacity(EventCodeData event, String code) {
        int override = getCodeLimitOverride(code);
        return override == NO_OVERRIDE ? event.getMaxUses() : override;
    }

    /**
     * Cambia la capacidad (usos maximos) de UN codigo concreto.
     * @param maxUses valor mayor o igual que -1 (-1 = ilimitado)
     */
    public void setCodeMaxUses(String code, int maxUses) {
        if (maxUses < -1) return;
        try (PreparedStatement ps = connection.prepareStatement("""
            INSERT INTO code_limits (code, maxUses) VALUES (?, ?)
            ON CONFLICT(code) DO UPDATE SET maxUses = excluded.maxUses
        """)) {
            ps.setString(1, code.toUpperCase());
            ps.setInt(2, maxUses);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // HABILITAR / DESHABILITAR CODIGO (disabled_codes)
    // =====================================================
    public boolean isCodeDisabled(String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM disabled_codes WHERE code = ?"
        )) {
            ps.setString(1, code.toUpperCase());
            ResultSet rs = ps.executeQuery();
            return rs.next();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public void setCodeDisabled(String code, boolean disabled) {
        try {
            if (disabled) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "INSERT OR IGNORE INTO disabled_codes (code) VALUES (?)"
                )) {
                    ps.setString(1, code.toUpperCase());
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = connection.prepareStatement(
                        "DELETE FROM disabled_codes WHERE code = ?"
                )) {
                    ps.setString(1, code.toUpperCase());
                    ps.executeUpdate();
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /**
     * Lista de jugadores (nombres) que ya canjearon un codigo reutilizable.
     */
    public List<String> getReusableCodeUsers(String code) {
        List<String> users = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT player FROM redeemed_reusable_codes WHERE code = ? ORDER BY rowid"
        )) {
            ps.setString(1, code.toUpperCase());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                users.add(rs.getString("player"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return users;
    }

    // =====================================================
    // NOTIFICAR A ADMINISTRADORES
    // =====================================================
    public void notifyAdmins(String message) {
        String full = "&8[&6Codigos&8] &r" + message;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.hasPermission("qsutils.code.admin")) {
                p.sendMessage(org.qs.qsutils.util.ColorUtil2.parseLegacy(full));
            }
        }
        Bukkit.getConsoleSender().sendMessage(org.qs.qsutils.util.ColorUtil2.parseLegacy(full));
    }

    public void removePoints(String player, int amount) {
        try (PreparedStatement ps = connection.prepareStatement("""
            UPDATE player_points
            SET points = MAX(points - ?, 0)
            WHERE player = ?
        """)) {
            ps.setInt(1, amount);
            ps.setString(2, player.toLowerCase());
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void setPoints(String player, int amount) {
        try (PreparedStatement ps = connection.prepareStatement("""
            INSERT INTO player_points (player, points)
            VALUES (?, ?)
            ON CONFLICT(player) DO UPDATE SET points = excluded.points
        """)) {
            ps.setString(1, player.toLowerCase());
            ps.setInt(2, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // LOAD EVENTS.YML
    // =====================================================
    private void loadEvents() {
        File eventsFile = new File("plugins/qsutils", "events.yml");

        if (!eventsFile.exists()) {
            try {
                eventsFile.getParentFile().mkdirs();
                eventsFile.createNewFile();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        var config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(eventsFile);
        events.clear();

        if (config.getConfigurationSection("eventos") == null) return;

        for (String event : config.getConfigurationSection("eventos").getKeys(false)) {
            String base = "eventos." + event;
            List<String> actions = config.getStringList(base + ".actions");
            List<String> codes = new ArrayList<>(
                    config.getStringList(base + ".codigos")
                            .stream()
                            .map(String::toUpperCase)
                            .toList()
            );
            boolean reusable = config.getBoolean(base + ".reusable", false);
            int maxUses = config.getInt(base + ".max-uses", -1);
            boolean includeInAll = config.getBoolean(base + ".include-in-all", false);
            int weight = config.getInt(base + ".weight", 1);
            boolean enabled = config.getBoolean(base + ".enabled", true);

            events.put(
                    event.toLowerCase(),
                    new EventCodeData(event, actions, codes, reusable, includeInAll, weight, maxUses, enabled)
            );
        }
    }

    public int getReusableCodeUses(String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM redeemed_reusable_codes WHERE code = ?"
        )) {
            ps.setString(1, code.toUpperCase());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    // =====================================================
    // ADD CODE (SQLITE)
    // =====================================================
    public void addCode(String player, String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO player_codes (player, code) VALUES (?, ?)"
        )) {
            ps.setString(1, player.toLowerCase());
            ps.setString(2, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // GET CODES
    // =====================================================
    public List<String> getPlayerCodes(String player) {
        List<String> codes = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT code FROM player_codes WHERE player = ?"
        )) {
            ps.setString(1, player.toLowerCase());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                codes.add(rs.getString("code"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return codes;
    }

    // =====================================================
    // REMOVE CODE
    // =====================================================
    public void removeCode(String player, String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM player_codes WHERE player = ? AND code = ?"
        )) {
            ps.setString(1, player.toLowerCase());
            ps.setString(2, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // GENERATE CODE
    // =====================================================
    public String generateCode(String eventName, String playerName) {
        EventCodeData event = getEvent(eventName);
        if (event == null) return null;
        if (!event.isEnabled()) return null;

        String code = (
                eventName.substring(0, Math.min(eventName.length(), 3)).toUpperCase()
                        + "-" +
                        UUID.randomUUID()
                                .toString()
                                .substring(0, 5)
                                .toUpperCase()
        );

        event.getCodes().add(code);
        addCode(playerName, code);
        return code;
    }

    // =====================================================
    // REDEEM CODE (CORREGIDO PARA EVITAR FILTRACIONES DE GENERATEALL)
    // =====================================================
    public boolean redeemCode(Player player, String code) {
        code = code.toUpperCase();
        String name = player.getName().toLowerCase();

        EventCodeData foundEvent = getEventByCode(code);
        if (foundEvent == null) {
            return false;
        }

        // Evento deshabilitado o codigo deshabilitado: no se puede canjear
        if (!foundEvent.isEnabled() || isCodeDisabled(code)) {
            return false;
        }

        // =====================================================
        // CASO A: EL EVENTO ES REUSABLE (CÓDIGO GLOBAL)
        // =====================================================
        if (foundEvent.isReusable()) {
            if (hasUsedReusableCode(name, code)) {
                return false;
            }

            // Capacidad: override por codigo si existe, si no la del evento
            int cap = getCodeCapacity(foundEvent, code);
            if (cap > 0) {
                int currentUses = getReusableCodeUses(code);
                if (currentUses >= cap) {
                    return false;
                }
            }

            notifyAdmins(
                    "&e" + player.getName()
                            + " &fb esta canjeando el codigo &e" + code
                            + " &fdel evento &e" + foundEvent.getEventName() + "&f."
            );

            ActionContext context = new ActionContext(plugin, player, player);
            ActionExecutor.execute(context, foundEvent.getActions());

            setReusableCodeUsed(name, code);
            // ¡CORRECCIÓN!: No borramos de player_codes aquí porque los reusables no usan player_codes obligatoriamente
            return true;
        }

        // =====================================================
        // CASO B: EL EVENTO ES NORMAL / FALSE (CÓDIGOS PRIVADOS)
        // =====================================================
        List<String> playerCodes = getPlayerCodes(name);
        if (!playerCodes.contains(code)) {
            return false; // El código está cargado en memoria, ¡pero no le pertenece a este jugador en SQLite!
        }

        notifyAdmins(
                "&e" + player.getName()
                        + " &fb esta canjeando el codigo privado &e" + code
                        + " &fdel evento &e" + foundEvent.getEventName() + "&f."
        );

        ActionContext context = new ActionContext(plugin, player, player);
        ActionExecutor.execute(context, foundEvent.getActions());

        // Borrado quirúrgico en la base de datos para este jugador únicamente
        removeCode(name, code);

        // Si ya no queda NINGÚN jugador con este mismo código asignado en SQLite,
        // entonces lo removemos por completo de la memoria RAM del evento.
        if (!isCodeAssignedToAnyone(code)) {
            foundEvent.getCodes().remove(code);
        }

        return true;
    }

    /**
     * Comprueba si un código sigue vinculado a algún usuario en la base de datos SQLite.
     */
    private boolean isCodeAssignedToAnyone(String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM player_codes WHERE code = ? LIMIT 1"
        )) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public EventCodeData getEventByCode(String code) {
        code = code.toUpperCase();
        for (EventCodeData event : events.values()) {
            if (event.getCodes().contains(code)) {
                return event;
            }
        }
        return null;
    }

    public int getRemainingUses(String code) {
        EventCodeData event = getEventByCode(code);
        if (event == null) return 0;
        int cap = getCodeCapacity(event, code);
        if (cap < 0) return -1;

        return Math.max(0, cap - getReusableCodeUses(code));
    }

    // =====================================================
    // SISTEMA DE ELIMINACIÓN AVANZADO (ADMIN)
    // =====================================================
    public boolean adminRemoveSpecificCode(String playerName, String code) {
        code = code.toUpperCase();
        String name = playerName.toLowerCase();

        EventCodeData foundEvent = getEventByCode(code);
        if (foundEvent != null) {
            foundEvent.getCodes().remove(code);
        }

        List<String> playerCodes = getPlayerCodes(name);
        if (!playerCodes.contains(code)) {
            return false;
        }

        removeCode(name, code);
        return true;
    }

    public void adminRemoveAllPlayerCodes(String playerName) {
        String name = playerName.toLowerCase();
        List<String> playerCodes = getPlayerCodes(name);

        for (String code : playerCodes) {
            EventCodeData foundEvent = getEventByCode(code);
            if (foundEvent != null) {
                foundEvent.getCodes().remove(code);
            }
        }

        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM player_codes WHERE player = ?")) {
            ps.setString(1, name);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void adminRemoveAllServerCodes() {
        for (EventCodeData event : events.values()) {
            event.getCodes().clear();
        }

        try (Statement st = connection.createStatement()) {
            st.execute("DELETE FROM player_codes");
            st.execute("DELETE FROM redeemed_reusable_codes");
            st.execute("DELETE FROM code_limits");
            st.execute("DELETE FROM disabled_codes");
        } catch (SQLException e) {
            e.printStackTrace();
        }
        notifyAdmins("&c&lWIPE: &r&cTODOS los codigos del servidor han sido eliminados.");
    }

    public void adminRemovePlayerCodesByEvent(String playerName, String eventName) {
        EventCodeData eventData = getEvent(eventName);
        if (eventData == null) return;

        String name = playerName.toLowerCase();
        List<String> playerCodes = getPlayerCodes(name);
        Set<String> eventCodes = new HashSet<>(eventData.getCodes());

        List<String> codesToRemove = new ArrayList<>();
        for (String code : playerCodes) {
            if (eventCodes.contains(code)) {
                codesToRemove.add(code);
            }
        }

        eventData.getCodes().removeAll(codesToRemove);

        if (codesToRemove.isEmpty()) return;

        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM player_codes WHERE player = ? AND code = ?")) {
            connection.setAutoCommit(false);
            for (String code : codesToRemove) {
                ps.setString(1, name);
                ps.setString(2, code);
                ps.addBatch();
            }
            ps.executeBatch();
            connection.commit();
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            try { connection.rollback(); connection.setAutoCommit(true); } catch (SQLException ignored) {}
            e.printStackTrace();
        }

        if (eventData.isReusable()) {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM redeemed_reusable_codes WHERE player = ? AND code = ?")) {
                connection.setAutoCommit(false);
                for (String code : codesToRemove) {
                    ps.setString(1, name);
                    ps.setString(2, code);
                    ps.addBatch();
                }
                ps.executeBatch();
                connection.commit();
                connection.setAutoCommit(true);
            } catch (SQLException e) {
                try { connection.rollback(); connection.setAutoCommit(true); } catch (SQLException ignored) {}
                e.printStackTrace();
            }
        }
    }

    public void adminRemoveCodesByEvent(String eventName) {
        EventCodeData eventData = getEvent(eventName);
        if (eventData == null) return;

        List<String> codesToRemove = new ArrayList<>(eventData.getCodes());
        eventData.getCodes().clear();

        if (codesToRemove.isEmpty()) return;

        try (PreparedStatement psCodes = connection.prepareStatement("DELETE FROM player_codes WHERE code = ?")) {
            connection.setAutoCommit(false);
            for (String code : codesToRemove) {
                psCodes.setString(1, code);
                psCodes.addBatch();
            }
            psCodes.executeBatch();
            connection.commit();
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            try { connection.rollback(); connection.setAutoCommit(true); } catch (SQLException ignored) {}
            e.printStackTrace();
        }

        if (eventData.isReusable()) {
            try (PreparedStatement psReusable = connection.prepareStatement("DELETE FROM redeemed_reusable_codes WHERE code = ?")) {
                connection.setAutoCommit(false);
                for (String code : codesToRemove) {
                    psReusable.setString(1, code);
                    psReusable.addBatch();
                }
                psReusable.executeBatch();
                connection.commit();
                connection.setAutoCommit(true);
            } catch (SQLException e) {
                try { connection.rollback(); connection.setAutoCommit(true); } catch (SQLException ignored) {}
                e.printStackTrace();
            }
        }

        // Limpieza de metadata por codigo (capacidad personalizada / estado deshabilitado)
        try (PreparedStatement psLimits = connection.prepareStatement("DELETE FROM code_limits WHERE code = ?");
             PreparedStatement psDisabled = connection.prepareStatement("DELETE FROM disabled_codes WHERE code = ?")) {
            connection.setAutoCommit(false);
            for (String code : codesToRemove) {
                psLimits.setString(1, code);
                psLimits.addBatch();
                psDisabled.setString(1, code);
                psDisabled.addBatch();
            }
            psLimits.executeBatch();
            psDisabled.executeBatch();
            connection.commit();
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            try { connection.rollback(); connection.setAutoCommit(true); } catch (SQLException ignored) {}
            e.printStackTrace();
        }
        notifyAdmins("&cTODOS los codigos del evento &f" + eventName + " &chan sido eliminados.");
    }

    public boolean isCodeAvailable(String code) {
        EventCodeData event = getEventByCode(code);
        if (event == null) return false;
        if (isCodeDisabled(code)) return false;
        int cap = getCodeCapacity(event, code);
        if (cap < 0) return true;

        return getReusableCodeUses(code) < cap;
    }

    // =====================================================
    // ADMIN: CRUD EVENTS
    // =====================================================
    public void createEvent(String eventName) {
        List<String> emptyActions = new ArrayList<>();
        List<String> emptyCodes = new ArrayList<>();
        EventCodeData data = new EventCodeData(
                eventName, emptyActions, emptyCodes, false, false, 1, -1, true
        );
        events.put(eventName.toLowerCase(), data);
        saveEvent(eventName);
        notifyAdmins("&aNuevo evento creado: &f" + eventName);
    }

    public void removeEvent(String eventName) {
        EventCodeData data = events.remove(eventName.toLowerCase());
        if (data != null) {
            adminRemoveCodesByEvent(eventName);
        }
        removeEventFromYml(eventName);
        notifyAdmins("&cEvento eliminado: &f" + eventName);
    }

    // =====================================================
    // ADMIN: AGREGAR / QUITAR CODIGOS INDIVIDUALES
    // =====================================================
    public boolean adminAddCode(String eventName, String code) {
        EventCodeData event = getEvent(eventName);
        if (event == null) return false;

        String finalCode = code.toUpperCase();
        if (event.getCodes().contains(finalCode)) {
            return false;
        }

        event.getCodes().add(finalCode);
        saveEvent(eventName);
        notifyAdmins("&aCodigo agregado a &f" + eventName + "&a: &e" + finalCode);
        return true;
    }

    /**
     * Elimina un codigo de un evento y toda su metadata en la base de datos
     * (jugadores asignados, usos, capacidad y estado).
     */
    public boolean adminRemoveSingleCode(String eventName, String code) {
        EventCodeData event = getEvent(eventName);
        if (event == null) return false;

        String finalCode = code.toUpperCase();
        boolean removed = event.getCodes().remove(finalCode);
        if (!removed) return false;

        saveEvent(eventName);
        cleanupCodeMetadata(finalCode);
        notifyAdmins("&cCodigo eliminado del evento &f" + eventName + "&c: &e" + finalCode);
        return true;
    }

    private void cleanupCodeMetadata(String code) {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM player_codes WHERE code = ?"
        )) {
            ps.setString(1, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM redeemed_reusable_codes WHERE code = ?"
        )) {
            ps.setString(1, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM code_limits WHERE code = ?"
        )) {
            ps.setString(1, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM disabled_codes WHERE code = ?"
        )) {
            ps.setString(1, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void renameEvent(String oldName, String newName) {
        EventCodeData data = events.remove(oldName.toLowerCase());
        if (data == null) return;

        EventCodeData renamed = new EventCodeData(
                newName, data.getActions(), data.getCodes(),
                data.isReusable(), data.isIncludeInAll(),
                data.getWeight(), data.getMaxUses(), data.isEnabled()
        );
        events.put(newName.toLowerCase(), renamed);

        adminRemoveCodesByEvent(oldName);
        removeEventFromYml(oldName);
        saveEvent(newName);
        notifyAdmins("&eEvento renombrado: &f" + oldName + " &e-> &f" + newName);
    }

    public void setEventEnabled(String eventName, boolean enabled) {
        EventCodeData old = events.get(eventName.toLowerCase());
        if (old == null) return;
        events.put(eventName.toLowerCase(), new EventCodeData(
                old.getEventName(), old.getActions(), old.getCodes(),
                old.isReusable(), old.isIncludeInAll(), old.getWeight(), old.getMaxUses(), enabled
        ));
        saveEvent(eventName);
        notifyAdmins(
                (enabled ? "&aEvento habilitado: &f" : "&cEvento deshabilitado: &f") + eventName
        );
    }

    public void setEventReusable(String eventName, boolean reusable) {
        EventCodeData old = events.get(eventName.toLowerCase());
        if (old == null) return;
        events.put(eventName.toLowerCase(), new EventCodeData(
                old.getEventName(), old.getActions(), old.getCodes(),
                reusable, old.isIncludeInAll(), old.getWeight(), old.getMaxUses(), old.isEnabled()
        ));
        saveEvent(eventName);
        notifyAdmins(
                "&eReutilizable de &f" + eventName + " &e-> &f" + (reusable ? "SI" : "NO")
        );
    }

    public void setEventMaxUses(String eventName, int maxUses) {
        EventCodeData old = events.get(eventName.toLowerCase());
        if (old == null) return;
        events.put(eventName.toLowerCase(), new EventCodeData(
                old.getEventName(), old.getActions(), old.getCodes(),
                old.isReusable(), old.isIncludeInAll(), old.getWeight(), maxUses, old.isEnabled()
        ));
        saveEvent(eventName);
        notifyAdmins(
                "&eUsos maximos de &f" + eventName + " &e-> &f"
                        + (maxUses < 0 ? "Ilimitado" : maxUses)
        );
    }

    public void setEventWeight(String eventName, int weight) {
        EventCodeData old = events.get(eventName.toLowerCase());
        if (old == null) return;
        events.put(eventName.toLowerCase(), new EventCodeData(
                old.getEventName(), old.getActions(), old.getCodes(),
                old.isReusable(), old.isIncludeInAll(), weight, old.getMaxUses(), old.isEnabled()
        ));
        saveEvent(eventName);
        notifyAdmins("&ePeso de &f" + eventName + " &e-> &f" + weight);
    }

    public void setEventIncludeInAll(String eventName, boolean include) {
        EventCodeData old = events.get(eventName.toLowerCase());
        if (old == null) return;
        events.put(eventName.toLowerCase(), new EventCodeData(
                old.getEventName(), old.getActions(), old.getCodes(),
                old.isReusable(), include, old.getWeight(), old.getMaxUses(), old.isEnabled()
        ));
        saveEvent(eventName);
        notifyAdmins(
                "&eGeneracion masiva de &f" + eventName + " &e-> &f" + (include ? "SI" : "NO")
        );
    }

    public void addAction(String eventName, String action) {
        EventCodeData old = events.get(eventName.toLowerCase());
        if (old == null) return;
        List<String> newActions = new ArrayList<>(old.getActions());
        newActions.add(action);
        events.put(eventName.toLowerCase(), new EventCodeData(
                old.getEventName(), newActions, old.getCodes(),
                old.isReusable(), old.isIncludeInAll(), old.getWeight(), old.getMaxUses(), old.isEnabled()
        ));
        saveEvent(eventName);
        notifyAdmins("&aAccion agregada a &f" + eventName + "&a: &f" + action);
    }

    public void removeAction(String eventName, int index) {
        EventCodeData old = events.get(eventName.toLowerCase());
        if (old == null) return;
        List<String> newActions = new ArrayList<>(old.getActions());
        String removed = null;
        if (index >= 0 && index < newActions.size()) {
            removed = newActions.remove(index);
        }
        events.put(eventName.toLowerCase(), new EventCodeData(
                old.getEventName(), newActions, old.getCodes(),
                old.isReusable(), old.isIncludeInAll(), old.getWeight(), old.getMaxUses(), old.isEnabled()
        ));
        saveEvent(eventName);
        notifyAdmins(
                "&cAccion eliminada de &f" + eventName
                        + (removed != null ? "&c: &f" + removed : "")
        );
    }

    // =====================================================
    // SAVE EVENT TO EVENTS.YML
    // =====================================================
    public void saveEvent(String eventName) {
        EventCodeData data = events.get(eventName.toLowerCase());
        if (data == null) return;

        File eventsFile = new File("plugins/qsutils", "events.yml");
        var config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(eventsFile);

        String base = "eventos." + eventName;
        config.set(base + ".actions", data.getActions());
        config.set(base + ".codigos", data.getCodes());
        config.set(base + ".reusable", data.isReusable());
        config.set(base + ".max-uses", data.getMaxUses());
        config.set(base + ".include-in-all", data.isIncludeInAll());
        config.set(base + ".weight", data.getWeight());
        config.set(base + ".enabled", data.isEnabled());

        try {
            config.save(eventsFile);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void removeEventFromYml(String eventName) {
        File eventsFile = new File("plugins/qsutils", "events.yml");
        var config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(eventsFile);
        config.set("eventos." + eventName, null);
        try {
            config.save(eventsFile);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // =====================================================
    // GETTERS
    // =====================================================
    public EventCodeData getEvent(String name) { return events.get(name.toLowerCase()); }
    public Material getCloseMaterial() { return closeMaterial; }
    public int getCloseSlot() { return closeSlot; }
    public String getCloseName() { return closeName; }
    public List<String> getCloseLore() { return closeLore; }
    public Collection<EventCodeData> getEvents() { return events.values(); }

    public void reload() {
        loadEvents();
        loadShop();
        Bukkit.getLogger().info("Qsutils recargado correctamente");
    }
}