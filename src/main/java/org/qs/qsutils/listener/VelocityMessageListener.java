package org.qs.qsutils.listener;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteStreams;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.qs.qsutils.Qsutils;

import java.util.HashSet;
import java.util.Set;

public class VelocityMessageListener implements PluginMessageListener {

    private final Qsutils plugin;

    // evita doble ejecución
    private final Set<String> restartingServers = new HashSet<>();

    public VelocityMessageListener(Qsutils plugin) {
        this.plugin = plugin;
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {

        if (!channel.equals("qsutils:main")) return;

        ByteArrayDataInput in = ByteStreams.newDataInput(message);

        String action = in.readUTF();

        if (action.equalsIgnoreCase("restart")) {

            String serverName = in.readUTF();

            plugin.getLogger().info("Restart recibido desde Velocity: " + serverName);

            // evita doble ejecución
            if (restartingServers.contains(serverName)) return;
            restartingServers.add(serverName);

            // 🔥 AQUÍ es donde haces el restart REAL del Paper server
            Bukkit.getScheduler().runTask(plugin, () -> {

                plugin.getLogger().info("Reiniciando servidor: " + serverName);

                // mejor que stop directo: puedes usar restart si tienes script
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "restart");

            });
        }
    }
}