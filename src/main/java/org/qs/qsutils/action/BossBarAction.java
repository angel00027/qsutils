package org.qs.qsutils.action;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.qs.qsutils.util.ColorUtil2;

import java.util.HashMap;
import java.util.Map;

public class BossBarAction {

    private static final Map<Player, BukkitRunnable> activeTasks = new HashMap<>();
    private static final Map<Player, BossBar> activeBars = new HashMap<>();

    public static void execute(ActionContext context, String data) {

        String[] split = data.split(";");

        String message =
                split.length > 0 ? split[0] : "";

        BossBar.Color color =
                split.length > 1
                        ? BossBar.Color.valueOf(split[1].toUpperCase())
                        : BossBar.Color.WHITE;

        BossBar.Overlay overlay =
                split.length > 2
                        ? BossBar.Overlay.valueOf(split[2].toUpperCase())
                        : BossBar.Overlay.PROGRESS;

        int duration =
                split.length > 3
                        ? Integer.parseInt(split[3])
                        : 60;

        // =====================================================
        // PLAYER MODE
        // =====================================================

        if (context.getPlayer() != null && context.getTarget() == null) {

            runBar(
                    context,
                    context.getPlayer(),
                    message,
                    color,
                    overlay,
                    duration
            );

            return;
        }

        // =====================================================
        // GLOBAL MODE
        // =====================================================

        for (Player target : Bukkit.getOnlinePlayers()) {

            ActionContext targetContext =
                    new ActionContext(
                            context.getPlugin(),
                            null,
                            target
                    );

            runBar(
                    targetContext,
                    target,
                    message,
                    color,
                    overlay,
                    duration
            );
        }
    }

    private static void runBar(
            ActionContext context,
            Player player,
            String message,
            BossBar.Color color,
            BossBar.Overlay overlay,
            int duration
    ) {

        stop(player);

        BossBar bossBar = BossBar.bossBar(
                ColorUtil2.parse(""),
                1.0f,
                color,
                overlay
        );

        player.showBossBar(bossBar);

        activeBars.put(player, bossBar);

        BukkitRunnable task = new BukkitRunnable() {

            int elapsed = 0;

            @Override
            public void run() {

                // =================================================
                // PLAYER OFFLINE
                // =================================================

                if (!player.isOnline()) {

                    stop(player);
                    cancel();

                    return;
                }

                // =================================================
                // END
                // =================================================

                if (elapsed >= duration) {

                    stop(player);
                    cancel();

                    return;
                }

                // =================================================
                // UPDATE TEXT
                // =================================================

                String parsed =
                        context.parsePlaceholders(message);

                bossBar.name(ColorUtil2.parse(parsed));

                // =================================================
                // UPDATE PROGRESS
                // =================================================

                float progress =
                        1F - (elapsed / (float) duration);

                progress = Math.max(0F, Math.min(1F, progress));

                bossBar.progress(progress);

                elapsed++;
            }

        };

        task.runTaskTimer(context.getPlugin(), 0L, 20L);

        activeTasks.put(player, task);
    }

    public static void stop(Player player) {

        BukkitRunnable task = activeTasks.remove(player);

        if (task != null) {
            task.cancel();
        }

        BossBar bossBar = activeBars.remove(player);

        if (bossBar != null) {
            player.hideBossBar(bossBar);
        }
    }

    public static void stopAll() {

        for (Player player : new java.util.HashSet<>(activeBars.keySet())) {
            stop(player);
        }
    }
}