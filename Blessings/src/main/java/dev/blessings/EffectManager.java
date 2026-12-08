package dev.blessings;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Applies the passive parts of blessings and curses (potion effects and attribute modifiers). */
public final class EffectManager {
    private static final int DURATION = 260; // ticks

    /** Potion types this class owns. Our effects are "ambient" so we can tell them from the player's own. */
    private static final Set<PotionEffectType> MANAGED = Set.of(
            PotionEffectType.SPEED, PotionEffectType.HASTE, PotionEffectType.INVISIBILITY,
            PotionEffectType.FIRE_RESISTANCE, PotionEffectType.WATER_BREATHING,
            PotionEffectType.DOLPHINS_GRACE, PotionEffectType.RESISTANCE, PotionEffectType.LUCK,
            PotionEffectType.STRENGTH, PotionEffectType.WEAKNESS, PotionEffectType.HUNGER,
            PotionEffectType.HERO_OF_THE_VILLAGE);

    private record Eff(PotionEffectType type, int amplifier) {}

    private final PlayerData data;
    private final NamespacedKey vitalityKey;
    private final NamespacedKey longarmEntityKey;
    private final NamespacedKey longarmBlockKey;
    private final NamespacedKey recklessKey;
    private final NamespacedKey bloodthirstKey;

    public EffectManager(BlessingsPlugin plugin, PlayerData data) {
        this.data = data;
        this.vitalityKey = new NamespacedKey(plugin, "vitality");
        this.longarmEntityKey = new NamespacedKey(plugin, "longarm_entity");
        this.longarmBlockKey = new NamespacedKey(plugin, "longarm_block");
        this.recklessKey = new NamespacedKey(plugin, "recklessness");
        this.bloodthirstKey = new NamespacedKey(plugin, "bloodthirst");
    }

    public void refreshAll() {
        for (Player p : Bukkit.getOnlinePlayers()) refresh(p);
    }

    public void refresh(Player p) {
        if (!p.isOnline() || p.isDead()) return;
        apply(p, data.held(p), data.curses(p));
    }

    /** Removes everything this plugin applied (used on shutdown). */
    public void clear(Player p) {
        apply(p, List.of(), List.of());
    }

    private static void want(Map<PotionEffectType, Eff> map, PotionEffectType type, int amplifier) {
        Eff current = map.get(type);
        if (current == null || current.amplifier() < amplifier) map.put(type, new Eff(type, amplifier));
    }

    private void apply(Player p, List<Blessing> held, List<Curse> curses) {
        // ---- potion effects (highest amplifier wins when a blessing and a curse overlap) ----
        Map<PotionEffectType, Eff> wanted = new LinkedHashMap<>();
        for (Blessing b : held) {
            switch (b) {
                case SWIFTNESS -> want(wanted, PotionEffectType.SPEED, 0);
                case PROSPECTOR -> {
                    want(wanted, PotionEffectType.HASTE, 0);
                    want(wanted, PotionEffectType.HERO_OF_THE_VILLAGE, 0);        // Hero of the Village I
                }
                case PHANTOM -> want(wanted, PotionEffectType.INVISIBILITY, 0);
                case FIRE_WALKER -> want(wanted, PotionEffectType.FIRE_RESISTANCE, 0);
                case SEA_BORN -> {
                    want(wanted, PotionEffectType.WATER_BREATHING, 0);
                    want(wanted, PotionEffectType.DOLPHINS_GRACE, 0);
                }
                case RESILIENCE -> want(wanted, PotionEffectType.RESISTANCE, 0);   // Resistance I
                case BERSERKER -> want(wanted, PotionEffectType.STRENGTH, 1);      // Strength II
                case FORTUNE -> want(wanted, PotionEffectType.LUCK, 1);            // Luck II
                default -> { }
            }
        }
        for (Curse curse : curses) {
            switch (curse) {
                case RECKLESSNESS -> want(wanted, PotionEffectType.STRENGTH, 2);   // Strength III
                case FAMINE -> {
                    want(wanted, PotionEffectType.HUNGER, 0);
                    want(wanted, PotionEffectType.SPEED, 2);                         // Speed III
                }
                case BLOODTHIRST -> want(wanted, PotionEffectType.WEAKNESS, 0);    // Weakness I
            }
        }

        // Remove stale effects that we applied earlier (ambient + short duration marks ours).
        for (PotionEffect active : p.getActivePotionEffects()) {
            PotionEffectType type = active.getType();
            if (!MANAGED.contains(type)) continue;
            if (!active.isAmbient() || active.getDuration() > DURATION) continue;
            if (!wanted.containsKey(type)) p.removePotionEffect(type);
        }
        for (Eff e : wanted.values()) {
            PotionEffect current = p.getPotionEffect(e.type());
            // Don't overwrite a player's own (non-ambient) equal-or-better effect.
            if (current != null && !current.isAmbient() && current.getAmplifier() >= e.amplifier()) continue;
            p.addPotionEffect(new PotionEffect(e.type(), DURATION, e.amplifier(), true, false, true));
        }

        // ---- Bloodthirst bonus health only exists while the curse is active ----
        boolean bloodthirst = curses.contains(Curse.BLOODTHIRST);
        if (!bloodthirst && data.getBonusHp(p) > 0) data.setBonusHp(p, 0);
        double bonus = bloodthirst ? data.getBonusHp(p) : 0.0;

        // ---- attribute modifiers ----
        setModifier(p, Attribute.MAX_HEALTH, vitalityKey, 6.0, held.contains(Blessing.VITALITY));      // +3 hearts
        setModifier(p, Attribute.MAX_HEALTH, recklessKey, -6.0, curses.contains(Curse.RECKLESSNESS));          // -3 hearts
        setModifier(p, Attribute.MAX_HEALTH, bloodthirstKey, bonus, bonus > 0);
        boolean longarm = held.contains(Blessing.LONGARM);
        setModifier(p, Attribute.ENTITY_INTERACTION_RANGE, longarmEntityKey, 1.0, longarm);
        setModifier(p, Attribute.BLOCK_INTERACTION_RANGE, longarmBlockKey, 1.0, longarm);

        AttributeInstance maxHealth = p.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null && p.getHealth() > maxHealth.getValue()) {
            p.setHealth(maxHealth.getValue());
        }
    }

    private void setModifier(Player p, Attribute attribute, NamespacedKey key, double amount, boolean on) {
        AttributeInstance inst = p.getAttribute(attribute);
        if (inst == null) return;

        AttributeModifier existing = null;
        for (AttributeModifier m : inst.getModifiers()) {
            if (m.getKey().equals(key)) { existing = m; break; }
        }
        if (existing != null && (!on || existing.getAmount() != amount)) {
            inst.removeModifier(existing);
            existing = null;
        }
        if (on && existing == null) {
            // Transient: never saved to the player file, so nothing sticks if the plugin is removed.
            inst.addTransientModifier(new AttributeModifier(
                    key, amount, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
    }
}
