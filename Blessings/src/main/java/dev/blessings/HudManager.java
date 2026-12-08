package dev.blessings;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Keeps a one-line display of each player's two slots on their action bar (above the hotbar). */
public final class HudManager {
    private final BlessingsPlugin plugin;
    private final PlayerData data;
    private final InvisibilityManager invis;

    public HudManager(BlessingsPlugin plugin, PlayerData data, InvisibilityManager invis) {
        this.plugin = plugin;
        this.data = data;
        this.invis = invis;
    }

    public void tick() {
        if (!plugin.getConfig().getBoolean("actionbar.enabled", true)) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendActionBar(build(p));
        }
    }

    private Component build(Player p) {
        Component out = Component.empty();
        for (int slot = 1; slot <= 2; slot++) {
            if (slot == 2) out = out.append(Component.text("  |  ", NamedTextColor.DARK_GRAY));
            Curse c = data.getCurseAt(p, slot);
            Blessing b = data.get(p, slot);
            if (c != null) {
                out = out.append(Component.text(c.label(), c.color));
            } else if (b != null) {
                out = out.append(Component.text(b.label(), b.color));
            } else {
                out = out.append(Component.text("— empty —", NamedTextColor.DARK_GRAY));
            }
        }
        if (invis.isActive(p)) {
            out = out.append(Component.text("   (hidden)", NamedTextColor.LIGHT_PURPLE));
        }
        return out;
    }
}
