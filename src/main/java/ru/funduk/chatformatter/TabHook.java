package ru.funduk.chatformatter;

import me.neznamy.tab.api.TabAPI;
import me.neznamy.tab.api.TabPlayer;
import me.neznamy.tab.api.event.EventHandler;
import me.neznamy.tab.api.event.player.PlayerLoadEvent;
import me.neznamy.tab.api.event.plugin.TabLoadEvent;
import me.neznamy.tab.api.tablist.TabListFormatManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Интеграция с TAB (NEZNAMY): передаёт цвета ников, префиксы и суффиксы
 * в tablist через TabListFormatManager и регистрирует плейсхолдеры TAB.
 * PlaceholderAPI не требуется. Совместимо с TAB 5.5+ и 6.x.
 *
 * Инициализация отложенная (tryInit): не зависит от порядка включения плагинов,
 * поэтому работает, даже если TAB загружается после ChatFormatter.
 */
public final class TabHook {

    private final JavaPlugin plugin;
    private final Formatter formatter;
    private final boolean configured;
    private volatile boolean initialized;
    private boolean warnedFormat;
    private boolean warnedApi;

    public TabHook(JavaPlugin plugin, Formatter formatter, ConfigManager config) {
        this.plugin = plugin;
        this.formatter = formatter;
        this.configured = config.getBoolean("settings.tab-integration");
        tryInit();
    }

    /** TAB установлен и интеграция разрешена в конфиге. */
    public boolean isEnabled() {
        return configured && Bukkit.getPluginManager().isPluginEnabled("TAB");
    }

    /** TAB API успешно подключён (плейсхолдеры и слушатели зарегистрированы). */
    public boolean isInitialized() {
        return initialized;
    }

    /** Повторно вызывается до тех пор, пока TAB не будет включён. */
    public boolean tryInit() {
        if (!configured || initialized || !Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            return false;
        }
        try {
            TabAPI api = TabAPI.getInstance();
            if (api == null) {
                return false;
            }
            api.getEventBus().register(PlayerLoadEvent.class, (EventHandler<PlayerLoadEvent>) event -> {
                Player player = Bukkit.getPlayer(event.getPlayer().getUniqueId());
                if (player != null) {
                    apply(player);
                }
            });
            api.getEventBus().register(TabLoadEvent.class, (EventHandler<TabLoadEvent>) event -> applyAll());

            // Нативные плейсхолдеры TAB (работают без PlaceholderAPI)
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_name%", 100, tp -> rawNameOf(tp));
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_namecolor%", 100, tp -> rawColorOf(tp));
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_prefix%", 100, tp -> rawPrefixOf(tp));
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_suffix%", 100, tp -> rawSuffixOf(tp));
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_group%", 100, tp -> groupOf(tp));

            initialized = true;
            plugin.getLogger().info("TAB обнаружен: цвета ников и префиксы синхронизируются с tablist.");
            applyAll();
            return true;
        } catch (LinkageError | RuntimeException e) {
            warnApi("Не удалось подключиться к TAB API: " + e.getMessage()
                    + ". Используйте TAB 5.5+ / 6.x.");
            return false;
        }
    }

    public void apply(Player player) {
        if (!configured) {
            return;
        }
        tryInit();
        if (!initialized) {
            return;
        }
        try {
            TabAPI api = TabAPI.getInstance();
            if (api == null) {
                return;
            }
            TabPlayer tabPlayer = api.getPlayer(player.getUniqueId());
            TabListFormatManager format = api.getTabListFormatManager();
            if (format == null) {
                warnFormat("TAB: tablist-name-formatting отключён в plugins/TAB/config.yml — "
                        + "включите tablist-name-formatting.enabled: true.");
                return;
            }
            if (tabPlayer == null) {
                return; // TAB ещё не загрузил игрока; повторное применение запланировано по таймеру
            }
            String prefix = formatter.getTabPrefixRaw(player);
            String suffix = formatter.getTabSuffixRaw(player);
            format.setPrefix(tabPlayer, prefix.isEmpty() ? null : prefix);
            format.setName(tabPlayer, formatter.getTabNameRaw(player));
            format.setSuffix(tabPlayer, suffix.isEmpty() ? null : suffix);
        } catch (LinkageError | RuntimeException e) {
            warnApi("TAB API недоступен или несовместим: " + e.getMessage());
        }
    }

    public void applyAll() {
        if (!configured) {
            return;
        }
        tryInit();
        if (!initialized) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    /** Диагностика для /chatfmt tabinfo. */
    public String describe(Player player) {
        if (!configured) {
            return "интеграция выключена (settings.tab-integration: false)";
        }
        if (!isEnabled()) {
            return "плагин TAB не обнаружен (проверьте /plugins; для подключения нужен TAB 5.5+ / 6.x)";
        }
        tryInit();
        if (!initialized) {
            return "TAB установлен, но не удалось подключиться к TabAPI (см. логи сервера)";
        }
        try {
            TabAPI api = TabAPI.getInstance();
            TabListFormatManager format = api.getTabListFormatManager();
            TabPlayer tabPlayer = player == null ? null : api.getPlayer(player.getUniqueId());
            String state = "TabAPI: ок, tablist-name-formatting: "
                    + (format == null ? "ОТКЛЮЧЁН (включите в plugins/TAB/config.yml)" : "включён")
                    + (player == null ? "" : ", TabPlayer: " + (tabPlayer == null ? "не загружен" : "загружен"));
            if (player != null && format != null && tabPlayer != null) {
                state += "\n&7  TAB custom name: &f" + safe(format.getCustomName(tabPlayer))
                        + "&7, prefix: &f" + safe(format.getCustomPrefix(tabPlayer))
                        + "&7, suffix: &f" + safe(format.getCustomSuffix(tabPlayer));
            }
            if (player != null) {
                state += "\n&7  ChatFormatter name: &f" + safe(formatter.getTabNameRaw(player))
                        + "&7, prefix: &f" + safe(formatter.getTabPrefixRaw(player));
            }
            return state;
        } catch (LinkageError | RuntimeException e) {
            return "ошибка TAB API: " + e.getMessage();
        }
    }

    private String rawNameOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getTabNameRaw(player);
    }

    private String rawColorOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getTabNameColorRaw(player);
    }

    private String rawPrefixOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getTabPrefixRaw(player);
    }

    private String rawSuffixOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getTabSuffixRaw(player);
    }

    private String groupOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getPlayerGroup(player);
    }

    private static String safe(String value) {
        return value == null || value.isEmpty() ? "(пусто)" : value.replace("&", "&&");
    }

    private void warnFormat(String message) {
        if (!warnedFormat) {
            warnedFormat = true;
            plugin.getLogger().warning("[ChatFormatter] " + message);
        }
    }

    private void warnApi(String message) {
        if (!warnedApi) {
            warnedApi = true;
            plugin.getLogger().warning("[ChatFormatter] " + message);
        }
    }
}
