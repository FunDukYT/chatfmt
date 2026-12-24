package ru.funduk.chatformatter;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class JoinQuitListener implements Listener {

    private final Formatter formatter;
    private final ConfigManager config;

    public JoinQuitListener(Formatter formatter, ConfigManager config) {
        this.formatter = formatter;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent event) {
        if (!config.getBoolean("join-quit.enabled")) {
            return;
        }
        String template = config.getString("join-quit.join");
        event.setJoinMessage(template == null || template.isEmpty()
                ? null
                : formatter.formatJoin(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onQuit(PlayerQuitEvent event) {
        if (!config.getBoolean("join-quit.enabled")) {
            return;
        }
        String template = config.getString("join-quit.quit");
        event.setQuitMessage(template == null || template.isEmpty()
                ? null
                : formatter.formatQuit(event.getPlayer()));
    }
}
