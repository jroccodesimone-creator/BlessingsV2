package dev.blessings;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Shown when you use a Reroll Totem while holding two blessings: pick which one to reroll. */
public final class RerollMenu implements InventoryHolder {
    public static final int GUI_SLOT_ONE = 2;
    public static final int GUI_SLOT_TWO = 6;

    private final EquipmentSlot hand;
    private Inventory inventory;

    private RerollMenu(EquipmentSlot hand) {
        this.hand = hand;
    }

    public EquipmentSlot hand() { return hand; }

    public static void open(Player p, EquipmentSlot hand, PlayerData data, BlessingItems items) {
        RerollMenu menu = new RerollMenu(hand);
        Inventory inv = Bukkit.createInventory(menu, 9, Component.text("Reroll which blessing?"));
        menu.inventory = inv;
        for (int i = 0; i < 9; i++) inv.setItem(i, items.filler());
        inv.setItem(GUI_SLOT_ONE, items.displaySlot(data, p, 1, "Reroll slot 1", "Click to reroll this slot", true));
        inv.setItem(GUI_SLOT_TWO, items.displaySlot(data, p, 2, "Reroll slot 2", "Click to reroll this slot", true));
        p.openInventory(inv);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
