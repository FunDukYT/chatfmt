package ru.funduk.chatformatter;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public final class ChatFormatter extends JavaPlugin implements Listener {

    private ConfigManager config;
    private LuckPermsHook luckPerms;
    private PlayerDataManager playerData;
    private Formatter formatter;
    private TabHook tabHook;

    @Override
    public void onEnable() {
        config = new ConfigManager(this);
        config.load();

        playerData = new PlayerDataManager(this);
        playerData.load();

        luckPerms = new LuckPermsHook(this);
        boolean papi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        formatter = new Formatter(config, luckPerms, playerData, papi);
        tabHook = new TabHook(this, formatter, config);

        if (papi) {
            new ChatFmtExpansion(this, formatter).register();
        }

        Bukkit.getPluginManager().registerEvents(new ChatListener(formatter, config), this);
        Bukkit.getPluginManager().registerEvents(new JoinQuitListener(formatter, config), this);
        Bukkit.getPluginManager().registerEvents(this, this);

        ChatCommand command = new ChatCommand(this, config, formatter, luckPerms, playerData, tabHook);
        if (getCommand("chatfmt") == null) {
            getLogger().severe("Команда chatfmt не зарегистрирована в plugin.yml!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getCommand("chatfmt").setExecutor(command);
        getCommand("chatfmt").setTabCompleter(command);

        // TAB может включаться после ChatFormatter — повторяем подключение, пока оно не удастся
        if (config.getBoolean("settings.tab-integration")) {
            new BukkitRunnable() {
                private int attempts;
                @Override
                public void run() {
                    if (tabHook.tryInit() || ++attempts >= 600) {
                        cancel();
                    }
                }
            }.runTaskTimer(this, 20L, 20L);
        }

        getLogger().info("ChatFormatter v" + getDescription().getVersion() + " включён. "
                + "Режим редактирования: " + config.getEditMode()
                + ", LuckPerms: " + (luckPerms.isAvailable() ? "да" : "нет")
                + ", PlaceholderAPI: " + (papi ? "да" : "нет")
                + ", TAB: " + (tabHook.isInitialized() ? "подключён" : "ожидание загрузки"));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        // TAB и LuckPerms загружают игрока асинхронно — применяем несколько раз с задержкой
        Player player = event.getPlayer();
        tabHook.tryInit();
        for (long delay : new long[]{10L, 40L, 100L}) {
            Bukkit.getScheduler().runTaskLater(this, () -> tabHook.apply(player), delay);
        }
    }

    public void reloadConfigNow() {
        config.reload();
        playerData.load();
        tabHook.tryInit();
        tabHook.applyAll();
    }

    public ConfigManager getConfigManager() {
        return config;
    }

    public TabHook getTabHook() {
        return tabHook;
    }
}
