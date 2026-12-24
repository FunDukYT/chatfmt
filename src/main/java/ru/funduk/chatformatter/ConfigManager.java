package ru.funduk.chatformatter;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Загрузка, проверка и сохранение config.yml.
 * Схема допустимых путей строится автоматически из встроенного config.yml,
 * поэтому команда /chatfmt set не может записать произвольный мусор в конфиг.
 */
public final class ConfigManager {

    public enum Result {
        OK,
        UNKNOWN_PATH,
        INVALID_VALUE
    }

    private static final Set<String> GROUP_FIELDS = Set.of(
            "prefix", "suffix", "display-name", "name-color", "message-color"
    );
    private static final Pattern GROUP_PATH = Pattern.compile(
            "^groups\\.[a-zA-Z0-9_-]+\\.(prefix|suffix|display-name|name-color|message-color)$"
    );

    private final JavaPlugin plugin;
    private final Map<String, Object> defaults = new LinkedHashMap<>();
    private final Map<String, ValueType> schema = new LinkedHashMap<>();
    private YamlConfiguration config;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        YamlConfiguration builtIn = readBuiltInDefaults();
        if (builtIn != null) {
            defaults.clear();
            collectLeaves("", builtIn, defaults);
        }

        schema.clear();
        for (Map.Entry<String, Object> entry : defaults.entrySet()) {
            schema.put(entry.getKey(), detectType(entry.getKey(), entry.getValue()));
        }

        File configFile = new File(plugin.getDataFolder(), "config.yml");
        boolean firstRun = !configFile.exists();
        config = YamlConfiguration.loadConfiguration(configFile);
        if (builtIn != null) {
            config.setDefaults(builtIn);
            // Не перезаписываем файл при каждом запуске, чтобы сохранить комментарии пользователя
            if (firstRun || hasMissingDefaults()) {
                config.options().copyDefaults(true);
                save();
            }
        }
    }

    private boolean hasMissingDefaults() {
        for (String path : defaults.keySet()) {
            if (!config.isSet(path)) {
                return true;
            }
        }
        return false;
    }

    public void reload() {
        load();
    }

    public void save() {
        try {
            config.save(new File(plugin.getDataFolder(), "config.yml"));
        } catch (IOException e) {
            plugin.getLogger().severe("Не удалось сохранить config.yml: " + e.getMessage());
        }
    }

    public String getString(String path) {
        String value = config.getString(path);
        return value == null ? "" : value;
    }

    public String getString(String path, String fallback) {
        return config.getString(path, fallback);
    }

    public boolean getBoolean(String path) {
        return config.getBoolean(path);
    }

    public int getInt(String path) {
        return config.getInt(path);
    }

    public EditMode getEditMode() {
        return EditMode.parse(config.getString("settings.edit-mode"));
    }

    public boolean isSet(String path) {
        return config.isSet(path) && config.get(path) != null;
    }

    public Object get(String path) {
        return config.get(path);
    }

    public Result set(String path, String rawValue) {
        if (!isEditablePath(path)) {
            return Result.UNKNOWN_PATH;
        }
        ValueType type = schema.get(path);
        if (type == null) {
            // Динамический путь groups.<group>.<field>
            if (rawValue == null || rawValue.equalsIgnoreCase("none")) {
                config.set(path, null);
                save();
                return Result.OK;
            }
            config.set(path, rawValue);
            save();
            return Result.OK;
        }

        Object value = parseValue(type, rawValue);
        if (value == null) {
            return Result.INVALID_VALUE;
        }
        config.set(path, value);
        save();
        return Result.OK;
    }

    public Result reset(String path) {
        if (!isEditablePath(path)) {
            return Result.UNKNOWN_PATH;
        }
        if (schema.containsKey(path)) {
            config.set(path, defaults.get(path));
        } else {
            config.set(path, null);
        }
        save();
        return Result.OK;
    }

    public boolean isEditablePath(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        return schema.containsKey(path) || GROUP_PATH.matcher(path).matches();
    }

    public List<String> getAllEditablePaths() {
        List<String> paths = new ArrayList<>(schema.keySet());
        Collections.sort(paths);
        return paths;
    }

    public Set<String> getConfiguredGroups() {
        Set<String> groups = new TreeSet<>();
        ConfigurationSection section = config.getConfigurationSection("groups");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                if (!"use-config-overrides".equals(key) && section.isConfigurationSection(key)) {
                    groups.add(key);
                }
            }
        }
        return groups;
    }

    public static Set<String> getGroupFields() {
        return GROUP_FIELDS;
    }

    private Object parseValue(ValueType type, String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return switch (type) {
            case BOOLEAN -> {
                if (trimmed.equalsIgnoreCase("true") || trimmed.equalsIgnoreCase("yes")) yield true;
                if (trimmed.equalsIgnoreCase("false") || trimmed.equalsIgnoreCase("no")) yield false;
                yield null;
            }
            case INTEGER -> {
                try {
                    yield Integer.parseInt(trimmed);
                } catch (NumberFormatException e) {
                    yield null;
                }
            }
            case EDIT_MODE -> {
                try {
                    yield EditMode.valueOf(trimmed.toUpperCase(Locale.ROOT)).name();
                } catch (IllegalArgumentException e) {
                    yield null;
                }
            }
            case STRING -> raw;
        };
    }

    private YamlConfiguration readBuiltInDefaults() {
        try (InputStream in = plugin.getResource("config.yml")) {
            if (in == null) {
                return null;
            }
            YamlConfiguration builtIn = new YamlConfiguration();
            builtIn.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            return builtIn;
        } catch (Exception e) {
            plugin.getLogger().severe("Не удалось прочитать встроенный config.yml: " + e.getMessage());
            return null;
        }
    }

    private void collectLeaves(String prefix, ConfigurationSection section, Map<String, Object> out) {
        for (String key : section.getKeys(false)) {
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            Object value = section.get(path);
            if (value instanceof ConfigurationSection child) {
                collectLeaves(path, child, out);
            } else {
                out.put(path, value);
            }
        }
    }

    private ValueType detectType(String path, Object defaultValue) {
        if ("settings.edit-mode".equals(path)) {
            return ValueType.EDIT_MODE;
        }
        if (defaultValue instanceof Boolean) {
            return ValueType.BOOLEAN;
        }
        if (defaultValue instanceof Number) {
            return ValueType.INTEGER;
        }
        return ValueType.STRING;
    }

    private enum ValueType {
        STRING, BOOLEAN, INTEGER, EDIT_MODE
    }
}
