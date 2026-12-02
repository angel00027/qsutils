package org.qs.qsutils;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.qs.qsutils.ads.*;
import org.qs.qsutils.ads.gui.AdsEditorListener;
import org.qs.qsutils.ads.gui.ButtonEditChatListener;
import org.qs.qsutils.ads.gui.ButtonEditListener;
import org.qs.qsutils.ads.gui.ImagesEditorListener;
import org.qs.qsutils.ads.listener.AdClickListener;
import org.qs.qsutils.ads.listener.AdProtectionListener;
import org.qs.qsutils.ads.listener.ChatInputListener;
import org.qs.qsutils.ads.listener.ChunkListener;
import org.qs.qsutils.ads.listener.PosterPlaceListener;
import org.qs.qsutils.ads.listener.SelectionListener;
import org.qs.qsutils.ads.shop.*;
import org.qs.qsutils.ads.shop.listener.AdBuyListener;
import org.qs.qsutils.ads.shop.listener.AdImageChatListener;
import org.qs.qsutils.ads.shop.listener.AdMarketListener;
import org.qs.qsutils.ads.shop.listener.AdTimeChatListener;
import org.qs.qsutils.codes.EventCodeManager;
import org.qs.qsutils.codes.admin.*;
import org.qs.qsutils.command.*;
import org.qs.qsutils.craft.CraftAdminGUI;
import org.qs.qsutils.craft.CraftGUI;
import org.qs.qsutils.craft.CraftQueueManager;
import org.qs.qsutils.craft.RecipeManager;
import org.qs.qsutils.database.SQLiteManager;
import org.qs.qsutils.elevator.ElevatorListener;
import org.qs.qsutils.elevator.ElevatorManager;
import org.qs.qsutils.gui.ItemStorageGUI;
import org.qs.qsutils.item.ItemManager;
import org.qs.qsutils.item.ItemStorageManager;
import org.qs.qsutils.listener.ItemStorageGUIListener;
import org.qs.qsutils.listener.VelocityMessageListener;
import org.qs.qsutils.placeholder.QSUtilsPlaceholders;
import org.qs.qsutils.scheduler.admin.*;
import org.qs.qsutils.shop.ShopListener;
import org.qs.qsutils.streamer.*;
import org.qs.qsutils.streamer.admin.AdminStreamerChatListener;
import org.qs.qsutils.streamer.admin.AdminStreamerEditGUI;
import org.qs.qsutils.streamer.admin.AdminStreamerEditGUIListener;
import org.qs.qsutils.streamer.admin.AdminStreamerSessionManager;
import org.qs.qsutils.streamer.gui.StreamerEditGUI;
import org.qs.qsutils.streamer.gui.StreamerGUI;
import org.qs.qsutils.streamer.gui.StreamerListGUI;
import org.qs.qsutils.streamer.gui.StreamerProfileGUI;
import org.qs.qsutils.streamer.listener.*;
import org.qs.qsutils.streamer.reward.StreamerRewardManager;
import org.qs.qsutils.util.MessageManager;
import org.qs.qsutils.util.SchedulerManager;
import org.qs.qsutils.util.UpdateChecker;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Qsutils extends JavaPlugin {

    private SchedulerManager schedulerManager;
    private ItemManager itemManager;
    private ItemStorageManager itemStorageManager;
    private ElevatorManager elevatorManager;
    private RecipeManager recipeManager;
    private CraftAdminGUI craftAdminGUI;
    private CraftQueueManager craftQueueManager;
    private ItemStorageGUI itemStorageGUI;
    private StreamerManager streamerManager;
    private StreamerGUI streamerGUI;
    private StreamerSetupManager streamerSetupManager;
    private StreamerEditGUI streamerEditGUI;
    private StreamerListGUI streamerListGUI;
    private StreamerProfileGUI streamerProfileGUI;
    private MessageManager messageManager;
    private EventCodeManager eventCodeManager;
    private SQLiteManager sqliteManager;
    private AdShopManager adShopManager;
    private AdminStreamerSessionManager adminStreamerSessionManager;
    private PosterImageManager posterImageManager;

    private StreamerRewardManager streamerRewardManager;
    // ADS
    private SelectionManager selectionManager;
    private AdManager adManager;
    private org.qs.qsutils.holomenu.HoloMenuManager holoMenuManager;

    public org.qs.qsutils.holomenu.HoloMenuManager getHoloMenuManager() {
        return holoMenuManager;
    }

    // Addons en plugins/qsutils/addons/*.jar
    private org.qs.qsutils.addon.AddonLoader addonLoader;

    public org.qs.qsutils.addon.AddonLoader getAddonLoader() {
        return addonLoader;
    }
    private Economy economy;
    private AdminStreamerEditGUI adminStreamerEditGUI;
    // CODE ADMIN
    private CodeAdminGUI codeAdminGUI;
    private CodeAdminEditGUI codeAdminEditGUI;
    private CodeCodeListGUI codeCodeListGUI;
    private CodeAdminSessionManager codeAdminSessionManager;
    // SCHEDULER ADMIN
    private SchedAdminGUI schedAdminGUI;
    private SchedAdminEditGUI schedAdminEditGUI;
    private SchedAdminSessionManager schedAdminSessionManager;
    // =====================================================
    // LIVE COOLDOWN GLOBAL (ANTI RESTART)
    // =====================================================
    private final Map<UUID, Long> liveCommandCooldownMap = new ConcurrentHashMap<>();

    @Override
    public void onLoad() {
        // antes de que Geyser, QSTexturs y Nexo arranquen: así cargan el pack/iconos nuevos sin reiniciar dos veces
        org.qs.qsutils.holomenu.BedrockPack.build(this, null, true);
        // fuente de las placas de nombre en el pack de QSTexturs / Nexo (antes de que generen su pack)
        try {
            java.io.File bb = new java.io.File(getDataFolder(), "bossbars.yml");
            String invisible = bb.isFile() ? org.qs.qsutils.nameplate.BossbarManager.invisibleColor(
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(bb)) : "YELLOW";
            org.qs.qsutils.nameplate.NpFont.build(getDataFolder(), invisible, getLogger());
        } catch (Exception e) {
            getLogger().warning("[Nameplates] " + e.getMessage());
        }
    }

    private org.qs.qsutils.nameplate.NameplateManager nameplateManager;
    private org.qs.qsutils.nameplate.BossbarManager bossbarManager;
    private org.qs.qsutils.chat.ChatManager chatManager;
    private org.qs.qsutils.chat.TabManager tabManager;
    private org.qs.qsutils.comandos.ComandosManager comandosManager;

    public org.qs.qsutils.comandos.ComandosManager getComandosManager() {
        return comandosManager;
    }

    public org.qs.qsutils.nameplate.NameplateManager getNameplateManager() {
        return nameplateManager;
    }

    @Override
    public void onEnable() {
        // 🔹 cargar config
        saveDefaultConfig();
        initDatabase();
        initEconomy();
        initCore();
        initItems();
        initElevators();
        initCrafts();
        initStreamers();
        initAds();
        initPlaceholders();
        initSchedulers();
        initCommands();
        initListeners();
        iniciarUpdateChecker();

        // 🔥 OPTIMIZACIÓN DE CARGA EN FRÍO (Evita picos en primer clic del GUI)
        warmupBukkitComponents();

        // 🔹 addons de plugins/qsutils/addons/*.jar (al final: ya está todo listo para la API)
        addonLoader = new org.qs.qsutils.addon.AddonLoader(this);
        try {
            addonLoader.loadAll();
        } catch (Throwable t) {
            getLogger().warning("[Addons] Error general cargando addons: " + t);
        }

        getLogger().info("QSUtils activado correctamente.");
    }

    /**
     * Fuerza la inicialización estática de clases pesadas de NMS/CraftBukkit
     * para que no causen micro-lag durante la experiencia de juego.
     */
    private void warmupBukkitComponents() {
        getLogger().info("Pre-cargando componentes del inventario de anuncios...");
        try {
            // Inicializar CraftBlockStates para agilizar la lectura de ItemMeta complejos
            Class.forName("org.bukkit.craftbukkit.block.CraftBlockStates");

            // Forzar lectura inicial interna emulando un contenedor pesado
            org.bukkit.inventory.ItemStack warmupItem = new org.bukkit.inventory.ItemStack(org.bukkit.Material.SHULKER_BOX);
            if (warmupItem.getItemMeta() != null) {
                warmupItem.getItemMeta().getDisplayName();
            }
        } catch (ClassNotFoundException e) {
            // Salvaguarda por si el servidor usa una estructura no convencional
            try {
                org.bukkit.inventory.ItemStack fallback = new org.bukkit.inventory.ItemStack(org.bukkit.Material.CHEST);
                fallback.getItemMeta();
            } catch (Exception ignored) {}
        }
    }

    // =====================================================
    // INIT CORE
    // =====================================================
    private void initDatabase() {
        sqliteManager = new SQLiteManager();
        sqliteManager.connect();
    }

    private void initEconomy() {
        RegisteredServiceProvider<Economy> rsp =
                getServer().getServicesManager().getRegistration(Economy.class);

        if (rsp != null) economy = rsp.getProvider();
    }

    private void initCore() {
        messageManager = new MessageManager(this);
        schedulerManager = new SchedulerManager(this);
        schedulerManager.start();
    }

    // =====================================================
    // ITEMS
    // =====================================================
    private void initItems() {
        itemManager = new ItemManager(this);
        itemStorageManager = new ItemStorageManager(this);
        itemStorageGUI = new ItemStorageGUI(this);
    }

    // =====================================================
    // ELEVATORS
    // =====================================================
    private void initElevators() {
        elevatorManager = new ElevatorManager(this, sqliteManager.getConnection());
    }

    // =====================================================
    // CRAFTS
    // =====================================================
    private void initCrafts() {
        recipeManager = new RecipeManager(this);
        craftQueueManager = new CraftQueueManager(this);
        craftAdminGUI = new CraftAdminGUI(this);
    }

    // =====================================================
    // STREAMERS
    // =====================================================
    private void initStreamers() {
        streamerManager = new StreamerManager(this, sqliteManager.getConnection());
        streamerSetupManager = new StreamerSetupManager();

        streamerEditGUI = new StreamerEditGUI(this);
        streamerGUI = new StreamerGUI(this);
        streamerListGUI = new StreamerListGUI(this);
        streamerProfileGUI = new StreamerProfileGUI(this);
        streamerRewardManager =
                new StreamerRewardManager(this);
        eventCodeManager = new EventCodeManager(this, sqliteManager.getConnection());
        eventCodeManager.load();

        adminStreamerEditGUI = new AdminStreamerEditGUI(this);
        adminStreamerSessionManager = new AdminStreamerSessionManager();

        codeAdminGUI = new CodeAdminGUI(this);
        codeAdminEditGUI = new CodeAdminEditGUI(this);
        codeCodeListGUI = new CodeCodeListGUI(this);
        codeAdminSessionManager = new CodeAdminSessionManager();

        schedAdminGUI = new SchedAdminGUI(this);
        schedAdminEditGUI = new SchedAdminEditGUI(this);
        schedAdminSessionManager = new SchedAdminSessionManager();

        if (getConfig().getConfigurationSection("live-cooldowns") != null) {
            for (String key : getConfig().getConfigurationSection("live-cooldowns").getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    long time = getConfig().getLong("live-cooldowns." + key);
                    liveCommandCooldownMap.put(uuid, time);
                } catch (Exception ignored) {}
            }
        }
    }


    public SQLiteManager getSqliteManager() {
        return sqliteManager;
    }

    // =====================================================
    // PLACEHOLDERS
    // =====================================================
    private void initPlaceholders() {

        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {

            getLogger().info("PlaceholderAPI detectado.");

            boolean registered = new QSUtilsPlaceholders(this).register();

            getLogger().info("TranslateExpansion registrada: " + registered);


        } else {

            getLogger().warning("PlaceholderAPI NO detectado.");
        }
    }
    // =====================================================
    // ADS (IMPORTANTE FIX - SINCRONIZADO EN SEGUNDOS)
    // =====================================================
    private void initAds() {
        selectionManager = new SelectionManager();
        adManager = new AdManager(this);
        adShopManager = new AdShopManager(this);
        posterImageManager = new PosterImageManager(this);
        posterImageManager.load();

        // 1. Cargar displays desde el archivo ads.yml
        adManager.loadDisplays();

        // 2. Render inicial amortiguado para evitar lag en el arranque del servidor
        Bukkit.getScheduler().runTaskLater(this, () -> {
            getLogger().info("Generando render inicial de pantallas publicitarias...");
            adManager.renderAll();
        }, 40L);

        // 3. TASK DE ROTACIÓN OPTIMIZADA (Ejecución rigurosa cada 1 segundo)
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (adManager == null) return;

            for (AdDisplay display : adManager.getDisplays()) {
                // Si no tiene imágenes o solo tiene una, no hay necesidad de rotar nada
                if (display.getImages() == null || display.getImages().size() <= 1) {
                    continue;
                }

                // 🔥 CORRECCIÓN: Sumar 1 segundo exacto por cada ciclo del reloj
                display.setTicks(display.getTicks() + 1);

                // 🔥 UNIFICACIÓN: Usamos el parseInterval de esta misma clase que ya devuelve segundos
                int intervalSeconds = parseInterval(display.getInterval());

                // Si el contador de segundos alcanza el intervalo configurado, rotamos de forma limpia
                if (display.getTicks() >= intervalSeconds) {
                    display.setTicks(0); // Reiniciar el contador de segundos en el hilo principal

                    // Avanzar página de forma síncrona en el objeto
                    display.nextPage();

                    // Renderizar usando la cola segura y con candados de AdManager
                    adManager.renderDisplay(display);
                }
            }
        }, 20L, 20L); // Se ejecuta estrictamente cada 20 ticks (1 segundo)
    }

    private void initCommands(){
        if (getCommand("qsutils") != null) {
            QSUtilsCommand command = new QSUtilsCommand(this);
            getCommand("qsutils").setExecutor(command);
            getCommand("qsutils").setTabCompleter(command);
        } else {
            getLogger().severe("El comando qsutils no está registrado en plugin.yml");
        }

        LiveCommand liveCommand = new LiveCommand(this);

        getCommand("live").setExecutor(liveCommand);
        getCommand("live").setTabCompleter(liveCommand);

        getCommand("editstream").setExecutor(new StreamerAdminCommand(this));
        getCommand("streamers").setExecutor(new StreamerListCommand(this));
        CodeCommand codeCommand = new CodeCommand(this);

        getCommand("code").setExecutor(codeCommand);
        getCommand("code").setTabCompleter(new CodeTabCompleter(eventCodeManager));

        PointsCommand pointsCommand = new PointsCommand(this);

        getCommand("points").setExecutor(pointsCommand);
        getCommand("points").setTabCompleter(new PointsTabCompleter());

        AdCommand adCommand = new AdCommand(this);

        getCommand("ads").setExecutor(adCommand);
        getCommand("ads").setTabCompleter(new AdTabCompleter(this));

        getCommand("adminstreamer").setExecutor(new AdminStreamerCommand(this));
        getCommand("adminstreamer").setTabCompleter(new AdminStreamerTabCompleter(this));

        CodeAdminCommand codeAdminCommand = new CodeAdminCommand(this);
        getCommand("admincode").setExecutor(codeAdminCommand);
        getCommand("admincode").setTabCompleter(new CodeAdminTabCompleter(this));

        SchedAdminCommand schedAdminCommand = new SchedAdminCommand(this);
        getCommand("schedadmin").setExecutor(schedAdminCommand);
        getCommand("schedadmin").setTabCompleter(new SchedAdminTabCompleter(this));
    }

    private void initListeners() {
        getServer().getMessenger().registerOutgoingPluginChannel(this, "qsutils:main");

        getServer().getMessenger().registerIncomingPluginChannel(
                this,
                "qsutils:main",
                new VelocityMessageListener(this)
        );

        getServer().getPluginManager().registerEvents(new ItemStorageGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new StreamerGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new StreamerSetupListener(this), this);
        getServer().getPluginManager().registerEvents(new StreamerEditGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new StreamerListGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new StreamerProfileGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new ShopListener(this), this);
        getServer().getPluginManager().registerEvents(new AdProtectionListener(this), this);

        Bukkit.getPluginManager().registerEvents(new SelectionListener(this, this.selectionManager), this);
        getServer().getPluginManager().registerEvents(new AdClickListener(adManager), this);

        // Menús holográficos 3D
        holoMenuManager = new org.qs.qsutils.holomenu.HoloMenuManager(this);
        holoMenuManager.load();
        getServer().getPluginManager().registerEvents(
                new org.qs.qsutils.holomenu.HoloMenuListener(holoMenuManager), this);
        if (getCommand("holomenu") != null) {
            org.qs.qsutils.holomenu.HoloMenuCommand hmc = new org.qs.qsutils.holomenu.HoloMenuCommand(holoMenuManager);
            getCommand("holomenu").setExecutor(hmc);
            getCommand("holomenu").setTabCompleter(hmc);
        }

        // Placas de nombre + bossbars
        try {
            nameplateManager = new org.qs.qsutils.nameplate.NameplateManager(this);
            bossbarManager = new org.qs.qsutils.nameplate.BossbarManager(this);
            nameplateManager.load();
            bossbarManager.load();
            getServer().getPluginManager().registerEvents(nameplateManager, this);
            getServer().getPluginManager().registerEvents(bossbarManager, this);
            org.qs.qsutils.nameplate.NameplateCommand npc =
                    new org.qs.qsutils.nameplate.NameplateCommand(this, nameplateManager, bossbarManager);
            getServer().getPluginManager().registerEvents(npc, this);
            for (String c : new String[]{"placa", "qsbar"}) {
                if (getCommand(c) != null) {
                    getCommand(c).setExecutor(npc);
                    getCommand(c).setTabCompleter(npc);
                }
            }
        } catch (Exception e) {
            getLogger().severe("Error iniciando placas/bossbars: " + e.getMessage());
        }

        // Chat (formato, tags, colores, canales, anuncios) + tablist
        try {
            chatManager = new org.qs.qsutils.chat.ChatManager(this);
            tabManager = new org.qs.qsutils.chat.TabManager(this);
            chatManager.load();
            tabManager.load();
            org.qs.qsutils.chat.ChatMenu chatMenu = new org.qs.qsutils.chat.ChatMenu(this, chatManager, tabManager);
            getServer().getPluginManager().registerEvents(chatManager, this);
            getServer().getPluginManager().registerEvents(tabManager, this);
            getServer().getPluginManager().registerEvents(chatMenu, this);
            org.qs.qsutils.chat.ChatCommand chatCmd = new org.qs.qsutils.chat.ChatCommand(chatManager, tabManager, chatMenu);
            for (String c : new String[]{"chat", "tags", "chatcolor", "canal"}) {
                if (getCommand(c) != null) {
                    getCommand(c).setExecutor(chatCmd);
                    getCommand(c).setTabCompleter(chatCmd);
                }
            }
        } catch (Throwable e) {
            getLogger().severe("Error iniciando chat/tablist: " + e);
        }

        // Comandos por grupo: autocompletado + bloqueo (comandos.yml)
        try {
            comandosManager = new org.qs.qsutils.comandos.ComandosManager(this);
            comandosManager.load();
            getServer().getPluginManager().registerEvents(comandosManager, this);
            if (getCommand("comandos") != null) {
                org.qs.qsutils.comandos.ComandosCommand cc = new org.qs.qsutils.comandos.ComandosCommand(comandosManager);
                getCommand("comandos").setExecutor(cc);
                getCommand("comandos").setTabCompleter(cc);
            }
        } catch (Throwable e) {
            getLogger().severe("Error iniciando comandos por grupo: " + e);
        }
        getServer().getPluginManager().registerEvents(new ButtonEditListener(this), this);
        getServer().getPluginManager().registerEvents(new ButtonEditChatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new AdImageChatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new AdTimeChatListener(this), this);
        getServer().getPluginManager().registerEvents(new AdsEditorListener(this), this);
        getServer().getPluginManager().registerEvents(new ImagesEditorListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatInputListener(this), this);
        getServer().getPluginManager().registerEvents(new AdminStreamerEditGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new AdminStreamerChatListener(this), this);
        getServer().getPluginManager().registerEvents(new CodeAdminGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new CodeAdminEditGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new CodeCodeListGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new CodeAdminChatListener(this), this);
        getServer().getPluginManager().registerEvents(new SchedAdminGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new SchedAdminEditGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new SchedAdminChatListener(this), this);
        getServer().getPluginManager().registerEvents(new AdMarketListener(this), this);
        getServer().getPluginManager().registerEvents(new PosterPlaceListener(this), this);
        getServer().getPluginManager().registerEvents(new ChunkListener(this), this);
        getServer().getPluginManager().registerEvents(new AdBuyListener(this), this);
        getServer().getPluginManager().registerEvents(new ElevatorListener(this), this);
        getServer().getPluginManager().registerEvents(new CraftGUI(this), this);
        getServer().getPluginManager().registerEvents(craftAdminGUI, this);
    }

    public Economy getEconomy() {
        return economy;
    }

    public AdminStreamerEditGUI getAdminStreamerEditGUI() {
        return adminStreamerEditGUI;
    }

    public AdminStreamerSessionManager getAdminStreamerSessionManager() {
        return adminStreamerSessionManager;
    }

    public CodeAdminGUI getCodeAdminGUI() {
        return codeAdminGUI;
    }

    public CodeAdminEditGUI getCodeAdminEditGUI() {
        return codeAdminEditGUI;
    }

    public CodeCodeListGUI getCodeCodeListGUI() {
        return codeCodeListGUI;
    }

    public CodeAdminSessionManager getCodeAdminSessionManager() {
        return codeAdminSessionManager;
    }

    public SchedAdminGUI getSchedAdminGUI() {
        return schedAdminGUI;
    }

    public SchedAdminEditGUI getSchedAdminEditGUI() {
        return schedAdminEditGUI;
    }

    public SchedAdminSessionManager getSchedAdminSessionManager() {
        return schedAdminSessionManager;
    }

    public AdShopManager getAdShopManager() {
        return adShopManager;
    }

    public PosterImageManager getPosterImageManager() {
        return posterImageManager;
    }

    public StreamerRewardManager getStreamerRewardManager() {
        return streamerRewardManager;
    }
    // =====================================================
    // SCHEDULERS EXTRA
    // =====================================================
    private void initSchedulers() {
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (adManager != null && adShopManager != null) {
                adShopManager.clean(adManager);
            }
        }, 20L * 60, 20L * 60);
    }

    public static int parseInterval(String input) {
        input = input.toLowerCase().trim();

        if (input.endsWith("s")) {
            return Integer.parseInt(input.replace("s", ""));
        }
        if (input.endsWith("m")) {
            return Integer.parseInt(input.replace("m", "")) * 60;
        }
        if (input.endsWith("h")) {
            return Integer.parseInt(input.replace("h", "")) * 3600;
        }

        return Integer.parseInt(input);
    }

    public StreamerEditGUI getStreamerEditGUI() {
        return streamerEditGUI;
    }

    public AdManager getAdManager() {
        return adManager;
    }

    public EventCodeManager getEventCodeManager() {
        return eventCodeManager;
    }

    public StreamerSetupManager getStreamerSetupManager() {
        return streamerSetupManager;
    }

    // 🔹 reload limpio
    public void reloadPluginConfig() {
        reloadConfig();

        if (schedulerManager != null) {
            schedulerManager.reload();
        }
        if (itemStorageManager != null) {
            itemStorageManager.load();
        }
        if (itemManager != null) {
            itemManager.reload();
        }

        // RECONNECT SQLITE PRIMERO para no usar conexiones viejas cerradas
        if (sqliteManager != null) {
            sqliteManager.disconnect();
            sqliteManager.connect();
            java.sql.Connection newConnection = sqliteManager.getConnection();

            // Re-apuntar los managers que usan la conexion compartida
            if (streamerManager != null) {
                streamerManager.setConnection(newConnection);
                streamerManager.reload();
            }
            if (elevatorManager != null) {
                elevatorManager.setConnection(newConnection);
                elevatorManager.reload();
            }
        }

        if (eventCodeManager != null) {
            eventCodeManager.reload();
        }

        if (recipeManager != null) {
            recipeManager.reload();
        }

        if (craftQueueManager != null) {
            craftQueueManager.load();
        }
    }

    public SelectionManager getSelectionManager() {
        return selectionManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public StreamerManager getStreamerManager() {
        return streamerManager;
    }

    public StreamerGUI getStreamerGUI() {
        return streamerGUI;
    }

    public ItemStorageManager getItemStorageManager() {
        return itemStorageManager;
    }

    public ItemStorageGUI getItemStorageGUI() {
        return itemStorageGUI;
    }

    public StreamerListGUI getStreamerListGUI() { return streamerListGUI; }
    public StreamerProfileGUI getStreamerProfileGUI() { return streamerProfileGUI; }

    public Map<UUID, Long> getLiveCooldownMap() {
        return liveCommandCooldownMap;
    }

    public SchedulerManager getScheduler() {
        return schedulerManager;
    }

    // ==========================================================
    // 🔹 Comprobador de actualizaciones
    // ==========================================================
    private void iniciarUpdateChecker() {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            UpdateChecker checker = new UpdateChecker(this, 134705);
            checker.checkForUpdates();
            Bukkit.getPluginManager().registerEvents(checker, this);
            getLogger().info("✅ UpdateChecker registrado correctamente.");
        }, 40L);
    }

    public ItemManager getItemManager() {
        return itemManager;
    }

    public ElevatorManager getElevatorManager() {
        return elevatorManager;
    }

    public RecipeManager getRecipeManager() {
        return recipeManager;
    }

    public CraftAdminGUI getCraftAdminGUI() {
        return craftAdminGUI;
    }

    public CraftQueueManager getCraftQueueManager() {
        return craftQueueManager;
    }

    public SchedulerManager getSchedulerManager() {
        return schedulerManager;
    }
    @Override
    public void onDisable() {

        getLogger().info("Apagando QSUtils...");

        // Primero los addons (dependen de qsutils)
        if (addonLoader != null) addonLoader.disableAll();

        try {
            if (nameplateManager != null) nameplateManager.shutdown();
            if (bossbarManager != null) bossbarManager.shutdown();
            if (chatManager != null) chatManager.shutdown();
            if (tabManager != null) tabManager.shutdown();
        } catch (Exception e) {
            getLogger().severe("Error cerrando placas/bossbars: " + e.getMessage());
        }

        if (holoMenuManager != null) {
            try {
                holoMenuManager.shutdown();
            } catch (Exception e) {
                getLogger().severe("Error cerrando menús 3D: " + e.getMessage());
            }
        }

        // =====================================================
        // 1. DETENER TASKS
        // =====================================================

        if (schedulerManager != null) {

            try {

                schedulerManager.stop();

            } catch (Exception e) {

                getLogger().severe(
                        "Error deteniendo schedulerManager: "
                                + e.getMessage()
                );
            }
        }

        // =====================================================
        // 2. GUARDAR SHOP
        // =====================================================

        if (adShopManager != null) {

            try {

                adShopManager.save();

            } catch (Exception e) {

                getLogger().severe(
                        "Error guardando AdShopManager: "
                                + e.getMessage()
                );
            }
        }

        // =====================================================
        // 3. SHUTDOWN COMPLETO DEL ADMANAGER
        // =====================================================

        if (adManager != null) {

            try {

                adManager.shutdown();

            } catch (Exception e) {

                getLogger().severe(
                        "Error apagando AdManager: "
                                + e.getMessage()
                );

                e.printStackTrace();
            }
        }

        // =====================================================
        // 4. LIMPIEZA EXTRA DE SEGURIDAD
        // =====================================================

        int removedFrames = 0;
        int removedButtons = 0;

        try {

            PersistentDataType<String, String> stringType =
                    PersistentDataType.STRING;

            NamespacedKey displayKey =
                    adManager != null
                            ? adManager.getAdDisplayKey()
                            : null;

            NamespacedKey buttonKey =
                    adManager != null
                            ? adManager.getAdButtonKey()
                            : null;

            for (World world : Bukkit.getWorlds()) {

                for (GlowItemFrame frame :
                        world.getEntitiesByClass(
                                GlowItemFrame.class
                        )) {

                    if (!frame.isValid()) {
                        continue;
                    }

                    if (displayKey != null &&
                            frame.getPersistentDataContainer()
                                    .has(displayKey, stringType)) {

                        frame.remove();

                        removedFrames++;

                        continue;
                    }

                    if (buttonKey != null &&
                            frame.getPersistentDataContainer()
                                    .has(buttonKey, stringType)) {

                        frame.remove();

                        removedButtons++;
                    }
                }
            }

        } catch (Exception e) {

            getLogger().warning(
                    "Error en limpieza final: "
                            + e.getMessage()
            );
        }

        if (removedFrames > 0 ||
                removedButtons > 0) {

            getLogger().info(
                    "🧹 Limpieza completada -> "
                            + removedFrames
                            + " pantallas | "
                            + removedButtons
                            + " botones"
            );
        }

        // =====================================================
        // 5. GUARDAR COOLDOWNS
        // =====================================================

        try {

            getConfig().set(
                    "live-cooldowns",
                    null
            );

            for (Map.Entry<UUID, Long> entry :
                    liveCommandCooldownMap.entrySet()) {

                getConfig().set(
                        "live-cooldowns."
                                + entry.getKey(),
                        entry.getValue()
                );
            }

            saveConfig();

        } catch (Exception e) {

            getLogger().severe(
                    "Error guardando config: "
                            + e.getMessage()
            );
        }

        getLogger().info(
                "QSUtils desactivado correctamente."
        );
    }
}