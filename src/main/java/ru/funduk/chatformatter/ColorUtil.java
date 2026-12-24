package ru.funduk.chatformatter;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Перевод цветовых кодов '&' и HEX ('&#RRGGBB', '#RRGGBB', '<#RRGGBB>') вlegacy-коды Minecraft (§).
 * Работает на Bukkit/Spigot/Mohist без зависимости от Adventure/MiniMessage.
 */
public final class ColorUtil {

    private static final char ALT = '&';
    private static final String ESCAPE_SENTINEL = "\u0001";

    private static final Pattern HEX = Pattern.compile("(?i)(?:&#|#|<#)([0-9a-f]{6})>?");
    private static final Pattern LEGACY = Pattern.compile("(?i)&([0-9a-fk-or])");
    private static final Pattern ANY_COLOR = Pattern.compile(
            "(?i)§x(?:§[0-9a-f]){6}|§[0-9a-fk-or]|&(?:#[0-9a-f]{6}|[0-9a-fk-or])"
    );

    private ColorUtil() {
    }

    public static String translate(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String result = input.replace("&&", ESCAPE_SENTINEL);
        result = HEX.matcher(result).replaceAll(m -> toHexCodes(m.group(1)));
        result = LEGACY.matcher(result).replaceAll(m -> "§" + m.group(1).toLowerCase(Locale.ROOT));
        return result.replace(ESCAPE_SENTINEL, "&");
    }

    public static boolean hasColorCodes(String input) {
        return input != null && ANY_COLOR.matcher(input).find();
    }

    public static String strip(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        return ANY_COLOR.matcher(input).replaceAll("");
    }

    private static String toHexCodes(String hex) {
        StringBuilder sb = new StringBuilder(12);
        for (char c : hex.toLowerCase(Locale.ROOT).toCharArray()) {
            sb.append('§').append(c);
        }
        return "§x" + sb;
    }
}
