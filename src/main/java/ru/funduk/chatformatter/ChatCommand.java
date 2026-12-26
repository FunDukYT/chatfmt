package ru.funduk.chatformatter;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class ChatCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of(
            "help", "reload", "set", "get", "reset", "group", "player", "lp", "mode", "list", "preview", "tabinfo"
    );
    private static final List<String> GROUP_FIELDS = List.of(
            "prefix", "suffix", "display-name", "name-color", "message-color"
    );
    private static final List<String> PLAYER_ACTIONS = List.of(
            "prefix", "suffix", "name-color", "message-color", "reset", "info"
    );
    private static final List<String> LP_ACTIONS = List.of(
            "creategroup", "setprefix", "setnamecolor", "join", "leave", "groups"
    );
    private static final List<String> COLOR_SUGGESTIONS = List.of(
            "red", "green", "blue", "yellow", "gold", "aqua", "purple", "white", "gray",
            "dark_red", "dark_blue", "&c", "&a", "&c&l", "&#FF5555", "none"
    );

    private final ChatFormatter plugin;
    private final ConfigManager config;
    private final Formatter formatter;
    private final LuckPermsHook luckPerms;
    private final PlayerDataManager playerData;
    private final TabHook tabHook;

    public ChatCommand(ChatFormatter plugin, ConfigManager config, Formatter formatter,
                       LuckPermsHook luckPerms, PlayerDataManager playerData, TabHook tabHook) {
        this.plugin = plugin;
        this.config = config;
        this.formatter = formatter;
        this.luckPerms = luckPerms;
        this.playerData = playerData;
        this.tabHook = tabHook;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "help" -> sendHelp(sender);
            case "reload" -> handleReload(sender);
            case "get" -> handleGet(sender, args);
            case "set" -> handleSet(sender, args);
            case "reset" -> handleReset(sender, args);
            case "mode" -> handleMode(sender, args);
            case "group" -> handleGroup(sender, args);
            case "player" -> handlePlayer(sender, args);
            case "lp" -> handleLp(sender, args);
            case "list" -> handleList(sender);
            case "preview" -> handlePreview(sender, args);
            case "tabinfo" -> {
                if (sender instanceof Player player) {
                    for (String line : tabHook.describe(player).split("\n")) {
                        msg(sender, line);
                    }
                } else {
                    msg(sender, "&7" + tabHook.describe(null));
                }
            }
            default -> msg(sender, "&cНеизвестная подкоманда. &7 Используйте /" + label + " help");
        }
        return true;
    }

    private void handleReload(CommandSender sender) {
        if (!canReload(sender)) {
            deny(sender);
            return;
        }
        plugin.reloadConfigNow();
        msg(sender, "&aКонфиг перезагружен. &7Режим редактирования: &e" + config.getEditMode());
    }

    private void handleGet(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        if (args.length < 2) {
            msg(sender, "&cИспользование: /chatfmt get <путь>");
            return;
        }
        String path = args[1];
        if (!config.isEditablePath(path)) {
            msg(sender, "&cНеизвестный параметр: &e" + path);
            return;
        }
        Object value = config.get(path);
        msg(sender, "&7" + path + " &8= &f" + (value == null ? "(не задано)" : String.valueOf(value)));
    }

    private void handleSet(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        if (args.length < 3) {
            msg(sender, "&cИспользование: /chatfmt set <путь> <значение>");
            return;
        }
        String path = args[1];
        String value = unquote(join(args, 2));
        if (isColorPath(path)) {
            value = normalizeColor(value, sender);
            if (value == null) {
                return;
            }
        }
        applySet(sender, path, value);
    }

    private void handleReset(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        if (args.length < 2) {
            msg(sender, "&cИспользование: /chatfmt reset <путь>");
            return;
        }
        String path = args[1];
        ConfigManager.Result result = config.reset(path);
        if (result == ConfigManager.Result.UNKNOWN_PATH) {
            msg(sender, "&cНеизвестный параметр: &e" + path);
        } else {
            msg(sender, "&aПараметр &e" + path + " &aсброшен к значению по умолчанию.");
            tabHook.applyAll();
        }
    }

    private void handleMode(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        if (args.length < 2) {
            msg(sender, "&cИспользование: /chatfmt mode <OP_ONLY|PERMISSION|CONFIG_ONLY>");
            return;
        }
        applySet(sender, "settings.edit-mode", args[1]);
    }

    private void handleGroup(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        if (args.length < 4) {
            msg(sender, "&cИспользование: /chatfmt group <группа> <prefix|suffix|display-name|name-color|message-color> <значение|none>");
            return;
        }
        String group = args[1];
        String field = args[2].toLowerCase(Locale.ROOT);
        if (!GROUP_FIELDS.contains(field)) {
            msg(sender, "&cНеизвестное поле группы. &7Доступны: " + String.join(", ", GROUP_FIELDS));
            return;
        }
        if (!group.matches("[a-zA-Z0-9_-]+")) {
            msg(sender, "&cНекорректное имя группы.");
            return;
        }
        String value = unquote(join(args, 3));
        if ("name-color".equals(field) || "message-color".equals(field)) {
            value = normalizeColor(value, sender);
            if (value == null) {
                return;
            }
        }
        applySet(sender, "groups." + group + "." + field, value);
        tabHook.applyAll();
    }

    private void handlePlayer(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        if (args.length < 3) {
            msg(sender, "&cИспользование: /chatfmt player <Ник|UUID> <prefix|suffix|name-color|message-color|reset|info> [значение|none]");
            return;
        }
        UUID uuid = resolvePlayerUuid(args[1]);
        if (uuid == null) {
            msg(sender, "&cИгрок не найден: &e" + args[1]
                    + "&7. Укажите имя игрока, заходившего на сервер, или UUID.");
            return;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        String displayName = offline.getName() == null ? args[1] : offline.getName();
        String action = args[2].toLowerCase(Locale.ROOT);

        if (action.equals("info")) {
            msg(sender, "&7Игрок: &e" + displayName + " &8(" + uuid + ")");
            for (String field : PLAYER_ACTIONS) {
                if (field.equals("info") || field.equals("reset")) {
                    continue;
                }
                String value = playerData.getField(uuid, field);
                msg(sender, "&7" + field + ": &f" + (value == null ? "(не задано)" : displayColor(value, field)));
            }
            return;
        }
        if (action.equals("reset") || action.equals("clear")) {
            playerData.clear(uuid);
            refreshPlayer(uuid);
            msg(sender, "&aПерсональные настройки игрока &e" + displayName + " &aсброшены.");
            return;
        }
        if (!PlayerDataManager.getFields().contains(action)) {
            msg(sender, "&cНеизвестное поле. &7Доступны: prefix, suffix, name-color, message-color, reset, info");
            return;
        }
        if (args.length < 4) {
            msg(sender, "&cИспользование: /chatfmt player " + displayName + " " + action + " <значение|none>");
            return;
        }

        String value = unquote(join(args, 3));
        if (PlayerDataManager.isColorField(action)) {
            value = normalizeColor(value, sender);
            if (value == null) {
                return;
            }
        }
        if (!playerData.setField(uuid, displayName, action, value)) {
            msg(sender, "&cНекорректное значение: &e" + value
                    + "&7. Для цветов примеры: &cred, &agreen, &#FF5555, &7none");
            return;
        }
        refreshPlayer(uuid);
        if (value.isEmpty() || value.equalsIgnoreCase("none") || value.equalsIgnoreCase("default")) {
            msg(sender, "&aПерсональный &e" + action + " &aигрока &e" + displayName
                    + " &aудалён (будет использоваться значение группы/LuckPerms).");
        } else {
            msg(sender, "&aИгроку &e" + displayName + " &aустановлен &e" + action
                    + " &8= &f" + displayColor(value, action));
        }
    }

    private void handleLp(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        if (!luckPerms.isAvailable()) {
            msg(sender, "&cLuckPerms не установлен — команды /chatfmt lp недоступны.");
            return;
        }
        if (args.length < 2) {
            msg(sender, "&cИспользование: /chatfmt lp <creategroup|setprefix|setnamecolor|join|leave|groups> ...");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "creategroup" -> {
                if (args.length < 3) {
                    msg(sender, "&cИспользование: /chatfmt lp creategroup <группа> [префикс] [цвет ника]");
                    return;
                }
                String prefix = args.length >= 4 ? unquote(join(args, 3, 4)) : null;
                String color = args.length >= 5 ? unquote(join(args, 4)) : null;
                runAsyncLp(sender, luckPerms.createGroup(args[2], prefix, color));
            }
            case "setprefix" -> {
                if (args.length < 4) {
                    msg(sender, "&cИспользование: /chatfmt lp setprefix <группа> <префикс|none> [вес=100]");
                    return;
                }
                String prefix = unquote(args[3]);
                if (prefix.equalsIgnoreCase("none")) {
                    prefix = "";
                }
                int priority = 100;
                if (args.length >= 5) {
                    try {
                        priority = Integer.parseInt(args[4]);
                    } catch (NumberFormatException e) {
                        msg(sender, "&cВес должен быть целым числом.");
                        return;
                    }
                }
                runAsyncLp(sender, luckPerms.setGroupPrefix(args[2], prefix, priority));
            }
            case "setnamecolor" -> {
                if (args.length < 4) {
                    msg(sender, "&cИспользование: /chatfmt lp setnamecolor <группа> <цвет|none>");
                    return;
                }
                runAsyncLp(sender, luckPerms.setGroupNameColor(args[2], unquote(join(args, 3))));
            }
            case "join" -> {
                if (args.length < 4) {
                    msg(sender, "&cИспользование: /chatfmt lp join <Ник|UUID> <группа> [primary]");
                    return;
                }
                UUID uuid = resolvePlayerUuid(args[2]);
                if (uuid == null) {
                    msg(sender, "&cИгрок не найден: &e" + args[2]);
                    return;
                }
                boolean primary = args.length >= 5 && args[4].equalsIgnoreCase("primary");
                runAsyncLp(sender, luckPerms.addUserToGroup(uuid, args[3], primary));
            }
            case "leave" -> {
                if (args.length < 4) {
                    msg(sender, "&cИспользование: /chatfmt lp leave <Ник|UUID> <группа>");
                    return;
                }
                UUID uuid = resolvePlayerUuid(args[2]);
                if (uuid == null) {
                    msg(sender, "&cИгрок не найден: &e" + args[2]);
                    return;
                }
                runAsyncLp(sender, luckPerms.removeUserFromGroup(uuid, args[3]));
            }
            case "groups" -> {
                List<String> groups = luckPerms.getGroupNames();
                msg(sender, "&7Группы LuckPerms: &f" + (groups.isEmpty() ? "(нет)" : String.join(", ", groups)));
            }
            default -> msg(sender, "&cНеизвестная lp-подкоманда. &7Доступны: "
                    + String.join(", ", LP_ACTIONS));
        }
    }

    private void runAsyncLp(CommandSender sender, java.util.concurrent.CompletableFuture<String> future) {
        future.whenComplete((result, error) -> new BukkitRunnable() {
            @Override
            public void run() {
                msg(sender, result != null ? result : "&cОшибка LuckPerms: " + error.getMessage());
                tabHook.applyAll();
            }
        }.runTask(plugin));
    }

    private void handleList(CommandSender sender) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        msg(sender, "&b=== Текущие настройки ChatFormatter ===");
        msg(sender, "&7Режим редактирования: &e" + config.getEditMode());
        msg(sender, "&7Формат чата: &f" + config.getString("format.chat"));
        msg(sender, "&7Вход: &f" + config.getString("join-quit.join"));
        msg(sender, "&7Выход: &f" + config.getString("join-quit.quit"));
        Set<String> groups = config.getConfiguredGroups();
        msg(sender, "&7Переопределения групп: &f" + (groups.isEmpty() ? "(нет)" : String.join(", ", groups)));
        Map<UUID, String> players = playerData.getPlayerNames();
        msg(sender, "&7Персональные настройки игроков: &f"
                + (players.isEmpty() ? "(нет)" : String.join(", ", players.values())));
        msg(sender, "&7Интеграция TAB: &f" + (tabHook.isInitialized()
                ? "активна"
                : (tabHook.isEnabled() ? "ожидает TabAPI" : "выключена")));
    }

    private void handlePreview(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        Player target = null;
        if (sender instanceof Player player) {
            target = player;
        } else if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
        }
        if (target == null) {
            msg(sender, "&cУкажите имя игрока: /chatfmt preview <игрок>");
            return;
        }
        String sample = sender instanceof Player
                ? (args.length >= 2 ? join(args, 1) : "Пример сообщения в чате")
                : (args.length >= 3 ? join(args, 2) : "Пример сообщения в чате");
        msg(sender, "&7Предпросмотр чата:");
        sender.sendMessage(formatter.formatChat(target, sample));
    }

    private void applySet(CommandSender sender, String path, String value) {
        ConfigManager.Result result = config.set(path, value);
        switch (result) {
            case OK -> msg(sender, "&aУстановлено: &e" + path + " &8= &f"
                    + (isColorPath(path) ? displayColor(value, path) : value));
            case UNKNOWN_PATH -> msg(sender, "&cНеизвестный параметр: &e" + path
                    + "&7. Список: /chatfmt get <Tab>");
            case INVALID_VALUE -> msg(sender, "&cНедопустимое значение для &e" + path
                    + "&7. Проверьте тип (true/false, число, OP_ONLY/PERMISSION/CONFIG_ONLY).");
        }
        tabHook.applyAll();
    }

    private UUID resolvePlayerUuid(String input) {
        try {
            return UUID.fromString(input);
        } catch (IllegalArgumentException ignored) {
            // не UUID — ищем по имени
        }
        Player online = Bukkit.getPlayerExact(input);
        if (online != null) {
            return online.getUniqueId();
        }
        for (Map.Entry<UUID, String> entry : playerData.getPlayerNames().entrySet()) {
            if (input.equalsIgnoreCase(entry.getValue())) {
                return entry.getKey();
            }
        }
        for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
            if (input.equalsIgnoreCase(offline.getName())) {
                return offline.getUniqueId();
            }
        }
        return null;
    }

    private void refreshPlayer(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            tabHook.apply(online);
        }
    }

    /** Показывает и буквальный код, и цветной образец (иначе '&c' превращается в невидимый '§c'). */
    private String displayColor(String value, String field) {
        if (value == null || value.isEmpty()) {
            return "(пусто)";
        }
        String literal = ColorUtil.translate(value.replace("&", "&&"));
        if (PlayerDataManager.isColorField(field) || isColorPath(field)) {
            return literal + " &8(пример: " + ColorUtil.translate(value) + "Пример&r&8)";
        }
        return ColorUtil.translate(value);
    }

    private String normalizeColor(String value, CommandSender sender) {
        if (value == null || value.isEmpty() || value.equalsIgnoreCase("none")
                || value.equalsIgnoreCase("default") || value.equals("\"\"")) {
            return "";
        }
        String parsed = ColorNames.parse(value);
        if (parsed == null) {
            msg(sender, "&cНеизвестный цвет: &e" + value
                    + "&7. Доступны названия: " + ColorNames.allNames()
                    + "&7, а также &c&c, &#FF5555.");
            return null;
        }
        return parsed;
    }

    private boolean isColorPath(String path) {
        if ("format.default-name-color".equals(path) || "format.default-message-color".equals(path)) {
            return true;
        }
        return path.matches("^groups\\.[a-zA-Z0-9_-]+\\.(name-color|message-color)$");
    }

    /** OP_ONLY — только операторы; PERMISSION — только с chatfmt.admin; CONFIG_ONLY — только config.yml. */
    private boolean canEdit(CommandSender sender) {
        if (!(sender instanceof Player)) {
            return config.getEditMode() != EditMode.CONFIG_ONLY;
        }
        return switch (config.getEditMode()) {
            case OP_ONLY -> sender.isOp();
            case PERMISSION -> sender.hasPermission(config.getString("settings.admin-permission", "chatfmt.admin"));
            case CONFIG_ONLY -> false;
        };
    }

    private boolean canReload(CommandSender sender) {
        return !(sender instanceof Player) || canEdit(sender);
    }

    private void deny(CommandSender sender) {
        EditMode mode = config.getEditMode();
        switch (mode) {
            case OP_ONLY -> msg(sender, "&cРедактирование доступно только операторам (edit-mode: OP_ONLY).");
            case PERMISSION -> msg(sender, "&cНедостаточно прав: требуется &e"
                    + config.getString("settings.admin-permission", "chatfmt.admin")
                    + "&c (edit-mode: PERMISSION).");
            case CONFIG_ONLY -> msg(sender, "&cРедактирование командами отключено (edit-mode: CONFIG_ONLY) — правьте config.yml.");
        }
    }

    private void sendHelp(CommandSender sender) {
        msg(sender, "&b=== ChatFormatter ===");
        msg(sender, "&7Режим редактирования: &e" + config.getEditMode());
        msg(sender, "&e/chatfmt help &7— показать эту справку");
        msg(sender, "&e/chatfmt reload &7— перезагрузить config.yml");
        msg(sender, "&e/chatfmt tabinfo &7— диагностика интеграции с TAB");
        if (canEdit(sender)) {
            msg(sender, "&e/chatfmt set <путь> <значение> &7— изменить параметр");
            msg(sender, "&e/chatfmt get <путь> &7— посмотреть параметр");
            msg(sender, "&e/chatfmt reset <путь> &7— сбросить параметр");
            msg(sender, "&e/chatfmt group <группа> <поле> <значение|none> &7— переопределить данные группы");
            msg(sender, "&e/chatfmt player <Ник> <prefix|suffix|name-color|message-color|reset|info> [значение] &7— данные игрока");
            msg(sender, "&e/chatfmt lp <creategroup|setprefix|setnamecolor|join|leave|groups> &7— управление группами LuckPerms");
            msg(sender, "&e/chatfmt mode <OP_ONLY|PERMISSION|CONFIG_ONLY> &7— сменить режим прав");
            msg(sender, "&e/chatfmt list &7— сводка настроек");
            msg(sender, "&e/chatfmt preview [сообщение] &7— предпросмотр формата");
        } else {
            msg(sender, "&7Изменение настроек вам недоступно (см. settings.edit-mode в config.yml).");
        }
    }

    private void msg(CommandSender sender, String text) {
        sender.sendMessage(ColorUtil.translate(config.getString("settings.plugin-prefix"))
                + ColorUtil.translate(text));
    }

    private static String join(String[] args, int from) {
        return String.join(" ", Arrays.copyOfRange(args, from, args.length));
    }

    private static String join(String[] args, int from, int to) {
        return String.join(" ", Arrays.copyOfRange(args, from, to));
    }

    /** Bukkit не снимает кавычки с аргументов команды — убираем обрамляющие " или '. */
    private static String unquote(String value) {
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(SUBCOMMANDS, args[0]);
        }
        if (!canEdit(sender)) {
            return List.of();
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "get", "set", "reset" -> filter(config.getAllEditablePaths(), args[1]);
                case "mode" -> filter(Arrays.stream(EditMode.values()).map(Enum::name).collect(Collectors.toList()), args[1]);
                case "group" -> {
                    Set<String> groups = new LinkedHashSet<>(luckPerms.getGroupNames());
                    groups.addAll(config.getConfiguredGroups());
                    yield filter(new ArrayList<>(groups), args[1]);
                }
                case "player" -> {
                    Set<String> names = new LinkedHashSet<>(Bukkit.getOnlinePlayers().stream()
                            .map(Player::getName).collect(Collectors.toList()));
                    names.addAll(playerData.getPlayerNames().values());
                    yield filter(new ArrayList<>(names), args[1]);
                }
                case "lp" -> filter(LP_ACTIONS, args[1]);
                case "preview" -> filter(Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName).collect(Collectors.toList()), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3) {
            return switch (sub) {
                case "group" -> filter(GROUP_FIELDS, args[2]);
                case "player" -> filter(PLAYER_ACTIONS, args[2]);
                case "lp" -> switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "creategroup", "setprefix", "setnamecolor" -> filter(luckPerms.getGroupNames(), args[2]);
                    case "join", "leave" -> {
                        Set<String> names = new LinkedHashSet<>(Bukkit.getOnlinePlayers().stream()
                                .map(Player::getName).collect(Collectors.toList()));
                        names.addAll(playerData.getPlayerNames().values());
                        yield filter(new ArrayList<>(names), args[2]);
                    }
                    default -> List.of();
                };
                default -> List.of();
            };
        }
        if (args.length == 4) {
            return switch (sub) {
                case "group" -> filter(GROUP_FIELDS.contains(args[2].toLowerCase(Locale.ROOT))
                        && (args[2].equalsIgnoreCase("name-color") || args[2].equalsIgnoreCase("message-color"))
                        ? COLOR_SUGGESTIONS : List.of("none", "", "&c[Admins] "), args[3]);
                case "player" -> filter(PLAYER_ACTIONS.contains(args[2].toLowerCase(Locale.ROOT))
                        && (args[2].equalsIgnoreCase("name-color") || args[2].equalsIgnoreCase("message-color"))
                        ? COLOR_SUGGESTIONS : List.of("none", "&c[VIP] "), args[3]);
                case "lp" -> switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "creategroup" -> filter(List.of("&c[Admin] ", "&6[VIP] "), args[3]);
                    case "setprefix" -> filter(List.of("&c[Admin] ", "none"), args[3]);
                    case "setnamecolor" -> filter(COLOR_SUGGESTIONS, args[3]);
                    case "join" -> filter(luckPerms.getGroupNames(), args[3]);
                    case "leave" -> filter(luckPerms.getGroupNames(), args[3]);
                    default -> List.of();
                };
                default -> List.of();
            };
        }
        if (args.length == 5 && sub.equals("lp") && args[1].equalsIgnoreCase("creategroup")) {
            return filter(COLOR_SUGGESTIONS, args[4]);
        }
        if (args.length == 5 && sub.equals("lp") && args[1].equalsIgnoreCase("join")) {
            return filter(List.of("primary"), args[4]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> candidates, String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        return candidates.stream()
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower))
                .collect(Collectors.toList());
    }
}
