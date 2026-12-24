package ru.funduk.chatformatter;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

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
            "help", "reload", "set", "get", "reset", "group", "player", "mode", "list", "preview"
    );
    private static final List<String> GROUP_FIELDS = List.of(
            "prefix", "suffix", "display-name", "name-color", "message-color"
    );
    private static final List<String> PLAYER_ACTIONS = List.of(
            "name-color", "message-color", "reset", "info"
    );

    private final ChatFormatter plugin;
    private final ConfigManager config;
    private final Formatter formatter;
    private final LuckPermsHook luckPerms;
    private final PlayerDataManager playerData;

    public ChatCommand(ChatFormatter plugin, ConfigManager config, Formatter formatter,
                       LuckPermsHook luckPerms, PlayerDataManager playerData) {
        this.plugin = plugin;
        this.config = config;
        this.formatter = formatter;
        this.luckPerms = luckPerms;
        this.playerData = playerData;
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
            case "list" -> handleList(sender);
            case "preview" -> handlePreview(sender, args);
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
        msg(sender, "&7" + path + " &8= &f" + (value == null ? "(не задано)" : ColorUtil.translate(String.valueOf(value))));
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
        applySet(sender, args[1], join(args, 2));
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
        applySet(sender, "groups." + group + "." + field, join(args, 3));
    }

    private void handlePlayer(CommandSender sender, String[] args) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        if (args.length < 3) {
            msg(sender, "&cИспользование: /chatfmt player <Ник|UUID> <name-color|message-color|reset|info> [цвет|none]");
            return;
        }
        String target = args[1];
        UUID uuid = resolvePlayerUuid(target);
        if (uuid == null) {
            msg(sender, "&cИгрок не найден: &e" + target
                    + "&7. Укажите имя игрока, заходившего на сервер, или UUID.");
            return;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        String displayName = offline.getName() == null ? target : offline.getName();
        String action = args[2].toLowerCase(Locale.ROOT);

        if (action.equals("info")) {
            String nameColor = playerData.getColor(uuid, PlayerDataManager.NAME_COLOR);
            String messageColor = playerData.getColor(uuid, PlayerDataManager.MESSAGE_COLOR);
            msg(sender, "&7Игрок: &e" + displayName + " &8(" + uuid + ")");
            msg(sender, "&7name-color: &f" + (nameColor == null ? "(не задано)" : ColorUtil.translate(nameColor)));
            msg(sender, "&7message-color: &f" + (messageColor == null ? "(не задано)" : ColorUtil.translate(messageColor)));
            return;
        }
        if (action.equals("reset") || action.equals("clear")) {
            playerData.clear(uuid);
            msg(sender, "&aПерсональные цвета игрока &e" + displayName + " &aсброшены.");
            return;
        }
        if (!PlayerDataManager.getFields().contains(action)) {
            msg(sender, "&cНеизвестное поле. &7Доступны: name-color, message-color, reset, info");
            return;
        }
        if (args.length < 4) {
            msg(sender, "&cИспользование: /chatfmt player " + displayName + " " + action + " <цвет|none>");
            return;
        }

        String value = unquote(join(args, 3));
        if (!playerData.setColor(uuid, displayName, action, value)) {
            msg(sender, "&cНекорректный цвет: &e" + value
                    + "&7. Примеры: &c&c, &a&a, &#FF5555, &7none (сбросить)");
            return;
        }
        if (value.isEmpty() || value.equalsIgnoreCase("none") || value.equalsIgnoreCase("default")) {
            msg(sender, "&aПерсональный &e" + action + " &aигрока &e" + displayName
                    + " &aудалён (будет использоваться цвет группы/LuckPerms).");
        } else {
            msg(sender, "&aИгроку &e" + displayName + " &aустановлен &e" + action
                    + " &8= &f" + ColorUtil.translate(value));
        }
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

    private void handleList(CommandSender sender) {
        if (!canEdit(sender)) {
            deny(sender);
            return;
        }
        msg(sender, "&b=== Текущие настройки ChatFormatter ===");
        msg(sender, "&7Режим редактирования: &e" + config.getEditMode());
        msg(sender, "&7Формат чата: &f" + ColorUtil.translate(config.getString("format.chat")));
        msg(sender, "&7Вход: &f" + ColorUtil.translate(config.getString("join-quit.join")));
        msg(sender, "&7Выход: &f" + ColorUtil.translate(config.getString("join-quit.quit")));
        Set<String> groups = config.getConfiguredGroups();
        msg(sender, "&7Переопределения групп: &f" + (groups.isEmpty() ? "(нет)" : String.join(", ", groups)));
        Map<UUID, String> players = playerData.getPlayerNames();
        msg(sender, "&7Персональные цвета игроков: &f" + (players.isEmpty() ? "(нет)" : String.join(", ", players.values())));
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
        value = unquote(value);
        ConfigManager.Result result = config.set(path, value);
        switch (result) {
            case OK -> msg(sender, "&aУстановлено: &e" + path + " &8= &f" + ColorUtil.translate(value));
            case UNKNOWN_PATH -> msg(sender, "&cНеизвестный параметр: &e" + path
                    + "&7. Список: /chatfmt get <Tab>");
            case INVALID_VALUE -> msg(sender, "&cНедопустимое значение для &e" + path
                    + "&7. Проверьте тип (true/false, число, OP_ONLY/PERMISSION/CONFIG_ONLY).");
        }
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
        if (canEdit(sender)) {
            msg(sender, "&e/chatfmt set <путь> <значение> &7— изменить параметр");
            msg(sender, "&e/chatfmt get <путь> &7— посмотреть параметр");
            msg(sender, "&e/chatfmt reset <путь> &7— сбросить параметр");
            msg(sender, "&e/chatfmt group <группа> <поле> <значение|none> &7— переопределить данные группы");
            msg(sender, "&e/chatfmt player <Ник> <name-color|message-color|reset|info> [цвет] &7— цвет конкретному игроку");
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
                case "preview" -> filter(Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName).collect(Collectors.toList()), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3 && sub.equals("group")) {
            return filter(GROUP_FIELDS, args[2]);
        }
        if (args.length == 3 && sub.equals("player")) {
            return filter(PLAYER_ACTIONS, args[2]);
        }
        if (args.length == 4 && (sub.equals("group") || sub.equals("player"))) {
            return filter(List.of("none", "", "&c", "&a", "&e", "&b", "&f", "&c&l", "&#FF5555"), args[3]);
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
