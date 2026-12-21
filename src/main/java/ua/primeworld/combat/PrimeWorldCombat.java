package ua.primeworld.combat;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public final class PrimeWorldCombat extends JavaPlugin implements Listener {
    private static final int MAX_ATTACKERS = 8;
    private final Map<UUID, Long> combatUntil = new HashMap<UUID, Long>();
    private final Map<UUID, BossBar> bars = new HashMap<UUID, BossBar>();
    private final Map<UUID, LinkedHashMap<UUID, Long>> opponents = new HashMap<UUID, LinkedHashMap<UUID, Long>>();
    private final Set<String> allowedCommands = new HashSet<String>();
    private int durationSeconds;

    @Override public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        Bukkit.getPluginManager().registerEvents(this, this);
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new CombatExpansion().register();
            getLogger().info("PlaceholderAPI placeholders registered.");
        } else {
            getLogger().warning("PlaceholderAPI not found; PvP sidebar placeholders are unavailable.");
        }
        new BukkitRunnable() { @Override public void run() { updateCombatBars(); } }.runTaskTimer(this, 0L, 5L);
        getLogger().info("PrimeWorldCombat enabled.");
    }

    @Override public void onDisable() {
        for (BossBar bar : bars.values()) bar.removeAll();
        bars.clear(); combatUntil.clear(); opponents.clear();
    }

    private void loadSettings() {
        durationSeconds = Math.max(1, getConfig().getInt("combat.duration-seconds", 30));
        allowedCommands.clear();
        for (String s : getConfig().getStringList("allowed-commands")) allowedCommands.add(s.toLowerCase(Locale.ROOT));
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("pwcombat")) return false;
        if (!sender.hasPermission("primeworldcombat.admin")) { sender.sendMessage(color("&cУ вас немає дозволу.")); return true; }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig(); loadSettings();
            sender.sendMessage(color(getConfig().getString("messages.reloaded", "&aReloaded.")));
        } else sender.sendMessage(color("&eВикористання: /pwcombat reload"));
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player attacker = getAttackingPlayer(event.getDamager());
        Player victim = (Player) event.getEntity();
        if (attacker == null || attacker.equals(victim)) return;
        tag(attacker);
        tag(victim);
        addOpponent(attacker, victim);
        addOpponent(victim, attacker);
    }

    private void addOpponent(Player player, Player opponent) {
        LinkedHashMap<UUID, Long> list = opponents.get(player.getUniqueId());
        if (list == null) {
            list = new LinkedHashMap<UUID, Long>();
            opponents.put(player.getUniqueId(), list);
        }
        list.put(opponent.getUniqueId(), System.currentTimeMillis() + durationSeconds * 1000L);
    }

    private Player getAttackingPlayer(Entity entity) {
        if (entity instanceof Player) return (Player) entity;
        if (entity instanceof Projectile && ((Projectile) entity).getShooter() instanceof Player)
            return (Player) ((Projectile) entity).getShooter();
        return null;
    }

    private void tag(Player player) {
        long until = System.currentTimeMillis() + durationSeconds * 1000L;
        combatUntil.put(player.getUniqueId(), until);
        if (getConfig().getBoolean("combat.bossbar.enabled", true)) {
            BossBar bar = bars.get(player.getUniqueId());
            if (bar == null) {
                bar = Bukkit.createBossBar("", parseColor(getConfig().getString("combat.bossbar.color", "RED")),
                        parseStyle(getConfig().getString("combat.bossbar.style", "SOLID")));
                bars.put(player.getUniqueId(), bar);
            }
            if (!bar.getPlayers().contains(player)) bar.addPlayer(player);
            updateBar(bar, until);
        }
        player.sendMessage(color(getConfig().getString("messages.tagged", "&cCombat: %time%s").replace("%time%", String.valueOf(durationSeconds))));
    }

    private void updateCombatBars() {
        long now = System.currentTimeMillis();
        for (UUID id : new HashSet<UUID>(combatUntil.keySet())) {
            Long until = combatUntil.get(id);
            Player player = Bukkit.getPlayer(id);
            if (until == null || player == null || now >= until) {
                clearCombat(id);
                if (player != null && until != null && now >= until)
                    player.sendMessage(color(getConfig().getString("messages.expired", "&aВи вийшли з бою.")));
            } else {
                BossBar bar = bars.get(id);
                if (bar != null) updateBar(bar, until);
            }
        }
        for (UUID id : new HashSet<UUID>(opponents.keySet())) {
            LinkedHashMap<UUID, Long> list = opponents.get(id);
            if (list == null) continue;
            Iterator<Map.Entry<UUID, Long>> it = list.entrySet().iterator();
            while (it.hasNext()) if (it.next().getValue() <= now) it.remove();
            if (list.isEmpty()) opponents.remove(id);
        }
    }

    private void updateBar(BossBar bar, long until) {
        long remaining = Math.max(0L, until - System.currentTimeMillis());
        int seconds = (int) Math.ceil(remaining / 1000.0);
        String title = getConfig().getString("combat.bossbar.title", "&cPvP &7| &f%time%s");
        bar.setTitle(color(title.replace("%time%", String.valueOf(seconds))));
        bar.setProgress(Math.max(0.0, Math.min(1.0, remaining / (durationSeconds * 1000.0))));
    }

    private void clearCombat(UUID id) {
        combatUntil.remove(id);
        opponents.remove(id);
        BossBar bar = bars.remove(id);
        if (bar != null) bar.removeAll();
    }

    private boolean isInCombat(Player player) {
        Long until = combatUntil.get(player.getUniqueId());
        return until != null && until > System.currentTimeMillis();
    }

    private String placeholder(Player player, String params) {
        if (params.equalsIgnoreCase("active")) return isInCombat(player) ? "1" : "0";
        if (params.equalsIgnoreCase("time")) {
            Long until = combatUntil.get(player.getUniqueId());
            return until == null ? "0" : String.valueOf(Math.max(0, (int) Math.ceil((until - System.currentTimeMillis()) / 1000.0)));
        }
        LinkedHashMap<UUID, Long> list = opponents.get(player.getUniqueId());
        if (params.equalsIgnoreCase("count")) return String.valueOf(list == null ? 0 : Math.min(MAX_ATTACKERS, list.size()));
        if (list == null) return "";
        List<Map.Entry<UUID, Long>> entries = new ArrayList<Map.Entry<UUID, Long>>(list.entrySet());
        for (int i = 1; i <= MAX_ATTACKERS; i++) {
            String prefix = "attacker_" + i + "_";
            if (!params.startsWith(prefix)) continue;
            int index = i - 1;
            if (index >= entries.size()) return "";
            Map.Entry<UUID, Long> entry = entries.get(index);
            Player opponent = Bukkit.getPlayer(entry.getKey());
            String field = params.substring(prefix.length());
            if (field.equals("name")) return opponent == null ? "" : opponent.getName();
            if (field.equals("hp")) return opponent == null ? "" : String.valueOf(Math.max(0, (int) Math.ceil(opponent.getHealth())));
            if (field.equals("time")) return String.valueOf(Math.max(0, (int) Math.ceil((entry.getValue() - System.currentTimeMillis()) / 1000.0)));
            if (field.equals("line")) return opponent == null ? "" : color("&d▌ &f" + opponent.getName() + " &d" + Math.max(0, (int) Math.ceil(opponent.getHealth())) + " HP");
            return "";
        }
        return "";
    }

    private final class CombatExpansion extends PlaceholderExpansion {
        @Override public String getIdentifier() { return "primeworldcombat"; }
        @Override public String getAuthor() { return "PRIMEWORLD"; }
        @Override public String getVersion() { return getDescription().getVersion(); }
        @Override public boolean persist() { return true; }
        @Override public String onRequest(OfflinePlayer player, String params) {
            if (player == null || !player.isOnline()) return "";
            return placeholder(player.getPlayer(), params.toLowerCase(Locale.ROOT));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!isInCombat(player)) return;
        String commandLine = event.getMessage().substring(1).trim();
        if (commandLine.isEmpty()) return;
        String label = commandLine.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (colon >= 0) label = label.substring(colon + 1);
        if (allowedCommands.contains(label)) return;
        event.setCancelled(true);
        player.sendMessage(color(getConfig().getString("messages.command-blocked", "&cЦю команду не можна використовувати під час бою.")));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!isInCombat(event.getPlayer()) || !getConfig().getBoolean("restrictions.block-ender-chest", true)) return;
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getType() == Material.ENDER_CHEST) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(color(getConfig().getString("messages.ender-chest-blocked", "&cЕндер-скриню не можна відкривати під час бою.")));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (!isInCombat(event.getPlayer()) || !getConfig().getBoolean("restrictions.block-other-teleports", true)) return;
        if (getConfig().getBoolean("restrictions.allow-ender-pearl", true)
                && event.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL) return;
        event.setCancelled(true);
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (isInCombat(player) && getConfig().getBoolean("restrictions.punish-logout", true)) player.setHealth(0.0);
        clearCombat(player.getUniqueId());
        for (LinkedHashMap<UUID, Long> list : opponents.values()) list.remove(player.getUniqueId());
    }

    @EventHandler public void onDeath(PlayerDeathEvent event) { clearCombat(event.getEntity().getUniqueId()); }

    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s); }
    private BarColor parseColor(String s) {
        try { return BarColor.valueOf(s.toUpperCase(Locale.ROOT)); } catch (Exception e) { return BarColor.RED; }
    }
    private BarStyle parseStyle(String s) {
        try { return BarStyle.valueOf(s.toUpperCase(Locale.ROOT)); } catch (Exception e) { return BarStyle.SOLID; }
    }
}