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
 * Совместимо с TAB 5.5+ и 6.x (API-сигнатуры совпадают).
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
                return;
            }
            TabPlayer tabPlayer = api.getPlayer(player.getUniqueId());
            TabListFormatManager format = api.getTabListFormatManager();
            if (tabPlayer == null || format == null) {
                return;
            }
            String prefix = formatter.getTabPrefix(player);
            String suffix = formatter.getTabSuffix(player);
            format.setPrefix(tabPlayer, prefix.isEmpty() ? null : prefix);
            format.setName(tabPlayer, formatter.getTabName(player));
            format.setSuffix(tabPlayer, suffix.isEmpty() ? null : suffix);
        } catch (LinkageError | RuntimeException e) {
            warn("TAB API недоступен или несовместим: " + e.getMessage()
                    + ". Используйте TAB 5.5+ / 6.x или настройте плейсхолдеры %chatfmt_name% в TAB.");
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

            // Плейсхолдеры TAB (работают и без PlaceholderAPI)
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_name%", 100, tp -> nameOf(tp));
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_namecolor%", 100, tp -> colorOf(tp));
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_prefix%", 100, tp -> prefixOf(tp));
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_suffix%", 100, tp -> suffixOf(tp));
            api.getPlaceholderManager().registerPlayerPlaceholder("%chatfmt_group%", 100, tp -> groupOf(tp));

            plugin.getLogger().info("TAB обнаружен: цвета ников и префиксы синхронизируются с tablist.");
        } catch (LinkageError | RuntimeException e) {
            warn("Не удалось подключиться к TAB API: " + e.getMessage());
        }
    }

    private String nameOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getTabName(player);
    }

    private String colorOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getTabNameColor(player);
    }

    private String prefixOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getTabPrefix(player);
    }

    private String suffixOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getTabSuffix(player);
    }

    private String groupOf(TabPlayer tp) {
        Player player = Bukkit.getPlayer(tp.getUniqueId());
        return player == null ? "" : formatter.getPlayerGroup(player);
    }

    private void warn(String message) {
        if (!warned) {
            warned = true;
            plugin.getLogger().warning("[ChatFormatter] " + message);
        }
    }
}
