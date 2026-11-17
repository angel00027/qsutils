package org.qs.qsutils.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.qs.qsutils.Qsutils;
import org.qs.qsutils.codes.EventCodeData;
import org.qs.qsutils.codes.EventCodeManager;
import org.qs.qsutils.shop.ShopGUI;
import org.qs.qsutils.util.MessageManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class CodeCommand implements CommandExecutor {

    private final EventCodeManager manager;
    private final MessageManager messages;
    private final Random random = new Random();
    private final ShopGUI shopGUI;

    public CodeCommand(Qsutils plugin) {
        this.manager = plugin.getEventCodeManager();
        this.messages = plugin.getMessageManager();
        this.shopGUI = new ShopGUI(plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        // =====================================================
        // NO ARGUMENTS
        // =====================================================
        if (args.length == 0) {

            sender.sendMessage(messages.getComponent("code.header"));

            if (sender.hasPermission("qsutils.code.admin")) {
                sender.sendMessage(messages.getComponent("code.help_generate"));
                sender.sendMessage(messages.getComponent("code.help_generateall"));
            }

            if (sender.hasPermission("qsutils.code.use")) {
                sender.sendMessage(messages.getComponent("code.help_use"));
            }

            if (sender.hasPermission("qsutils.code.shop")) {
                sender.sendMessage(messages.getComponent("code.help_shop"));
            }

            if (sender.hasPermission("qsutils.code.list")) {
                sender.sendMessage(messages.getComponent("code.help_list"));
            }

            sender.sendMessage(messages.getComponent("code.footer"));

            return true;
        }

        if (args[0].equalsIgnoreCase("generate")) {

            if (!sender.hasPermission("qsutils.code.admin")) {
                sender.sendMessage(messages.getComponent("code.no_permission"));
                return true;
            }

            if (args.length < 3) {
                sender.sendMessage(messages.getComponent("code.usage_generate"));
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);

            if (target == null) {
                sender.sendMessage(messages.getComponent("code.player_not_found"));
                return true;
            }

            String eventName = args[2];

            int amount = 1;
            if (args.length >= 4) {
                try {
                    amount = Integer.parseInt(args[3]);
                } catch (Exception ignored) {}
            }

            List<EventCodeData> events = manager.getEvents().stream().toList();

            if (events.isEmpty()) {
                sender.sendMessage(messages.getComponent("code.no_events"));
                return true;
            }

            for (int i = 0; i < amount; i++) {

                String eventToUse = resolveEvent(eventName, events);

                if (eventToUse == null) {
                    sender.sendMessage(messages.getComponent("code.event_not_found"));
                    return true;
                }

                EventCodeData eventCheck = manager.getEvent(eventToUse);
                if (eventCheck == null || !eventCheck.isEnabled()) {
                    sender.sendMessage("§cEl evento §f" + eventToUse + " §cesta deshabilitado y no puede generar codigos.");
                    return true;
                }

                String code = manager.generateCode(eventToUse, target.getName());

                if (code == null) {
                    sender.sendMessage(messages.getComponent("code.event_not_found"));
                    return true;
                }

                sender.sendMessage(
                        messages.getComponent(
                                "code.generated",
                                "%code%", code,
                                "%event%", eventToUse,
                                "%player%", target.getName()
                        )
                );
            }

            target.sendMessage(messages.getComponent("code.received"));
            return true;
        }

        // =====================================================
        // SHOP
        // =====================================================
        if (args[0].equalsIgnoreCase("shop")) {

            if (!sender.hasPermission("qsutils.code.shop")) {
                sender.sendMessage(messages.getComponent("code.no_permission"));
                return true;
            }

            if (!(sender instanceof Player player)) {
                sender.sendMessage(messages.getComponent("code.only_players"));
                return true;
            }

            shopGUI.open(player);
            return true;
        }


        // GENERATEALL (CORREGIDO CON FILTRO ESTRICTO)
        // =====================================================
        if (args[0].equalsIgnoreCase("generateall")) {

            if (!sender.hasPermission("qsutils.code.admin")) {
                sender.sendMessage(messages.getComponent("code.no_permission"));
                return true;
            }

            if (args.length < 3) {
                sender.sendMessage(messages.getComponent("code.usage_generateall"));
                return true;
            }

            String eventName = args[1];
            int amount = 1;

            if (args.length >= 3) {
                try {
                    amount = Integer.parseInt(args[2]);
                } catch (Exception ignored) {}
            }

            // ─── VALIDACIÓN ESTRICTA PARA INCLUDE-IN-ALL ───
            if (!eventName.equalsIgnoreCase("all")) {
                EventCodeData checkEvent = manager.getEvent(eventName);
                if (checkEvent == null) {
                    sender.sendMessage(messages.getComponent("code.event_not_found"));
                    return true;
                }

                // Bloquea el comando si el administrador intenta generar masivamente un evento marcado como 'false'
                if (!checkEvent.isIncludeInAll()) {
                    sender.sendMessage("§c[!] Este evento tiene deshabilitada la generación masiva (include-in-all: false).");
                    return true;
                }

                // Bloquea el comando si el evento esta deshabilitado
                if (!checkEvent.isEnabled()) {
                    sender.sendMessage("§c[!] Este evento esta DESHABILITADO y no puede generar codigos masivamente.");
                    return true;
                }
            }

            if (Bukkit.getOnlinePlayers().isEmpty()) {
                sender.sendMessage(messages.getComponent("code.no_players_online"));
                return true;
            }

            for (Player target : Bukkit.getOnlinePlayers()) {

                for (int i = 0; i < amount; i++) {

                    String eventToUse;

                    if (eventName.equalsIgnoreCase("all")) {

                        List<EventCodeData> events = new ArrayList<>(manager.getEvents());

                        if (events.isEmpty()) {
                            sender.sendMessage(messages.getComponent("code.no_events"));
                            return true;
                        }

                        // resolveEvent ya se encarga de aplicar la probabilidad usando 'weight' y descartar 'include-in-all: false'
                        eventToUse = resolveEvent("all", events);

                        if (eventToUse == null) {
                            sender.sendMessage(messages.getComponent("code.no_events"));
                            return true;
                        }

                    } else {
                        eventToUse = eventName;
                    }

                    String code = manager.generateCode(eventToUse, target.getName());

                    if (code == null) continue;

                    target.sendMessage(
                            messages.getComponent(
                                    "code.global_received",
                                    "%code%", code
                            )
                    );
                }
            }

            sender.sendMessage(messages.getComponent("code.generated_all"));
            return true;
        }



        // REMOVE (all / all + evento / jugador / jugador + código)
        // =====================================================
        if (args[0].equalsIgnoreCase("remove")) {

            if (!sender.hasPermission("qsutils.code.admin")) {
                sender.sendMessage(messages.getComponent("code.no_permission"));
                return true;
            }

            // Validación mínima de uso
            if (args.length < 2) {
                sender.sendMessage("§cParámetros insuficientes. Modos de uso:");
                sender.sendMessage("§7- §e/code remove all §8[Borra todo el servidor]");
                sender.sendMessage("§7- §e/code remove all <evento> §8[Borra un evento para todos]");
                sender.sendMessage("§7- §e/code remove <jugador> §8[Borra todo lo de un jugador]");
                sender.sendMessage("§7- §e/code remove <jugador> <código> §8[Borra código específico]");
                return true;
            }

            // MODO: /code remove all ...
            if (args[1].equalsIgnoreCase("all")) {

                // Si especificó un evento: /code remove all twitch_sub
                if (args.length >= 3) {
                    String eventTarget = args[2];

                    // Verificamos si el evento realmente existe en el manager
                    EventCodeData eventData = manager.getEvent(eventTarget);
                    if (eventData == null) {
                        sender.sendMessage("§cEl evento '" + eventTarget + "' no existe.");
                        return true;
                    }

                    // Limpiamos los códigos de ese evento en la memoria RAM
                    eventData.getCodes().clear();

                    // Llamamos a un nuevo método en tu manager para borrar este evento de la DB
                    // (Debes crear este método en tu EventCodeManager o adaptar el tuyo)
                    manager.adminRemoveCodesByEvent(eventTarget);

                    sender.sendMessage("§a[!] Se han eliminado todos los códigos del evento §e" + eventTarget + " §apara todo el servidor.");
                    return true;
                }

                // Si solo puso /code remove all (Wipe total)
                manager.adminRemoveAllServerCodes();
                sender.sendMessage("§a[WIPE] Se han eliminado absolutamente todos los códigos del servidor.");
                return true;
            }

            // MODO: /code remove <jugador> <código> (Si tiene 3 argumentos o más)
            if (args.length >= 3) {
                String targetName = args[1];
                String codeToRemove = args[2].toUpperCase();

                boolean removed = manager.adminRemoveSpecificCode(targetName, codeToRemove);

                if (!removed) {
                    sender.sendMessage("§cEl código no existe o no pertenece a ese jugador.");
                    return true;
                }

                sender.sendMessage("§aEl código §f" + codeToRemove + " §ade §e" + targetName + " §aha sido eliminado.");
                return true;
            }

            // MODO: /code remove <jugador> (Si solo tiene 2 argumentos y no fue "all")
            String targetName = args[1];
            manager.adminRemoveAllPlayerCodes(targetName);
            sender.sendMessage("§aSe han eliminado todos los códigos pertenecientes al jugador §e" + targetName + "§a.");
            return true;
        }

        // =====================================================
        // LIST (CORREGIDO PARA CÓDIGOS REUSABLES)
        // =====================================================
        if (args[0].equalsIgnoreCase("list")) {

            if (!sender.hasPermission("qsutils.code.list")) {
                sender.sendMessage(messages.getComponent("code.no_permission"));
                return true;
            }

            if (!(sender instanceof Player player)) {
                sender.sendMessage(messages.getComponent("code.only_players"));
                return true;
            }

            String playerName = player.getName().toLowerCase();
            List<String> codes = manager.getPlayerCodes(playerName);

            if (codes == null || codes.isEmpty()) {
                player.sendMessage(messages.getComponent("code.no_codes"));
                return true;
            }

            player.sendMessage(messages.getComponent("code.list_header"));

            for (String code : codes) {
                EventCodeData event = manager.getEventByCode(code);

                if (event == null) {
                    player.sendMessage("§7- §f" + code + " §8| §cEvento desconocido");
                    continue;
                }

                // =====================================================
                // NORMAL CODES (PRIVADOS)
                // =====================================================
                if (!event.isReusable()) {
                    if (codes.contains(code)) {
                        player.sendMessage("§7- §f" + code + " §8| §eEvento: §f" + event.getEventName());
                    }
                    continue;
                }

                // =====================================================
                // REUSABLE CODES (CON FILTRO DE USO PERSONAL)
                // =====================================================
                // 1. Verificar si este jugador en específico ya reclamó este código global
                if (manager.hasUsedReusableCode(playerName, code)) {
                    player.sendMessage("§7- §f" + code + " §8| §eEvento: §f" + event.getEventName() + " §8| §7RECLAMADO");
                    continue; // Pasa al siguiente código sin mostrar datos globales
                }

                // 2. Si no lo ha reclamado, se calcula el estado global real del servidor
                String status;
                if (manager.isCodeDisabled(code)) {
                    status = "§cDESHABILITADO";
                } else {
                    boolean available = manager.isCodeAvailable(code);
                    status = available ? "§aDISPONIBLE" : "§cAGOTADO";
                }
                int remaining = manager.getRemainingUses(code);
                String usesText = (remaining < 0) ? "∞" : String.valueOf(remaining);

                player.sendMessage("§7- §f" + code + " §8| §eEvento: §f" + event.getEventName() + " §8| " + status + " §8| §bUsos restantes: §f" + usesText);
            }
            return true;
        }
        // =====================================================
        // USE
        // =====================================================
        if (args[0].equalsIgnoreCase("use")) {



            if (!sender.hasPermission("qsutils.code.use")) {
                sender.sendMessage(messages.getComponent("code.no_permission"));
                return true;
            }

            if (!(sender instanceof Player player)) {
                sender.sendMessage(messages.getComponent("code.only_players"));
                return true;
            }

            if (args.length < 2) {
                player.sendMessage(messages.getComponent("code.usage_use"));
                return true;
            }

            String code = args[1].toUpperCase();

            boolean success = manager.redeemCode(player, code);

            if (!success) {
                player.sendMessage(messages.getComponent("code.invalid"));
                return true;
            }

            player.sendMessage(messages.getComponent("code.success"));
            return true;
        }







        sender.sendMessage(messages.getComponent("code.unknown"));
        return true;
    }

    private String resolveEvent(String eventName, List<EventCodeData> events) {

        // =========================
        // EVENTO NORMAL
        // =========================
        if (!eventName.equalsIgnoreCase("all")) {
            return eventName;
        }

        // =========================
        // SOLO EVENTOS PERMITIDOS
        // =========================
        List<EventCodeData> allowed = events.stream()
                .filter(EventCodeData::isIncludeInAll)
                .filter(EventCodeData::isEnabled)
                .toList();

        if (allowed.isEmpty()) {
            return null;
        }

        // =========================
        // TOTAL WEIGHT
        // =========================
        int totalWeight = 0;

        for (EventCodeData event : allowed) {
            totalWeight += Math.max(1, event.getWeight());
        }

        // =========================
        // RANDOM WEIGHT
        // =========================
        int randomValue = random.nextInt(totalWeight);

        int currentWeight = 0;

        for (EventCodeData event : allowed) {

            currentWeight += Math.max(1, event.getWeight());

            if (randomValue < currentWeight) {
                return event.getEventName();
            }
        }

        return allowed.getFirst().getEventName();
    }
}