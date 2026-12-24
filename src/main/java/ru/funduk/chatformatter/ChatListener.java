package ru.funduk.chatformatter;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public final class ChatListener implements Listener {

    private final Formatter formatter;
    private final ConfigManager config;

    public ChatListener(Formatter formatter, ConfigManager config) {
        this.formatter = formatter;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        String formatted = formatter.formatChat(event.getPlayer(), event.getMessage());
        // CraftBukkit применяет String.format(format, displayName, message) к format,
        // поэтому все '%' в готовой строке нужно экранировать как '%%'.
        event.setFormat(formatted.replace("%", "%%"));
    }
}
