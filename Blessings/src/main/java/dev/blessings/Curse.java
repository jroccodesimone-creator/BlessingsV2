package dev.blessings;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

/**
 * The 3 curses. Each trades something away for a strong upside.
 * Curses cannot be stolen, survive death, and are only removed by rerolling.
 */
public enum Curse {
    RECKLESSNESS("Recklessness", NamedTextColor.DARK_RED, Material.TNT, "☠",
            "-3 hearts but permanent Strength III. You cannot hold the Vitality blessing."),
    FAMINE("Famine", NamedTextColor.DARK_GREEN, Material.ROTTEN_FLESH, "☹",
            "Permanent Hunger but permanent Speed III."),
    BLOODTHIRST("Bloodthirst", NamedTextColor.DARK_PURPLE, Material.FERMENTED_SPIDER_EYE, "♦",
            "Permanent Weakness I, but every kill grants a permanent heart (stacking up to 20 hearts) until you die or the curse is removed.");

    public final String id;
    public final String displayName;
    public final NamedTextColor color;
    public final Material material;
    public final String icon;
    public final String description;

    Curse(String displayName, NamedTextColor color, Material material, String icon, String description) {
        this.id = name().toLowerCase();
        this.displayName = displayName;
        this.color = color;
        this.material = material;
        this.icon = icon;
        this.description = description;
    }

    public String label() {
        return icon + " " + displayName;
    }

    public static Curse fromId(String id) {
        if (id == null) return null;
        for (Curse c : values()) {
            if (c.id.equalsIgnoreCase(id)) return c;
        }
        return null;
    }
}
