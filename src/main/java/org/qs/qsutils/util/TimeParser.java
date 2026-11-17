package org.qs.qsutils.util;


public class TimeParser {

    public static long parse(String input) {

        if (input == null) return 0;

        input = input.toLowerCase().trim();

        if (input.endsWith("ms")) {
            return Long.parseLong(input.replace("ms", ""));
        }

        if (input.endsWith("s")) {
            return Long.parseLong(input.replace("s", "")) * 1000;
        }

        if (input.endsWith("m")) {
            return Long.parseLong(input.replace("m", "")) * 60_000;
        }

        if (input.endsWith("h")) {
            return Long.parseLong(input.replace("h", "")) * 3_600_000;
        }

        return Long.parseLong(input);
    }


    public static int parseToTicks(String input) {
        long millis = parse(input); // Utiliza tu lógica actual que ya funciona
        if (millis <= 0) return 100; // 5 segundos por defecto si hay un error

        // Convertir milisegundos a ticks de Minecraft (1 tick = 50ms)
        return (int) (millis / 50);
    }

    public static String format(long ms) {

        if (ms % 3600000 == 0) {
            return (ms / 3600000) + "h";
        }

        if (ms % 60000 == 0) {
            return (ms / 60000) + "m";
        }

        if (ms % 1000 == 0) {
            return (ms / 1000) + "s";
        }

        return ms + "ms";
    }
}
