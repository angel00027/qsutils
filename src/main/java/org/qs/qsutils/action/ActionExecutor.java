package org.qs.qsutils.action;

import java.util.List;

public class ActionExecutor {

    public static void execute(
            ActionContext context,
            List<String> actions
    ) {

        if (actions == null || actions.isEmpty()) {
            return;
        }

        for (String action : actions) {

            if (action == null || action.isEmpty()) {
                continue;
            }

            executeSingle(context, action);
        }
    }

    private static void executeSingle(
            ActionContext context,
            String action
    ) {

        if (!action.startsWith("[")) {
            return;
        }

        int end = action.indexOf("]");

        if (end == -1) {
            return;
        }

        String type = action.substring(1, end).toUpperCase();
        String data = action.substring(end + 1).trim();

        // =====================================================
        // PLACEHOLDERS
        // =====================================================

        data = context.parsePlaceholders(data);

        switch (type) {

            case "MESSAGE" ->
                    MessageAction.execute(context, data);

            case "BROADCAST" ->
                    BroadcastAction.execute(context, data);

            case "COMMAND" ->
                    CommandAction.execute(context, data);

            case "CONSOLE" ->
                    ConsoleAction.execute(context, data);

            case "TITLE" ->
                    TitleAction.execute(context, data);

            case "ACTIONBAR" ->
                    ActionBarAction.execute(context, data);

            case "SOUND" ->
                    SoundAction.execute(context, data);

            case "DISCORD" ->
                    DiscordAction.execute(context, data);

            case "VELOCITY" ->
                    RestartAction.execute(context, data);

            case "BOSSBAR" ->
                    BossBarAction.execute(context, data);
        }
    }
}