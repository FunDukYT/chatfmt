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
 */
public final class TabHook {

    private final JavaPlugin plugin;
    private final Formatter formatter;
    private final boolean enabled;
    private boolean warned;

    public TabHook(JavaPlugin plugin, Formatter formatter, ConfigManager config) {
        this.plugin = plugin;
        this.formatter = formatter;
        this.enabled = config.getBoolean("settings.tab-integration")
                && Bukkit.getPluginManager().isPluginEnabled("TAB");
        if (enabled) {
            register();
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void apply(Player player) {
        if (!enabled) {
            return;
        }
        try {
            TabAPI api = TabAPI.getInstance();
            if (api == null) {
                warn("TAB установлен, но TabAPI не инициализирован.");
                return;
            }
            TabPlayer tabPlayer = api.getPlayer(player.getUniqueId());
            TabListFormatManager format = api.getTabListFormatManager();
            if (format == null) {
                warn("TAB: tablist-name-formatting отключён в plugins/TAB/config.yml — "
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
            warn("TAB API недоступен или несовместим: " + e.getMessage()
                    + ". Используйте TAB 5.5+ / 6.x или настройте %chatfmt_name% в TAB.");
        }
    }

    public void applyAll() {
        if (!enabled) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    /** Диагностика для /chatfmt tabinfo. */
    public String describe(Player player) {
        if (!enabled) {
            return "интеграция выключена (TAB не установлен или settings.tab-integration: false)";
        }
        try {
            TabAPI api = TabAPI.getInstance();
            if (api == null) {
                return "TabAPI = null";
            }
            TabListFormatManager format = api.getTabListFormatManager();
            TabPlayer tabPlayer = player == null ? null : api.getPlayer(player.getUniqueId());
            String state = "TabAPI: ок, tablist-name-formatting: "
                    + (format == null ? "ОТКЛЮЧЁН" : "включён")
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

    private void register() {
        try {
            TabAPI api = TabAPI.getInstance();
            if (api == null) {
                warn("TAB установлен, но TabAPI ещё не инициализирован.");
                return;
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

            plugin.getLogger().info("TAB обнаружен: цвета ников и префиксы синхронизируются с tablist.");
        } catch (LinkageError | RuntimeException e) {
            warn("Не удалось подключиться к TAB API: " + e.getMessage());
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

    private void warn(String message) {
        if (!warned) {
            warned = true;
            plugin.getLogger().warning("[ChatFormatter] " + message);
        }
    }
}
