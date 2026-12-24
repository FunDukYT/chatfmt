package ru.funduk.chatformatter;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Собирает итоговую строку чата / входа / выхода из шаблона конфига,
 * данных LuckPerms и плейсхолдеров.
 */
public final class Formatter {

    private final ConfigManager config;
    private final LuckPermsHook luckPerms;
    private final PlayerDataManager playerData;
    private final boolean placeholderApiEnabled;

    public Formatter(ConfigManager config, LuckPermsHook luckPerms, PlayerDataManager playerData,
                     boolean placeholderApiEnabled) {
        this.config = config;
        this.luckPerms = luckPerms;
        this.playerData = playerData;
        this.placeholderApiEnabled = placeholderApiEnabled;
    }

    public String formatChat(Player player, String rawMessage) {
        String messageColor = resolveMessageColor(player);
        String message = processMessage(rawMessage, messageColor);
        return build(player, config.getString("format.chat"), message);
    }

    public String formatJoin(Player player) {
        return build(player, config.getString("join-quit.join"), "");
    }

    public String formatQuit(Player player) {
        return build(player, config.getString("join-quit.quit"), "");
    }

    private String build(Player player, String template, String processedMessage) {
        if (template == null || template.isEmpty()) {
            return processedMessage;
        }

        String group = luckPerms.getPrimaryGroup(player);
        Map<String, String> meta = luckPerms.getMeta(player);

        String prefix = override(group, "prefix");
        if (prefix == null) {
            prefix = luckPerms.getPrefix(player);
        }

        String suffix = override(group, "suffix");
        if (suffix == null) {
            suffix = luckPerms.getSuffix(player);
        }

        String nameColor = firstNonEmpty(
                playerData.getColor(player.getUniqueId(), PlayerDataManager.NAME_COLOR),
                override(group, "name-color"),
                meta.get("name-color"),
                config.getString("format.default-name-color")
        );

        String displayBase = firstNonEmpty(
                override(group, "display-name"),
                meta.get("display-name"),
                safeDisplayName(player)
        );
        String coloredName = ColorUtil.hasColorCodes(displayBase)
                ? displayBase
                : nameColor + displayBase;

        String groupDisplay = firstNonEmpty(
                override(group, "display-name"),
                luckPerms.getGroupMeta(group, "display-name"),
                capitalize(group)
        );

        String result = template;
        Map<String, String> replacements = new LinkedHashMap<>();
        replacements.put("prefix", prefix);
        replacements.put("suffix", suffix);
        replacements.put("group", group);
        replacements.put("group_display", groupDisplay);
        replacements.put("name", nameColor + player.getName());
        replacements.put("display_name", coloredName);
        replacements.put("player", player.getName());
        replacements.put("world", player.getWorld().getName());

        for (Map.Entry<String, String> entry : replacements.entrySet()) {
            result = result.replace("%" + entry.getKey() + "%", entry.getValue());
        }

        // Пользовательские meta LuckPerms: %lp_meta_<ключ>%
        for (Map.Entry<String, String> entry : meta.entrySet()) {
            if (entry.getValue() != null) {
                result = result.replace("%lp_meta_" + entry.getKey() + "%", entry.getValue());
            }
        }

        // PlaceholderAPI применяется только к шаблону, до подстановки текста сообщения игрока
        if (placeholderApiEnabled) {
            try {
                result = PlaceholderAPI.setPlaceholders(player, result);
            } catch (Exception e) {
                // Не ломаем чат из-за ошибки стороннего expansion
            }
        }

        // Единый перевод '&' и HEX-кодов для всего шаблона вместе с подставленными значениями
        result = ColorUtil.translate(result);

        // %message% подставляется последним (уже переведён), чтобы текст игрока не мог подменить плейсхолдеры
        // и не получил двойного перевода '&' -> '§'
        return result.replace("%message%", processedMessage);
    }

    private String processMessage(String raw, String messageColor) {
        String message = raw == null ? "" : raw;
        int maxLength = config.getInt("format.max-message-length");
        if (maxLength > 0 && message.length() > maxLength) {
            message = message.substring(0, maxLength);
        }

        boolean forceColor = config.getBoolean("format.force-message-color");
        boolean allowColors = config.getBoolean("format.allow-colors-in-message");
        String color = ColorUtil.translate(messageColor);

        if (forceColor || !allowColors) {
            return color + ColorUtil.strip(message);
        }

        String colored = ColorUtil.translate(message);
        return ColorUtil.hasColorCodes(colored) ? colored : color + colored;
    }

    private String resolveMessageColor(Player player) {
        String group = luckPerms.getPrimaryGroup(player);
        return firstNonEmpty(
                playerData.getColor(player.getUniqueId(), PlayerDataManager.MESSAGE_COLOR),
                override(group, "message-color"),
                luckPerms.getMeta(player).get("message-color"),
                config.getString("format.default-message-color")
        );
    }

    /** null означает «переопределения нет, использовать LuckPerms». Пустая строка — осознанное «скрыть». */
    private String override(String group, String field) {
        if (!config.getBoolean("groups.use-config-overrides")) {
            return null;
        }
        String path = "groups." + group + "." + field;
        return config.isSet(path) ? config.getString(path) : null;
    }

    private static String firstNonEmpty(String... values) {
        for (String value : values) {
            if (value != null && !value.isEmpty()) {
                return value;
            }
        }
        return "";
    }

    private static String safeDisplayName(Player player) {
        String name = player.getDisplayName();
        return name == null || name.isEmpty() ? player.getName() : name;
    }

    private static String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "default";
        }
        return value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1).toLowerCase(Locale.ROOT);
    }
}
