package dev.blessings;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** All the gameplay rules live here. A player has two slots; each holds a blessing, a curse or nothing. */
public final class BlessingManager {
    private final BlessingsPlugin plugin;
    private final PlayerData data;
    private final BlessingItems items;
    private final EffectManager effects;
    private final InvisibilityManager invis;

    public BlessingManager(BlessingsPlugin plugin, PlayerData data, BlessingItems items,
                           EffectManager effects, InvisibilityManager invis) {
        this.plugin = plugin;
        this.data = data;
        this.items = items;
        this.effects = effects;
        this.invis = invis;
    }

    // ------------------------------------------------------------------ rules helpers

    /** Rule: the Recklessness curse forbids holding the Vitality blessing. */
    public boolean canHold(Player p, Blessing b) {
        return !(b == Blessing.VITALITY && data.hasCurse(p, Curse.RECKLESSNESS));
    }

    public Blessing randomBlessing(Set<Blessing> excluded) {
        List<Blessing> pool = new ArrayList<>();
        for (Blessing b : Blessing.values()) {
            if (!excluded.contains(b)) pool.add(b);
        }
        return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
    }

    /**
     * Puts a curse into a slot (replacing whatever was there). Enforces the Recklessness/Vitality rule
     * by ejecting a Vitality blessing from the other slot as an item, and resets Bloodthirst's bonus hearts.
     */
    public void placeCurse(Player p, int slot, Curse curse) {
        data.setCurseAt(p, slot, curse);
        if (curse == Curse.BLOODTHIRST) data.setBonusHp(p, 0);
        if (curse == Curse.RECKLESSNESS) {
            int other = PlayerData.otherSlot(slot);
            if (data.get(p, other) == Blessing.VITALITY) {
                data.clear(p, other);
                giveItem(p, items.create(Blessing.VITALITY));
                Msg.bad(p, "Recklessness forbids Vitality - it was removed and returned to you as an item.");
            }
        }
        effects.refresh(p);
    }

    /** Removes every curse the player holds (admin tool). */
    public void removeAllCurses(Player p) {
        for (int slot = 1; slot <= 2; slot++) {
            if (data.getCurseAt(p, slot) != null) data.clear(p, slot);
        }
        effects.refresh(p);
    }

    // ------------------------------------------------------------------ joining

    /** Rule: every player starts with 1 random blessing. */
    public void ensureInitialized(Player p) {
        if (data.isInitialized(p)) {
            effects.refresh(p);
            return;
        }
        data.markInitialized(p);
        Blessing b = randomBlessing(Set.of());
        data.set(p, 1, b);
        effects.refresh(p);
        Msg.good(p, "You start with a random blessing: " + b.label() + " - " + b.description);
        Msg.info(p, "Your blessings are shown above your hotbar. Use /blessings for the menu.");
    }

    // ------------------------------------------------------------------ kills / death / stealing

    /**
     * Called whenever a player kills something.
     * Lifeblood: regeneration for a while. Bloodthirst: a permanent heart per kill, stacking up to the
     * configured cap, until the player dies or the curse is removed.
     */
    public void onKill(Player killer, boolean victimIsPlayer) {
        FileConfiguration cfg = plugin.getConfig();

        if (data.has(killer, Blessing.LIFEBLOOD)) {
            int ticks = cfg.getInt("lifeblood.regen-seconds", 15) * 20;
            int amp = cfg.getInt("lifeblood.regen-amplifier", 0);
            killer.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, ticks, amp, false, true, true));
        }

        if (data.hasCurse(killer, Curse.BLOODTHIRST)
                && (victimIsPlayer || !cfg.getBoolean("bloodthirst.player-kills-only", true))) {
            AttributeInstance max = killer.getAttribute(Attribute.MAX_HEALTH);
            double maxHp = max == null ? 20.0 : max.getValue();
            double cap = cfg.getDouble("bloodthirst.max-hearts", 20.0) * 2.0;
            double perKill = cfg.getDouble("bloodthirst.hearts-per-kill", 1.0) * 2.0;
            double grow = Math.min(perKill, Math.max(0.0, cap - maxHp));
            if (grow > 0) {
                data.setBonusHp(killer, data.getBonusHp(killer) + grow);
                effects.refresh(killer);
                AttributeInstance now = killer.getAttribute(Attribute.MAX_HEALTH);
                double newMax = now == null ? maxHp + grow : now.getValue();
                killer.setHealth(Math.min(killer.getHealth() + grow, newMax));
                Msg.good(killer, Curse.BLOODTHIRST.label() + ": +" + (grow / 2.0) + " heart ("
                        + (int) (newMax / 2.0) + " total). Lost on death.");
            }
        }
    }

    /**
     * Rules: dying loses held blessings; killing a player steals one of their blessings;
     * if the killer can't take it (no empty slot, already held, or Recklessness vs Vitality)
     * it drops as an item instead. Curses stay in their slots and can never be stolen.
     */
    public void handleDeath(Player victim, Player killer) {
        invis.end(victim, false);
        data.setBonusHp(victim, 0);

        List<Blessing> held = data.held(victim); // blessings only - curses are never stolen

        if (killer != null && !killer.equals(victim)) {
            onKill(killer, true);
            if (!held.isEmpty()) {
                Blessing stolen = held.get(ThreadLocalRandom.current().nextInt(held.size()));
                int empty = data.firstEmptySlot(killer);
                if (empty != 0 && !data.has(killer, stolen) && canHold(killer, stolen)) {
                    data.set(killer, empty, stolen);
                    effects.refresh(killer);
                    Msg.good(killer, "You stole " + stolen.label() + " from " + victim.getName() + "!");
                } else {
                    dropBlessingItem(victim.getLocation(), items.create(stolen), true);
                    Msg.info(killer, victim.getName() + "'s " + stolen.label()
                            + " blessing dropped as an item (you can't take it right now).");
                }
            }
        }

        if (!held.isEmpty()) {
            data.clearBlessings(victim);
            Msg.bad(victim, "You died and lost your blessings. Curses remain. Use /blessings reroll to get a new blessing.");
        }
    }

    // ------------------------------------------------------------------ items

    public void dropBlessingItem(Location loc, ItemStack stack, boolean natural) {
        if (loc.getWorld() == null) return;
        Item drop = natural
                ? loc.getWorld().dropItemNaturally(loc, stack)
                : loc.getWorld().dropItem(loc, stack);
        FileConfiguration cfg = plugin.getConfig();
        if (cfg.getBoolean("dropped-blessings.glow", true)) drop.setGlowing(true);
        if (cfg.getBoolean("dropped-blessings.never-despawn", true)) {
            drop.setUnlimitedLifetime(true);
            drop.setInvulnerable(true);
        }
    }

    public void giveItem(Player p, ItemStack stack) {
        Map<Integer, ItemStack> leftover = p.getInventory().addItem(stack);
        for (ItemStack rest : leftover.values()) {
            dropBlessingItem(p.getLocation(), rest, false);
        }
    }

    private void consumeOne(Player p, EquipmentSlot hand) {
        ItemStack held = p.getInventory().getItem(hand);
        if (held == null) return;
        if (held.getAmount() <= 1) {
            p.getInventory().setItem(hand, null);
        } else {
            held.setAmount(held.getAmount() - 1);
        }
    }

    // ------------------------------------------------------------------ withdraw / swap / redeem

    /** Withdraw the blessing in a slot as a tradeable item. Curses can't be withdrawn. */
    public void withdraw(Player p, int slot) {
        Curse curse = data.getCurseAt(p, slot);
        if (curse != null) {
            Msg.bad(p, "Curses can't be withdrawn - reroll slot " + slot + " to get rid of " + curse.displayName + ".");
            return;
        }
        Blessing b = data.get(p, slot);
        if (b == null) {
            Msg.bad(p, "Slot " + slot + " is empty.");
            return;
        }
        data.clear(p, slot);
        giveItem(p, items.create(b));
        effects.refresh(p);
        Msg.good(p, "You withdrew " + b.label() + " from slot " + slot
                + ". Right-click the item to redeem it again.");
    }

    /** Swap whatever is in slot 1 with whatever is in slot 2. */
    public void swapSlots(Player p) {
        if (data.filledCount(p) == 0) {
            Msg.bad(p, "You have nothing to swap.");
            return;
        }
        data.swap(p);
        Msg.good(p, "Swapped your slots.");
    }

    /** Right-clicking a blessing item: fill an empty slot, or open the swap menu when full. */
    public void redeem(Player p, EquipmentSlot hand) {
        Blessing b = items.read(p.getInventory().getItem(hand));
        if (b == null) return;

        if (!canHold(p, b)) {
            Msg.bad(p, "The Recklessness curse stops you from holding " + b.displayName + ".");
            return;
        }
        if (data.has(p, b)) {
            Msg.bad(p, "You already hold " + b.displayName + ".");
            return;
        }
        int empty = data.firstEmptySlot(p);
        if (empty != 0) {
            consumeOne(p, hand);
            data.set(p, empty, b);
            effects.refresh(p);
            Msg.good(p, "You redeemed " + b.label() + " into slot " + empty + ". " + b.description);
            return;
        }
        if (data.held(p).isEmpty()) {
            Msg.bad(p, "Both of your slots hold curses. Reroll one of them first.");
            return;
        }
        SwapMenu.open(p, hand, b, data, items);
    }

    /** Called from the swap menu: replace the blessing in a slot with the held blessing item. */
    public void swapIn(Player p, EquipmentSlot hand, Blessing incoming, int slot) {
        Blessing inHand = items.read(p.getInventory().getItem(hand));
        if (inHand != incoming) {
            Msg.bad(p, "That blessing item is no longer in your hand.");
            return;
        }
        if (!canHold(p, incoming)) {
            Msg.bad(p, "The Recklessness curse stops you from holding " + incoming.displayName + ".");
            return;
        }
        if (data.has(p, incoming)) {
            Msg.bad(p, "You already hold " + incoming.displayName + ".");
            return;
        }
        Curse cursed = data.getCurseAt(p, slot);
        if (cursed != null) {
            Msg.bad(p, "Slot " + slot + " holds the " + cursed.displayName
                    + " curse. Only a reroll removes a curse.");
            return;
        }
        Blessing old = data.get(p, slot);
        consumeOne(p, hand);
        data.set(p, slot, incoming);
        if (old != null) giveItem(p, items.create(old));
        effects.refresh(p);
        Msg.good(p, "Swapped in " + incoming.label() + (old == null ? "." : " (" + old.displayName
                + " was returned to you as an item)."));
    }

    // ------------------------------------------------------------------ reroll

    /**
     * Reroll: replaces whatever is in one slot (blessing or curse) with a new random blessing. There is a
     * (default 3%) chance the new thing is a curse instead. No cooldown.
     *
     * @param slotArg slot to reroll (1 or 2), or 0 to choose automatically (a cursed slot first)
     * @param viaItem true when a Reroll Totem pays for it (skips the optional item cost)
     * @return true if a reroll actually happened
     */
    public boolean reroll(Player p, int slotArg, boolean viaItem) {
        FileConfiguration cfg = plugin.getConfig();

        int slot;
        if (slotArg != 0) {
            if (data.filledCount(p) > 0 && data.isEmpty(p, slotArg)) {
                Msg.bad(p, "Slot " + slotArg + " is empty - reroll a slot that holds a blessing or curse.");
                return false;
            }
            slot = slotArg;
        } else {
            int cursed = data.cursedSlot(p);
            if (cursed != 0) slot = cursed;
            else if (!data.isEmpty(p, 1)) slot = 1;
            else if (!data.isEmpty(p, 2)) slot = 2;
            else slot = 1;
        }

        // Optional item cost (off by default).
        int cost = cfg.getInt("reroll.cost.amount", 0);
        Material costMat = Material.matchMaterial(cfg.getString("reroll.cost.material", "DIAMOND"));
        if (!viaItem && cost > 0 && costMat != null && !p.hasPermission("blessings.reroll.bypass")) {
            if (!p.getInventory().containsAtLeast(new ItemStack(costMat), cost)) {
                Msg.bad(p, "A reroll costs " + cost + " " + costMat.name().toLowerCase().replace('_', ' ') + ".");
                return false;
            }
            p.getInventory().removeItem(new ItemStack(costMat, cost));
        }

        int other = PlayerData.otherSlot(slot);
        Curse lifted = data.getCurseAt(p, slot);
        if (lifted != null) Msg.good(p, "The " + lifted.label() + " curse was lifted.");

        double chance = cfg.getDouble("reroll.curse-chance", 0.03);
        if (ThreadLocalRandom.current().nextDouble() < chance) {
            // Backfire: a curse takes the slot (never one you already hold).
            List<Curse> pool = new ArrayList<>();
            for (Curse c : Curse.values()) {
                if (!data.hasCurse(p, c)) pool.add(c);
            }
            Curse c = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
            placeCurse(p, slot, c);
            Msg.bad(p, "The reroll backfired! Slot " + slot + " is now cursed with " + c.label() + ": " + c.description);
        } else {
            Set<Blessing> excluded = new HashSet<>(data.held(p));
            if (data.getCurseAt(p, other) == Curse.RECKLESSNESS) excluded.add(Blessing.VITALITY);
            Blessing nb = randomBlessing(excluded);
            data.set(p, slot, nb);
            Msg.good(p, "Slot " + slot + " rerolled: " + nb.label() + " - " + nb.description);
        }
        effects.refresh(p);
        return true;
    }

    /** Right-clicking a Reroll Totem: reroll directly, or ask which slot when both slots are filled. */
    public void useRerollItem(Player p, EquipmentSlot hand) {
        if (!items.isReroll(p.getInventory().getItem(hand))) return;
        if (data.filledCount(p) >= 2) {
            RerollMenu.open(p, hand, data, items);
            return;
        }
        if (reroll(p, 0, true)) consumeOne(p, hand);
    }

    /** Called from the reroll menu once a slot was picked. */
    public void rerollWithItem(Player p, EquipmentSlot hand, int slot) {
        if (!items.isReroll(p.getInventory().getItem(hand))) {
            Msg.bad(p, "That Reroll Totem is no longer in your hand.");
            return;
        }
        if (reroll(p, slot, true)) consumeOne(p, hand);
    }

    public void reloadConfig() { plugin.reloadConfig(); }

    public BlessingsPlugin plugin() { return plugin; }

    public PlayerData data() { return data; }
    public BlessingItems items() { return items; }
    public EffectManager effects() { return effects; }
    public InvisibilityManager invis() { return invis; }
}
