package me.clip.placeholderapi.expansion;

import org.bukkit.OfflinePlayer;

/**
 * Compile-time API stub only. This class is excluded from the final JAR.
 * At runtime the real class is supplied by the PlaceholderAPI plugin.
 */
public abstract class PlaceholderExpansion {
    public abstract String getIdentifier();
    public abstract String getAuthor();
    public abstract String getVersion();
    public boolean persist() { return false; }
    public abstract String onRequest(OfflinePlayer player, String params);
}
