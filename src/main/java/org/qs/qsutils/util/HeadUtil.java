package org.qs.qsutils.util;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

import java.net.URL;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;

public class HeadUtil {

    private static final Pattern HEX_PATTERN = Pattern.compile("#[a-fA-F0-9]{6}");

    public static ItemStack customHead(String displayName, String textureInput, Player viewer) {

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta baseMeta = head.getItemMeta();
        if (!(baseMeta instanceof SkullMeta meta)) return head;

        // =========================
        // NAME FIX
        // =========================
        if (displayName != null) {
            meta.displayName(ColorUtil2.parse(displayName));
        }

        // =========================
        // TEXTURE
        // =========================
        if (textureInput != null && !textureInput.isEmpty()) {

            String parsedTexture = textureInput;

            if (isUrl(parsedTexture)) {
                try {
                    applyUrlTexture(meta, parsedTexture);
                } catch (Exception ignored) {}

            } else if (isBase64(parsedTexture)) {
                try {
                    applyBase64Texture(meta, parsedTexture);
                } catch (Exception ignored) {}

            } else {
                applyPlayerNameTexture(meta, parsedTexture, viewer);
            }
        }

        head.setItemMeta(meta);
        return head;
    }

    // =====================================================
    // URL SKIN
    // =====================================================
    private static void applyUrlTexture(SkullMeta meta, String url) throws Exception {
        PlayerProfile profile = Bukkit.createPlayerProfile(UUID.randomUUID());
        profile.getTextures().setSkin(new URL(url));
        meta.setOwnerProfile(profile);
    }

    // =====================================================
    // BASE64 SKIN
    // =====================================================
    private static void applyBase64Texture(SkullMeta meta, String base64) throws Exception {
        String url = extractTextureUrl(base64);
        applyUrlTexture(meta, url);
    }

    // =====================================================
    // PLAYER NAME SKIN (SYNC FIX)
    // =====================================================
    public static void applyPlayerNameTexture(SkullMeta meta, String playerName, Player viewer) {

        if (viewer != null && playerName.equalsIgnoreCase(viewer.getName())) {
            meta.setOwningPlayer(viewer);
            return;
        }

        Player online = Bukkit.getPlayerExact(playerName);
        if (online != null) {
            meta.setOwningPlayer(online);
            return;
        }

        // FIX: NO ASYNC BUCLE ROTO
        try {
            PlayerProfile profile = Bukkit.createPlayerProfile(playerName);
            profile.update().join(); // BLOCK SAFE (Bukkit-safe en main thread)
            meta.setOwnerProfile(profile);
        } catch (Exception ignored) {}
    }

    // =====================================================
    // UTIL
    // =====================================================
    private static boolean isUrl(String s) {
        return s.startsWith("http://") || s.startsWith("https://");
    }

    private static boolean isBase64(String input) {
        try {
            Base64.getDecoder().decode(input);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String extractTextureUrl(String input) {
        try {
            String decoded = new String(Base64.getDecoder().decode(input));
            int start = decoded.indexOf("http");
            int end = decoded.indexOf("\"", start);

            if (start == -1 || end == -1)
                throw new IllegalArgumentException("Invalid Base64");

            return decoded.substring(start, end);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid texture");
        }
    }
}