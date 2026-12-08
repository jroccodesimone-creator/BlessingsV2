package dev.blessings;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

/** The 12 blessings. */
public enum Blessing {
    SWIFTNESS("Swiftness", NamedTextColor.AQUA, Material.AMETHYST_SHARD, "⚡",
            "Permanent Speed I."),
    PROSPECTOR("Prospector", NamedTextColor.YELLOW, Material.ECHO_SHARD, "⚒",
            "Permanent Haste I and Hero of the Village I."),
    LEAPER("Leaper", NamedTextColor.GREEN, Material.FEATHER, "☁",
            "You take no fall damage."),
    PHANTOM("Phantom", NamedTextColor.DARK_PURPLE, Material.PHANTOM_MEMBRANE, "☽",
            "Permanent invisibility. Below 5 hearts you vanish completely (armor and held items too) for 15s, 2 min cooldown."),
    FIRE_WALKER("Fire Walker", NamedTextColor.GOLD, Material.MAGMA_CREAM, "♨",
            "Permanent Fire Resistance."),
    SEA_BORN("Sea Born", NamedTextColor.DARK_AQUA, Material.HEART_OF_THE_SEA, "≈",
            "Water Breathing and Dolphin's Grace."),
    VITALITY("Vitality", NamedTextColor.RED, Material.GHAST_TEAR, "❤",
            "+3 hearts of max health. Cannot be held with the Recklessness curse."),
    LIFEBLOOD("Lifeblood", NamedTextColor.LIGHT_PURPLE, Material.BREEZE_ROD, "✚",
            "Regeneration for 15 seconds after every kill."),
    RESILIENCE("Resilience", NamedTextColor.GRAY, Material.IRON_NUGGET, "❖",
            "Permanent Resistance I."),
    BERSERKER("Berserker", NamedTextColor.DARK_RED, Material.DISC_FRAGMENT_5, "⚔",
            "Permanent Strength II."),
    LONGARM("Longarm", NamedTextColor.GOLD, Material.SPYGLASS, "➤",
            "+1 block of reach for attacking and interacting."),
    FORTUNE("Fortune", NamedTextColor.GREEN, Material.GOLD_NUGGET, "☘",
            "Permanent Luck II for better loot and fishing.");

    public final String id;
    public final String displayName;
    public final NamedTextColor color;
    public final Material material;
    public final String icon;
    public final String description;

    Blessing(String displayName, NamedTextColor color, Material material, String icon, String description) {
        this.id = name().toLowerCase();
        this.displayName = displayName;
        this.color = color;
        this.material = material;
        this.icon = icon;
        this.description = description;
    }

    /** "icon Name" */
    public String label() {
        return icon + " " + displayName;
    }

    public static Blessing fromId(String id) {
        if (id == null) return null;
        for (Blessing b : values()) {
            if (b.id.equalsIgnoreCase(id)) return b;
        }
        return null;
    }
}
