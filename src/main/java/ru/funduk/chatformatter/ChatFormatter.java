package ru.funduk.chatformatter;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class ChatFormatter extends JavaPlugin {

    private ConfigManager config;
    private LuckPermsHook luckPerms;
    private PlayerDataManager playerData;
    private Formatter formatter;

    @Override
    public void onEnable() {
        config = new ConfigManager(this);
        config.load();

        playerData = new PlayerDataManager(this);
        playerData.load();

        luckPerms = new LuckPermsHook(this);
        boolean papi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        formatter = new Formatter(config, luckPerms, playerData, papi);

        Bukkit.getPluginManager().registerEvents(new ChatListener(formatter, config), this);
        Bukkit.getPluginManager().registerEvents(new JoinQuitListener(formatter, config), this);

        ChatCommand command = new ChatCommand(this, config, formatter, luckPerms, playerData);
        if (getCommand("chatfmt") == null) {
            getLogger().severe("Команда chatfmt не зарегистрирована в plugin.yml!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getCommand("chatfmt").setExecutor(command);
        getCommand("chatfmt").setTabCompleter(command);

        getLogger().info("ChatFormatter v" + getDescription().getVersion() + " включён. "
                + "Режим редактирования: " + config.getEditMode()
                + ", LuckPerms: " + (luckPerms.isAvailable() ? "да" : "нет")
                + ", PlaceholderAPI: " + (papi ? "да" : "нет"));
    }

    public void reloadConfigNow() {
        config.reload();
    }

    public ConfigManager getConfigManager() {
        return config;
    }
}
