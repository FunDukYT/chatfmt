package ru.funduk.chatformatter;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Преобразование человекочитаемых названий цветов/стилей в '&'-коды.
 * Примеры: "red" -> "&c", "dark_red bold" -> "&4&l", "green + underline" -> "&a&n".
 */
public final class ColorNames {

    private static final Map<String, String> NAMES = new LinkedHashMap<>();
    private static final Pattern TOKEN = Pattern.compile(
            "(?i)^(?:&(?:#[0-9a-f]{6}|[0-9a-fk-or])|#[0-9a-f]{6}|<#[0-9a-f]{6}>)+$"
    );
    private static final Pattern SPLIT = Pattern.compile("[\\s+,]+");

    static {
        NAMES.put("black", "&0");
        NAMES.put("dark_blue", "&1");
        NAMES.put("navy", "&1");
        NAMES.put("dark_green", "&2");
        NAMES.put("dark_aqua", "&3");
        NAMES.put("dark_teal", "&3");
        NAMES.put("dark_red", "&4");
        NAMES.put("dark_purple", "&5");
        NAMES.put("gold", "&6");
        NAMES.put("orange", "&6");
        NAMES.put("gray", "&7");
        NAMES.put("grey", "&7");
        NAMES.put("dark_gray", "&8");
        NAMES.put("dark_grey", "&8");
        NAMES.put("blue", "&9");
        NAMES.put("green", "&a");
        NAMES.put("aqua", "&b");
        NAMES.put("cyan", "&b");
        NAMES.put("red", "&c");
        NAMES.put("light_purple", "&d");
        NAMES.put("purple", "&d");
        NAMES.put("magenta", "&d");
        NAMES.put("yellow", "&e");
        NAMES.put("white", "&f");

        NAMES.put("obfuscated", "&k");
        NAMES.put("magic", "&k");
        NAMES.put("bold", "&l");
        NAMES.put("strikethrough", "&m");
        NAMES.put("strike", "&m");
        NAMES.put("underline", "&n");
        NAMES.put("underlined", "&n");
        NAMES.put("italic", "&o");
        NAMES.put("reset", "&r");
    }

    private ColorNames() {
    }

    /**
     * @return строка '&'-кодов или null, если среди токенов есть неизвестное значение
     */
    public static String parse(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String token : SPLIT.split(input.trim())) {
            if (token.isEmpty()) {
                continue;
            }
            String normalized = token.toLowerCase(Locale.ROOT).replace('-', '_');
            String code = NAMES.get(normalized);
            if (code == null && TOKEN.matcher(token).matches()) {
                code = token;
            }
            if (code == null) {
                return null;
            }
            out.append(code);
        }
        return out.length() == 0 ? null : out.toString();
    }

    public static String allNames() {
        return String.join(", ", NAMES.keySet());
    }
}
