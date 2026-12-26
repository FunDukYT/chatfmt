package ru.funduk.chatformatter;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * PlaceholderAPI-расширение для использования настроек ChatFormatter
 * в TAB (groups.yml / users.yml), scoreboard, чате и других плагинах.
 */
public final class ChatFmtExpansion extends PlaceholderExpansion {

    private final JavaPlugin plugin;
    private final Formatter formatter;

    public ChatFmtExpansion(JavaPlugin plugin, Formatter formatter) {
        this.plugin = plugin;
        this.formatter = formatter;
    }

    @Override
    public String getIdentifier() {
        return "chatfmt";
    }

    @Override
    public String getAuthor() {
        return plugin.getDescription().getAuthors().isEmpty()
                ? "FunDuk" : String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onPlaceholderRequest(Player player, String params) {
        if (player == null) {
            return "";
        }
        return switch (params.toLowerCase(java.util.Locale.ROOT)) {
            case "name" -> formatter.getTabName(player);
            case "namecolor" -> formatter.getTabNameColor(player);
            case "prefix" -> formatter.getTabPrefix(player);
            case "suffix" -> formatter.getTabSuffix(player);
            case "group" -> formatter.getPlayerGroup(player);
            case "group_display" -> formatter.getPlayerGroupDisplay(player);
            default -> null;
        };
    }
}
