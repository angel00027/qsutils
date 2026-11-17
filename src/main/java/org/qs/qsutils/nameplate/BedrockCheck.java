package org.qs.qsutils.nameplate;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Detecta jugadores de Bedrock (Floodgate) sin depender de él al cargar la clase. */
public final class BedrockCheck {

    private BedrockCheck() {
    }

    /**
     * true si el plugin Scaffolding está activo: convierte las fuentes del pack de Java (también
     * qsutils:np) a glifos de Bedrock, así que a Bedrock se le pueden mandar los iconos tal cual.
     */
    public static boolean glyphs() {
        return Bukkit.getPluginManager().isPluginEnabled("Scaffolding");
    }

    /**
     * Icono de la fuente qsutils:np para un jugador Bedrock, en MiniMessage, o "" si Bedrock no lo tiene.
     * QSTexturs lleva los glifos de qsutils:np al .mcpack (a veces con otro carácter, ver su BedrockFonts).
     */
    public static String bedrockIcon(String glyph) {
        if (glyph == null || !Bukkit.getPluginManager().isPluginEnabled("QSTexturs")) return "";
        try {
            Object r = Class.forName("org.qs.qSTexturs.api.BedrockFonts")
                    .getMethod("toBedrock", String.class, String.class).invoke(null, "qsutils:np", glyph);
            return r == null ? "" : "<white>" + r + "</white>";
        } catch (Throwable t) {
            return "";
        }
    }

    /**
     * Texto para un jugador Bedrock con los iconos anchos de QSTexturs (rangos, etiquetas) partidos en varios
     * caracteres: Bedrock encoge un glifo más ancho que alto hasta que cabe en su celda cuadrada.
     */
    public static String wideIcons(String text) {
        if (text == null || text.isEmpty() || !Bukkit.getPluginManager().isPluginEnabled("QSTexturs")) return text;
        try {
            Object r = Class.forName("org.qs.qSTexturs.api.BedrockFonts")
                    .getMethod("forBedrock", String.class).invoke(null, text);
            return r == null ? text : (String) r;
        } catch (Throwable t) {
            return text;
        }
    }

    public static boolean isBedrock(Player p) {
        if (!Bukkit.getPluginManager().isPluginEnabled("floodgate")) return false;
        try {
            Class<?> api = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            return (boolean) api.getMethod("isFloodgatePlayer", UUID.class).invoke(inst, p.getUniqueId());
        } catch (Throwable t) {
            return false;
        }
    }
}
