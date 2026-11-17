package org.qs.qsutils.action;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public class SoundAction {

    public static void execute(
            ActionContext context,
            String data
    ) {

        try {

            String[] split = data.split(";");

            Sound sound =
                    Sound.valueOf(
                            split[0].toUpperCase()
                    );

            float volume =
                    split.length > 1
                            ? Float.parseFloat(split[1])
                            : 1F;

            float pitch =
                    split.length > 2
                            ? Float.parseFloat(split[2])
                            : 1F;

            // =====================================================
            // PLAYER CONTEXT
            // =====================================================

            if (context.getPlayer() != null) {

                Player player = context.getPlayer();

                player.playSound(
                        player.getLocation(),
                        sound,
                        volume,
                        pitch
                );

                return;
            }

            // =====================================================
            // GLOBAL
            // =====================================================

            for (Player player : Bukkit.getOnlinePlayers()) {

                player.playSound(
                        player.getLocation(),
                        sound,
                        volume,
                        pitch
                );
            }

        } catch (Exception e) {

            e.printStackTrace();
        }
    }
}