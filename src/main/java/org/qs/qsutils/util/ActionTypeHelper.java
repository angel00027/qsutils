package org.qs.qsutils.util;

import org.bukkit.entity.Player;

import java.util.List;

public final class ActionTypeHelper {

    public static final List<String> TYPES = List.of(
            "MESSAGE", "BROADCAST", "CONSOLE", "COMMAND", "TITLE",
            "ACTIONBAR", "SOUND", "DISCORD", "VELOCITY", "BOSSBAR"
    );

    private ActionTypeHelper() {
    }

    public static String resolve(String input) {
        if (input == null) return null;
        String t = input.trim().toUpperCase();
        try {
            int idx = Integer.parseInt(t);
            if (idx >= 1 && idx <= TYPES.size()) return TYPES.get(idx - 1);
            return null;
        } catch (NumberFormatException ignored) {
        }
        for (String type : TYPES) {
            if (type.equalsIgnoreCase(t)) return type;
        }
        return null;
    }

    public static String format(String type, String content) {
        return "[" + type + "] " + (content == null ? "" : content.trim());
    }

    public static String contentHint(String type) {
        switch (type) {
            case "TITLE":
                return "<titulo>;<subtitulo>  §7Ej: &bBienvenido;&7Gracias por jugar";
            case "ACTIONBAR":
                return "<texto>  §7Ej: &aMega promo activa";
            case "SOUND":
                return "<sonido>;<volumen>;<pitch>  §7Ej: ENTITY_PLAYER_LEVELUP;1;1";
            case "BOSSBAR":
                return "<titulo>;<color>;<overlay>;<segundos>  §7Ej: &cEvento;RED;PROGRESS;30";
            case "DISCORD":
                return "<mensaje>  §7Ej: &aRonda ganada por <player>";
            case "COMMAND":
                return "/<comando>  §7Ej: /spawn";
            case "CONSOLE":
                return "<comando>  §7Ej: give <player> diamond 1";
            case "MESSAGE":
                return "<mensaje>  §7Ej: &aHas obtenido tu recompensa";
            case "BROADCAST":
                return "<mensaje>  §7Ej: &b[!] &f<player> gano un premio";
            case "VELOCITY":
                return "<mensaje opcional>  §7Se reinicia el servidor";
            default:
                return "<contenido>";
        }
    }

    public static void sendMenu(Player player) {
        player.sendMessage("");
        player.sendMessage("§6§lASISTENTE DE ACCIONES");
        player.sendMessage("§7Selecciona el tipo escribiendo el §fnumero§7 o el §fnombre§7:");
        player.sendMessage("");
        player.sendMessage("  §71. §bMESSAGE §7- Mensaje directo al jugador");
        player.sendMessage("  §72. §bBROADCAST §7- Mensaje global a todos");
        player.sendMessage("  §73. §bCONSOLE §7- Ejecuta un comando por consola");
        player.sendMessage("  §74. §bCOMMAND §7- Ejecuta un comando como jugador");
        player.sendMessage("  §75. §bTITLE §7- Titulo en pantalla");
        player.sendMessage("  §76. §bACTIONBAR §7- Mensaje en la actionbar");
        player.sendMessage("  §77. §bSOUND §7- Reproduce un sonido");
        player.sendMessage("  §78. §bDISCORD §7- Enviar mensaje a Discord (webhook)");
        player.sendMessage("  §79. §bVELOCITY §7- Reiniciar el servidor");
        player.sendMessage("  §710. §bBOSSBAR §7- Barra de boss con temporizador");
        player.sendMessage("");
        player.sendMessage("§7Ej: escribe §f5 §7o §fTITLE §7para titulo.");
        player.sendMessage("§7Escribe §ccancel §7para cancelar.");
    }
}