package dev.blessings;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** The main /blessings menu: shows both slots (each a blessing, a curse or empty) with their icons. */
public final class InfoMenu implements InventoryHolder {
    public static final int SLOT_ONE = 11;
    public static final int SWAP = 13;
    public static final int SLOT_TWO = 15;

    private Inventory inventory;

    public static void open(Player p, PlayerData data, BlessingItems items) {
        InfoMenu menu = new InfoMenu();
        Inventory inv = Bukkit.createInventory(menu, 27,
                Component.text("Your Blessings", NamedTextColor.GOLD));
        menu.inventory = inv;
        for (int i = 0; i < 27; i++) inv.setItem(i, items.filler());

        inv.setItem(SLOT_ONE, items.displaySlot(data, p, 1, "Slot 1", "Click to withdraw as an item", false));
        inv.setItem(SLOT_TWO, items.displaySlot(data, p, 2, "Slot 2", "Click to withdraw as an item", false));
        inv.setItem(SWAP, items.button(Material.ENDER_EYE, "Swap slots",
                "Swap slot 1 and slot 2.", "Use /blessings reroll to reroll."));
        p.openInventory(inv);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
