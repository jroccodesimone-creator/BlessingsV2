package dev.blessings;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Phantom's "full invisibility". The Phantom blessing already gives permanent invisibility via a
 * potion effect (which still shows armor and held items). When a Phantom player drops below the
 * configured health threshold, this class additionally hides every equipment slot from other players
 * (client-side only, the real inventory is never touched) and hides the name tag, for a limited time.
 */
public final class InvisibilityManager {
    private static final String TEAM_NAME = "bl_phantom";
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.HAND, EquipmentSlot.OFF_HAND
    };

    private final BlessingsPlugin plugin;
    private final PlayerData data;
    private final Map<UUID, Long> activeUntil = new HashMap<>();
    private boolean warned;

    public InvisibilityManager(BlessingsPlugin plugin, PlayerData data) {
        this.plugin = plugin;
        this.data = data;
    }

    public boolean isActive(Player p) {
        return activeUntil.containsKey(p.getUniqueId());
    }

    /** Runs every couple of ticks. */
    public void tick() {
        FileConfiguration cfg = plugin.getConfig();
        double threshold = cfg.getDouble("phantom.threshold-hearts", 5.0) * 2.0;
        long now = System.currentTimeMillis();

        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean phantom = data.has(p, Blessing.PHANTOM);
            Long until = activeUntil.get(p.getUniqueId());

            if (until != null) {
                if (!phantom || p.isDead() || now >= until) {
                    end(p, true);
                } else {
                    hideEquipment(p); // re-send often: the server re-syncs real gear on many events
                }
            } else if (phantom && !p.isDead() && p.getHealth() < threshold
                    && now >= data.getPhantomReady(p)) {
                start(p, cfg, true);
            }
        }
    }

    /** Admin test: start full invisibility right now, ignoring health and cooldown. */
    public boolean test(Player p) {
        if (!data.has(p, Blessing.PHANTOM)) return false;
        if (isActive(p)) end(p, false);
        start(p, plugin.getConfig(), false);
        return true;
    }

    private void start(Player p, FileConfiguration cfg, boolean applyCooldown) {
        long now = System.currentTimeMillis();
        long durationMs = cfg.getLong("phantom.duration-seconds", 15) * 1000L;
        long cooldownMs = cfg.getLong("phantom.cooldown-seconds", 120) * 1000L;
        activeUntil.put(p.getUniqueId(), now + durationMs);
        if (applyCooldown) data.setPhantomReady(p, now + cooldownMs);
        hideName(p);
        hideEquipment(p);
        Msg.good(p, Blessing.PHANTOM.label() + ": you are fully invisible for "
                + (durationMs / 1000) + "s, armor included.");
    }

    /** Ends full invisibility and restores equipment for everyone who was fooled. */
    public void end(Player p, boolean notify) {
        if (activeUntil.remove(p.getUniqueId()) == null) return;
        showName(p);
        restoreEquipment(p);
        if (notify && p.isOnline()) {
            long ready = data.getPhantomReady(p) - System.currentTimeMillis();
            Msg.info(p, "Full invisibility ended. Ready again in " + Math.max(0, ready / 1000) + "s.");
        }
    }

    /** Removes the name-tag team if a crash left it behind with players still in it. */
    public void cleanupStale() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        Team t = sb.getTeam(TEAM_NAME);
        if (t != null) t.unregister();
    }

    public void endAll() {
        for (Player p : Bukkit.getOnlinePlayers()) end(p, false);
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        Team t = sb.getTeam(TEAM_NAME);
        if (t != null) t.unregister();
    }

    // ------------------------------------------------------------------ equipment

    /** Sends fake equipment to one viewer. Logs once (instead of spamming) if the server rejects it. */
    private void send(Player viewer, Player p, Map<EquipmentSlot, ItemStack> contents) {
        try {
            viewer.sendEquipmentChange(p, contents);
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                plugin.getLogger().warning("Phantom: could not change equipment shown to " + viewer.getName()
                        + ": " + t);
            }
        }
    }

    private void hideEquipment(Player p) {
        Map<EquipmentSlot, ItemStack> empty = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot s : SLOTS) empty.put(s, new ItemStack(Material.AIR));
        for (Player viewer : p.getWorld().getPlayers()) {
            if (viewer.equals(p)) continue;
            send(viewer, p, empty);
        }
    }

    private void restoreEquipment(Player p) {
        Map<EquipmentSlot, ItemStack> real = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot s : SLOTS) {
            ItemStack it = p.getInventory().getItem(s);
            real.put(s, it == null ? new ItemStack(Material.AIR) : it);
        }
        for (Player viewer : p.getWorld().getPlayers()) {
            if (viewer.equals(p)) continue;
            send(viewer, p, real);
        }
    }

    // ------------------------------------------------------------------ name tag

    private void hideName(Player p) {
        if (!plugin.getConfig().getBoolean("phantom.hide-nametag", true)) return;
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        if (sb.getEntryTeam(p.getName()) != null) return; // already on another team: leave it alone
        Team t = sb.getTeam(TEAM_NAME);
        if (t == null) {
            t = sb.registerNewTeam(TEAM_NAME);
            t.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
        }
        t.addEntry(p.getName());
    }

    private void showName(Player p) {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        Team t = sb.getTeam(TEAM_NAME);
        if (t != null && t.hasEntry(p.getName())) t.removeEntry(p.getName());
    }
}
