package ru.funduk.chatformatter;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Интеграция с LuckPerms API (5.4+).
 * Все чтения идут по in-memory кэшу LuckPerms (без блокирующих запросов к БД),
 * поэтому безопасно вызывать даже из AsyncPlayerChatEvent.
 */
public final class LuckPermsHook {

    private final JavaPlugin plugin;
    private final boolean available;

    public LuckPermsHook(JavaPlugin plugin) {
        this.plugin = plugin;
        this.available = Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
        if (available) {
            plugin.getLogger().info("LuckPerms обнаружен: префиксы, суффиксы и группы читаются из него.");
        } else {
            plugin.getLogger().warning("LuckPerms не установлен! Будут использоваться только настройки из config.yml.");
        }
    }

    public boolean isAvailable() {
        return available;
    }

    public String getPrefix(Player player) {
        User user = getUser(player);
        if (user == null) {
            return "";
        }
        var meta = user.getCachedData().getMetaData(QueryOptions.defaultContextualOptions());
        return meta == null ? "" : nullToEmpty(meta.getPrefix());
    }

    public String getSuffix(Player player) {
        User user = getUser(player);
        if (user == null) {
            return "";
        }
        var meta = user.getCachedData().getMetaData(QueryOptions.defaultContextualOptions());
        return meta == null ? "" : nullToEmpty(meta.getSuffix());
    }

    public String getPrimaryGroup(Player player) {
        User user = getUser(player);
        if (user == null) {
            return "default";
        }
        String group = user.getPrimaryGroup();
        return group == null || group.isEmpty() ? "default" : group;
    }

    public String getGroupMeta(String groupName, String key) {
        LuckPerms api = getApi();
        if (api == null || groupName == null) {
            return null;
        }
        Group group = api.getGroupManager().getGroup(groupName);
        if (group == null) {
            return null;
        }
        var meta = group.getCachedData().getMetaData(QueryOptions.defaultContextualOptions());
        return meta == null ? null : normalizeMeta(meta.getMeta()).get(key);
    }

    /** Все meta игрока в виде плоской карты (совместимо с разными версиями LP API 5.x). */
    public Map<String, String> getMeta(Player player) {
        User user = getUser(player);
        if (user == null) {
            return Collections.emptyMap();
        }
        var meta = user.getCachedData().getMetaData(QueryOptions.defaultContextualOptions());
        return meta == null ? Collections.emptyMap() : normalizeMeta(meta.getMeta());
    }

    public List<String> getGroupNames() {
        LuckPerms api = getApi();
        if (api == null) {
            return Collections.emptyList();
        }
        Collection<Group> groups = api.getGroupManager().getLoadedGroups();
        if (groups == null) {
            return Collections.emptyList();
        }
        return groups.stream().map(Group::getName).sorted().collect(Collectors.toList());
    }

    private Map<String, String> normalizeMeta(Map<?, ?> raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String key = String.valueOf(entry.getKey());
            String value;
            if (entry.getValue() instanceof Collection<?> list) {
                value = list.stream().map(String::valueOf).collect(Collectors.joining(", "));
            } else {
                value = String.valueOf(entry.getValue());
            }
            result.put(key, value);
        }
        return result;
    }

    private User getUser(Player player) {
        LuckPerms api = getApi();
        if (api == null) {
            return null;
        }
        UUID uuid = player.getUniqueId();
        return api.getUserManager().getUser(uuid);
    }

    private LuckPerms getApi() {
        if (!available) {
            return null;
        }
        try {
            return LuckPermsProvider.get();
        } catch (IllegalStateException e) {
            return null;
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
