package org.qs.qsutils.streamer.reward;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.action.ActionContext;
import org.qs.qsutils.action.ActionExecutor;

import java.util.List;

public class StreamerRewardManager {

    private final Qsutils plugin;

    public StreamerRewardManager(Qsutils plugin) {
        this.plugin = plugin;
    }

    public void checkRewards(Player voter, String owner) {

        int votes = plugin.getStreamerManager()
                .getTotalVotes(owner);

        ConfigurationSection section =
                plugin.getConfig()
                        .getConfigurationSection("streamer-rewards");

        if (section == null) {
            return;
        }

        // =====================================================
        // STREAMER PLAYER
        // =====================================================

        Player streamer =
                Bukkit.getPlayerExact(owner);

        for (String key : section.getKeys(false)) {

            int requiredVotes;

            try {

                requiredVotes =
                        Integer.parseInt(key);

            } catch (Exception e) {
                continue;
            }

            if (votes != requiredVotes) {
                continue;
            }

            List<String> actions =
                    section.getStringList(key);

            // =====================================================
            // CONTEXT
            // =====================================================

            ActionContext context =
                    new ActionContext(
                            plugin,
                            streamer, // receptor principal
                            streamer
                    );

            // =====================================================
            // CUSTOM PLACEHOLDERS
            // =====================================================

            context.addPlaceholder(
                    "%owner%",
                    owner
            );

            context.addPlaceholder(
                    "%votes%",
                    String.valueOf(votes)
            );

            context.addPlaceholder(
                    "%voter%",
                    voter.getName()
            );

            // =====================================================
            // EXECUTE
            // =====================================================

            ActionExecutor.execute(
                    context,
                    actions
            );
        }
    }
}