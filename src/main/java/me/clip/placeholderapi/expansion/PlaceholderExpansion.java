package me.clip.placeholderapi.expansion;

import org.bukkit.OfflinePlayer;

/**
 * Compile-time PlaceholderAPI stub only.
 * This package is excluded from the final plugin JAR.
 */
public abstract class PlaceholderExpansion {
    public abstract String getIdentifier();
    public abstract String getAuthor();
    public abstract String getVersion();
    public boolean persist() { return false; }
    public abstract String onRequest(OfflinePlayer player, String params);
    public boolean register() { return true; }
}
