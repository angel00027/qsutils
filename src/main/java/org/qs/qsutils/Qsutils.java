package org.qs.qsutils;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.qs.qsutils.command.QSUtilsCommand;
import org.qs.qsutils.item.ItemManager;
import org.qs.qsutils.listener.VelocityMessageListener;
import org.qs.qsutils.placeholder.TranslateExpansion;
import org.qs.qsutils.util.SchedulerManager;
import org.qs.qsutils.util.UpdateChecker;

public final class Qsutils extends JavaPlugin {


    private SchedulerManager schedulerManager;
    private ItemManager itemManager;

    @Override
    public void onEnable() {


        // 🔹 cargar config
        saveDefaultConfig();
        itemManager = new ItemManager(this);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new TranslateExpansion().register();
            getLogger().info("QSUtils conectado con PlaceholderAPI!");
        } else {
            getLogger().warning("PlaceholderAPI no encontrado!");
        }

        if (getCommand("qsutils") != null) {
            QSUtilsCommand command = new QSUtilsCommand(this);
            getCommand("qsutils").setExecutor(command);
            getCommand("qsutils").setTabCompleter(command);
        } else {
            getLogger().severe("El comando qsutils no está registrado en plugin.yml");
        }

        // 🔥 AQUI LO IMPORTANTE
        schedulerManager = new SchedulerManager(this);
        // Update checker
        iniciarUpdateChecker();


        getServer().getMessenger().registerOutgoingPluginChannel(
                this,
                "qsutils:main"
        );

        getServer().getMessenger().registerIncomingPluginChannel(
                this,
                "qsutils:main",
                new VelocityMessageListener(this)
        );

        getLogger().info("QSUtils activado correctamente.");
    }

    // 🔹 reload limpio
    public void reloadPluginConfig() {

        reloadConfig();

        if (schedulerManager != null) {
            schedulerManager.stop(); // crea este método
        }
        if (itemManager != null) {
            itemManager.reload();
        }
        schedulerManager = new SchedulerManager(this);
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

    @Override
    public void onDisable() {
        getLogger().info("QSUtils desactivado.");
    }
}
