package ru.funduk.chatformatter;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Собирает итоговую строку чата / входа / выхода из шаблона конфига,
 * данных LuckPerms, персональных настроек игрока и плейсхолдеров.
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

    /** Имя для списка игроков TAB с цветом ника, заданным этим плагином. */
    public String getTabName(Player player) {
        return ColorUtil.translate(coloredDisplayName(player));
    }

    public String getTabNameColor(Player player) {
        return ColorUtil.translate(resolveNameColor(player));
    }

    /** '&#'-коды в формате, который понимает TAB (без перевода в legacy §x). */
    public String getTabNameRaw(Player player) {
        return coloredDisplayName(player);
    }

    public String getTabNameColorRaw(Player player) {
        return resolveNameColor(player);
    }

    public String getTabPrefixRaw(Player player) {
        return getPlayerPrefix(player);
    }

    public String getTabSuffixRaw(Player player) {
        return getPlayerSuffix(player);
    }

    public String getTabPrefix(Player player) {
        return ColorUtil.translate(getPlayerPrefix(player));
    }

    public String getTabSuffix(Player player) {
        return ColorUtil.translate(getPlayerSuffix(player));
    }

    public String getPlayerPrefix(Player player) {
        String personal = playerData.getField(player.getUniqueId(), PlayerDataManager.PREFIX);
        if (personal != null) {
            return personal;
        }
        String group = luckPerms.getPrimaryGroup(player);
        String groupOverride = override(group, "prefix");
        return groupOverride != null ? groupOverride : luckPerms.getPrefix(player);
    }

    public String getPlayerSuffix(Player player) {
        String personal = playerData.getField(player.getUniqueId(), PlayerDataManager.SUFFIX);
        if (personal != null) {
            return personal;
        }
        String group = luckPerms.getPrimaryGroup(player);
        String groupOverride = override(group, "suffix");
        return groupOverride != null ? groupOverride : luckPerms.getSuffix(player);
    }

    public String getPlayerGroup(Player player) {
        return luckPerms.getPrimaryGroup(player);
    }

    public String getPlayerGroupDisplay(Player player) {
        String group = luckPerms.getPrimaryGroup(player);
        return firstNonEmpty(
                override(group, "display-name"),
                luckPerms.getGroupMeta(group, "display-name"),
                capitalize(group)
        );
    }

    private String build(Player player, String template, String processedMessage) {
        if (template == null || template.isEmpty()) {
            return processedMessage;
        }

        String group = luckPerms.getPrimaryGroup(player);
        Map<String, String> meta = luckPerms.getMeta(player);

        String result = template;
        Map<String, String> replacements = new LinkedHashMap<>();
        replacements.put("prefix", getPlayerPrefix(player));
        replacements.put("suffix", getPlayerSuffix(player));
        replacements.put("group", group);
        replacements.put("group_display", getPlayerGroupDisplay(player));
        replacements.put("name", ColorUtil.translate(resolveNameColor(player)) + player.getName());
        replacements.put("display_name", coloredDisplayName(player));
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

    private String coloredDisplayName(Player player) {
        String nameColor = resolveNameColor(player);
        String displayBase = firstNonEmpty(
                override(luckPerms.getPrimaryGroup(player), "display-name"),
                luckPerms.getMeta(player).get("display-name"),
                safeDisplayName(player)
        );
        return ColorUtil.hasColorCodes(displayBase) ? displayBase : nameColor + displayBase;
    }

    private String resolveNameColor(Player player) {
        UUID uuid = player.getUniqueId();
        String group = luckPerms.getPrimaryGroup(player);
        return resolveColor(firstNonEmpty(
                playerData.getField(uuid, PlayerDataManager.NAME_COLOR),
                override(group, "name-color"),
                luckPerms.getMeta(player).get("name-color"),
                config.getString("format.default-name-color")
        ));
    }

    private String resolveMessageColor(Player player) {
        UUID uuid = player.getUniqueId();
        String group = luckPerms.getPrimaryGroup(player);
        return resolveColor(firstNonEmpty(
                playerData.getField(uuid, PlayerDataManager.MESSAGE_COLOR),
                override(group, "message-color"),
                luckPerms.getMeta(player).get("message-color"),
                config.getString("format.default-message-color")
        ));
    }

    /** Позволяет писать цвета названиями ("red", "dark_red bold") и в конфиге, и в meta LuckPerms. */
    private static String resolveColor(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String parsed = ColorNames.parse(raw);
        return parsed == null ? raw : parsed;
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
