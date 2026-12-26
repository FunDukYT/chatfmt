package ru.funduk.chatformatter;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.data.DataMutateResult;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.types.MetaNode;
import net.luckperms.api.node.types.PrefixNode;
import net.luckperms.api.query.QueryOptions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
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

    // ---------------- Управление группами LuckPerms из плагина ----------------

    public CompletableFuture<String> createGroup(String name, String prefix, String nameColor) {
        LuckPerms api = getApi();
        if (api == null) {
            return CompletableFuture.completedFuture("&cLuckPerms не установлен.");
        }
        if (!name.matches("[a-zA-Z0-9_-]+")) {
            return CompletableFuture.completedFuture("&cНекорректное имя группы.");
        }
        String colorCode = null;
        if (nameColor != null && !nameColor.isEmpty() && !nameColor.equalsIgnoreCase("none")) {
            colorCode = ColorNames.parse(nameColor);
            if (colorCode == null) {
                return CompletableFuture.completedFuture("&cНекорректный цвет: &e" + nameColor);
            }
        }
        final String resolvedColor = colorCode;
        return api.getGroupManager().createAndLoadGroup(name)
                .thenCompose(group -> {
                    if (prefix != null && !prefix.isEmpty()) {
                        group.data().clear(node -> node instanceof PrefixNode);
                        group.data().add(PrefixNode.builder(prefix, 100).build());
                    }
                    if (resolvedColor != null) {
                        group.data().clear(node -> node instanceof MetaNode meta
                                && "name-color".equalsIgnoreCase(meta.getMetaKey()));
                        group.data().add(MetaNode.builder("name-color", resolvedColor).build());
                    }
                    return api.getGroupManager().saveGroup(group);
                })
                .thenApply(v -> "&aГруппа LuckPerms &e" + name + " &aсоздана.")
                .exceptionally(e -> "&cНе удалось создать группу: " + rootError(e));
    }

    public CompletableFuture<String> setGroupPrefix(String name, String prefix, int priority) {
        LuckPerms api = getApi();
        if (api == null) {
            return CompletableFuture.completedFuture("&cLuckPerms не установлен.");
        }
        return api.getGroupManager().loadGroup(name)
                .thenCompose(opt -> {
                    if (opt.isEmpty()) {
                        return CompletableFuture.failedFuture(new IllegalArgumentException("Группа не найдена"));
                    }
                    Group group = opt.get();
                    group.data().clear(node -> node instanceof PrefixNode);
                    if (prefix != null && !prefix.isEmpty()) {
                        group.data().add(PrefixNode.builder(prefix, priority).build());
                    }
                    return api.getGroupManager().saveGroup(group);
                })
                .thenApply(v -> prefix == null || prefix.isEmpty()
                        ? "&aПрефикс группы &e" + name + " &aудалён."
                        : "&aПрефикс группы &e" + name + " &aустановлен.")
                .exceptionally(e -> "&cНе удалось установить префикс: " + rootError(e));
    }

    public CompletableFuture<String> setGroupNameColor(String name, String color) {
        LuckPerms api = getApi();
        if (api == null) {
            return CompletableFuture.completedFuture("&cLuckPerms не установлен.");
        }
        if (color != null && !color.isEmpty() && !color.equalsIgnoreCase("none")) {
            String code = ColorNames.parse(color);
            if (code == null) {
                return CompletableFuture.completedFuture("&cНекорректный цвет: &e" + color);
            }
            color = code;
        } else {
            color = null;
        }
        final String resolvedColor = color;
        return api.getGroupManager().loadGroup(name)
                .thenCompose(opt -> {
                    if (opt.isEmpty()) {
                        return CompletableFuture.failedFuture(new IllegalArgumentException("Группа не найдена"));
                    }
                    Group group = opt.get();
                    group.data().clear(node -> node instanceof MetaNode meta
                            && "name-color".equalsIgnoreCase(meta.getMetaKey()));
                    if (resolvedColor != null) {
                        group.data().add(MetaNode.builder("name-color", resolvedColor).build());
                    }
                    return api.getGroupManager().saveGroup(group);
                })
                .thenApply(v -> "&aЦвет ника группы &e" + name + " &aобновлён.")
                .exceptionally(e -> "&cНе удалось установить цвет: " + rootError(e));
    }

    public CompletableFuture<String> addUserToGroup(UUID uuid, String groupName, boolean primary) {
        LuckPerms api = getApi();
        if (api == null) {
            return CompletableFuture.completedFuture("&cLuckPerms не установлен.");
        }
        return api.getUserManager().loadUser(uuid)
                .thenCompose(user -> {
                    DataMutateResult result = user.data().add(Node.builder("group." + groupName).build());
                    if (primary && result != DataMutateResult.FAIL) {
                        user.setPrimaryGroup(groupName);
                    }
                    return api.getUserManager().saveUser(user).thenApply(v -> result);
                })
                .thenApply(result -> result == DataMutateResult.SUCCESS
                        ? "&aИгрок добавлен в группу LuckPerms &e" + groupName
                        : "&eИгрок уже состоит в группе &e" + groupName)
                .exceptionally(e -> "&cНе удалось добавить игрока в группу: " + rootError(e));
    }

    public CompletableFuture<String> removeUserFromGroup(UUID uuid, String groupName) {
        LuckPerms api = getApi();
        if (api == null) {
            return CompletableFuture.completedFuture("&cLuckPerms не установлен.");
        }
        return api.getUserManager().loadUser(uuid)
                .thenCompose(user -> {
                    DataMutateResult result = user.data().remove(Node.builder("group." + groupName).build());
                    return api.getUserManager().saveUser(user).thenApply(v -> result);
                })
                .thenApply(result -> result == DataMutateResult.SUCCESS
                        ? "&aИгрок исключён из группы &e" + groupName
                        : "&eИгрок не состоял в группе &e" + groupName)
                .exceptionally(e -> "&cНе удалось исключить игрока: " + rootError(e));
    }

    private static String rootError(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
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
