package dev.blessings;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Stores each player's two slots and counters in their persistent data container, so everything
 * survives restarts without any extra files. A slot holds either a blessing, a curse, or nothing.
 */
public final class PlayerData {
    private static final String NONE = "none";

    private final NamespacedKey slot1Key;
    private final NamespacedKey slot2Key;
    private final NamespacedKey initKey;
    private final NamespacedKey bonusKey;
    private final NamespacedKey phantomReadyKey;

    public PlayerData(BlessingsPlugin plugin) {
        this.slot1Key = new NamespacedKey(plugin, "slot1");
        this.slot2Key = new NamespacedKey(plugin, "slot2");
        this.initKey = new NamespacedKey(plugin, "initialized");
        this.bonusKey = new NamespacedKey(plugin, "bloodthirst_bonus");
        this.phantomReadyKey = new NamespacedKey(plugin, "phantom_ready");
    }

    private NamespacedKey slotKey(int slot) {
        return slot == 1 ? slot1Key : slot2Key;
    }

    private String raw(Player p, int slot) {
        String v = p.getPersistentDataContainer().get(slotKey(slot), PersistentDataType.STRING);
        return v == null ? NONE : v;
    }

    private void write(Player p, int slot, String value) {
        p.getPersistentDataContainer().set(slotKey(slot), PersistentDataType.STRING, value);
    }

    public static int otherSlot(int slot) {
        return slot == 1 ? 2 : 1;
    }

    // ------------------------------------------------------------------ slot contents

    /** The blessing in a slot, or null if the slot is empty or holds a curse. @param slot 1 or 2 */
    public Blessing get(Player p, int slot) {
        return Blessing.fromId(raw(p, slot));
    }

    /** The curse in a slot, or null if the slot is empty or holds a blessing. @param slot 1 or 2 */
    public Curse getCurseAt(Player p, int slot) {
        return Curse.fromId(raw(p, slot));
    }

    public boolean isEmpty(Player p, int slot) {
        return get(p, slot) == null && getCurseAt(p, slot) == null;
    }

    /** Puts a blessing in a slot (null empties it). */
    public void set(Player p, int slot, Blessing b) {
        write(p, slot, b == null ? NONE : b.id);
    }

    /** Puts a curse in a slot (null empties it). */
    public void setCurseAt(Player p, int slot, Curse c) {
        write(p, slot, c == null ? NONE : c.id);
    }

    public void clear(Player p, int slot) {
        write(p, slot, NONE);
    }

    /** Swaps whatever is in slot 1 with whatever is in slot 2. */
    public void swap(Player p) {
        String a = raw(p, 1);
        String b = raw(p, 2);
        write(p, 1, b);
        write(p, 2, a);
    }

    // ------------------------------------------------------------------ queries

    /** Held blessings in slot order (0-2 entries). Curses are not included. */
    public List<Blessing> held(Player p) {
        List<Blessing> list = new ArrayList<>(2);
        for (int s = 1; s <= 2; s++) {
            Blessing b = get(p, s);
            if (b != null) list.add(b);
        }
        return list;
    }

    /** Held curses in slot order (0-2 entries). */
    public List<Curse> curses(Player p) {
        List<Curse> list = new ArrayList<>(2);
        for (int s = 1; s <= 2; s++) {
            Curse c = getCurseAt(p, s);
            if (c != null) list.add(c);
        }
        return list;
    }

    public boolean has(Player p, Blessing b) {
        return get(p, 1) == b || get(p, 2) == b;
    }

    public boolean hasCurse(Player p, Curse c) {
        return getCurseAt(p, 1) == c || getCurseAt(p, 2) == c;
    }

    /** Number of slots that hold something (blessing or curse). */
    public int filledCount(Player p) {
        return (isEmpty(p, 1) ? 0 : 1) + (isEmpty(p, 2) ? 0 : 1);
    }

    /** @return the first slot holding a curse, or 0 if there is none */
    public int cursedSlot(Player p) {
        if (getCurseAt(p, 1) != null) return 1;
        if (getCurseAt(p, 2) != null) return 2;
        return 0;
    }

    /** @return 1 or 2 for the first empty slot, or 0 if both are full */
    public int firstEmptySlot(Player p) {
        if (isEmpty(p, 1)) return 1;
        if (isEmpty(p, 2)) return 2;
        return 0;
    }

    /** Empties every slot that holds a blessing. Curses stay put. */
    public void clearBlessings(Player p) {
        for (int s = 1; s <= 2; s++) {
            if (get(p, s) != null) clear(p, s);
        }
    }

    // ------------------------------------------------------------------ counters

    public boolean isInitialized(Player p) {
        return p.getPersistentDataContainer().has(initKey, PersistentDataType.BYTE);
    }

    public void markInitialized(Player p) {
        p.getPersistentDataContainer().set(initKey, PersistentDataType.BYTE, (byte) 1);
    }

    /** Extra max health (in half-hearts) earned through Bloodthirst kills. */
    public double getBonusHp(Player p) {
        Double v = p.getPersistentDataContainer().get(bonusKey, PersistentDataType.DOUBLE);
        return v == null ? 0.0 : v;
    }

    public void setBonusHp(Player p, double hp) {
        p.getPersistentDataContainer().set(bonusKey, PersistentDataType.DOUBLE, Math.max(0.0, hp));
    }

    /** Epoch millis when Phantom's full invisibility is ready again (0 = ready). */
    public long getPhantomReady(Player p) {
        Long v = p.getPersistentDataContainer().get(phantomReadyKey, PersistentDataType.LONG);
        return v == null ? 0L : v;
    }

    public void setPhantomReady(Player p, long epochMillis) {
        p.getPersistentDataContainer().set(phantomReadyKey, PersistentDataType.LONG, epochMillis);
    }
}
