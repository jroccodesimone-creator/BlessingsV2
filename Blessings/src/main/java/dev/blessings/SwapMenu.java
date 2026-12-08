package dev.blessings;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Tiny GUI shown when you redeem a blessing item while both slots are full. */
public final class SwapMenu implements InventoryHolder {
    public static final int GUI_SLOT_ONE = 2;
    public static final int GUI_SLOT_TWO = 6;
    private static final int GUI_INCOMING = 4;

    private final EquipmentSlot hand;
    private final Blessing incoming;
    private Inventory inventory;

    private SwapMenu(EquipmentSlot hand, Blessing incoming) {
        this.hand = hand;
        this.incoming = incoming;
    }

    public EquipmentSlot hand() { return hand; }
    public Blessing incoming() { return incoming; }

    public static void open(Player p, EquipmentSlot hand, Blessing incoming,
                            PlayerData data, BlessingItems items) {
        SwapMenu menu = new SwapMenu(hand, incoming);
        Inventory inv = Bukkit.createInventory(menu, 9,
                Component.text("Swap in " + incoming.displayName + "?"));
        menu.inventory = inv;
        inv.setItem(GUI_SLOT_ONE, items.displaySlot(data, p, 1, "Replace slot 1", "Click to replace this blessing", false));
        inv.setItem(GUI_INCOMING, items.display(incoming, "Incoming blessing", null));
        inv.setItem(GUI_SLOT_TWO, items.displaySlot(data, p, 2, "Replace slot 2", "Click to replace this blessing", false));
        p.openInventory(inv);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
