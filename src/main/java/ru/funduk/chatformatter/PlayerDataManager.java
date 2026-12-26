package ru.funduk.chatformatter;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Персональные настройки игроков (plugins/ChatFormatter/players.yml):
 * префикс, суффикс, цвет ника и цвет сообщений.
 * Имеют наивысший приоритет над настройками групп и LuckPerms.
 */
public final class PlayerDataManager {

    public static final String PREFIX = "prefix";
    public static final String SUFFIX = "suffix";
    public static final String NAME_COLOR = "name-color";
    public static final String MESSAGE_COLOR = "message-color";
    private static final Set<String> FIELDS = Set.of(PREFIX, SUFFIX, NAME_COLOR, MESSAGE_COLOR);
    private static final Set<String> COLOR_FIELDS = Set.of(NAME_COLOR, MESSAGE_COLOR);

    /** Разрешённые последовательности кодов: &a, &c&l, &#FF5555, #FF5555, <#FF5555> */
    private static final Pattern COLOR_VALUE = Pattern.compile(
            "(?i)(?:&(?:#[0-9a-f]{6}|[0-9a-fk-or])|#[0-9a-f]{6}|<#[0-9a-f]{6}>)+"
    );

    private final JavaPlugin plugin;
    private final File file;
    private YamlConfiguration data;

    public PlayerDataManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public void load() {
        if (!file.exists()) {
            try {
                file.getParentFile().mkdirs();
                file.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Не удалось создать players.yml: " + e.getMessage());
            }
        }
        data = YamlConfiguration.loadConfiguration(file);
        if (data.getConfigurationSection("players") == null) {
            data.createSection("players");
        }
    }

    public String getField(UUID uuid, String field) {
        if (data == null || uuid == null || !FIELDS.contains(field)) {
            return null;
        }
        return data.getString("players." + uuid + "." + field);
    }

    /** null, "" или "none"/"default" удаляет переопределение. Возвращает false при некорректном значении. */
    public boolean setField(UUID uuid, String playerName, String field, String value) {
        if (!FIELDS.contains(field)) {
            return false;
        }
        String path = "players." + uuid;
        if (value == null || value.isEmpty() || value.equalsIgnoreCase("none") || value.equalsIgnoreCase("default")) {
            data.set(path + "." + field, null);
        } else {
            String normalized = value.trim();
            if (COLOR_FIELDS.contains(field)) {
                normalized = ColorNames.parse(normalized);
                if (normalized == null || !COLOR_VALUE.matcher(normalized).matches()) {
                    return false;
                }
            }
            data.set(path + "." + field, normalized);
        }
        if (playerName != null && !playerName.isEmpty()) {
            data.set(path + ".name", playerName);
        }
        ConfigurationSection section = data.getConfigurationSection(path);
        boolean hasAny = section != null && (section.isSet(PREFIX) || section.isSet(SUFFIX)
                || section.isSet(NAME_COLOR) || section.isSet(MESSAGE_COLOR));
        if (!hasAny) {
            data.set(path, null);
        }
        save();
        return true;
    }

    public void clear(UUID uuid) {
        if (data == null || uuid == null) {
            return;
        }
        data.set("players." + uuid, null);
        save();
    }

    public boolean hasOverrides(UUID uuid) {
        if (data == null || uuid == null) {
            return false;
        }
        ConfigurationSection section = data.getConfigurationSection("players." + uuid);
        return section != null && (section.isSet(PREFIX) || section.isSet(SUFFIX)
                || section.isSet(NAME_COLOR) || section.isSet(MESSAGE_COLOR));
    }

    public Map<UUID, String> getPlayerNames() {
        Map<UUID, String> result = new LinkedHashMap<>();
        if (data == null) {
            return result;
        }
        ConfigurationSection section = data.getConfigurationSection("players");
        if (section == null) {
            return result;
        }
        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                result.put(uuid, section.getString(key + ".name", uuid.toString()));
            } catch (IllegalArgumentException ignored) {
                // пропускаем некорректные ключи
            }
        }
        return result;
    }

    public static Set<String> getFields() {
        return FIELDS;
    }

    public static boolean isColorField(String field) {
        return COLOR_FIELDS.contains(field);
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Не удалось сохранить players.yml: " + e.getMessage());
        }
    }
}
