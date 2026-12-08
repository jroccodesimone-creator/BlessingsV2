package dev.blessings;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates and reads blessing items. Every item points at a custom item model
 * (blessings:&lt;id&gt;) supplied by the resource pack; without the pack the
 * vanilla fallback material is shown instead.
 */
public final class BlessingItems {
    private final BlessingsPlugin plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey rerollKey;

    public BlessingItems(BlessingsPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "blessing_item");
        this.rerollKey = new NamespacedKey(plugin, "reroll_totem");
    }

    private static Component plain(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private NamespacedKey model(String id) {
        return new NamespacedKey(plugin, id); // namespace "blessings"
    }

    /** A real, redeemable blessing item (tradeable, storable in chests). */
    public ItemStack create(Blessing b) {
        ItemStack item = new ItemStack(b.material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(b.label() + " Blessing", b.color).decoration(TextDecoration.BOLD, true));
        meta.lore(List.of(
                plain(b.description, NamedTextColor.GRAY),
                Component.empty(),
                plain("Right-click to redeem.", NamedTextColor.YELLOW)));
        meta.setItemModel(model(b.id));
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, b.id);
        item.setItemMeta(meta);
        return item;
    }

    /** Untagged item used only in menus. Pass null for an empty slot. {@code hint} may be null. */
    public ItemStack display(Blessing b, String header, String hint) {
        List<Component> lore = new ArrayList<>();
        NamespacedKey model = null;
        Material mat;
        if (b == null) {
            mat = Material.BARRIER;
            lore.add(plain("(empty)", NamedTextColor.DARK_GRAY));
        } else {
            mat = b.material;
            model = model(b.id);
            lore.add(plain(b.label(), b.color));
            lore.add(plain(b.description, NamedTextColor.GRAY));
        }
        if (hint != null) {
            lore.add(Component.empty());
            lore.add(plain(hint, NamedTextColor.YELLOW));
        }
        return named(mat, header, lore, model);
    }

    /** Untagged curse icon for menus. {@code hint} may be null. */
    public ItemStack displayCurse(Curse c, String header, String hint) {
        List<Component> lore = new ArrayList<>();
        lore.add(plain(c.label(), c.color));
        lore.add(plain(c.description, NamedTextColor.GRAY));
        lore.add(Component.empty());
        lore.add(plain("Only rerolling this slot removes the curse.", NamedTextColor.DARK_GRAY));
        if (hint != null) lore.add(plain(hint, NamedTextColor.YELLOW));
        return named(c.material, header, lore, model(c.id));
    }

    /**
     * Menu icon for whatever is in a slot: a blessing, a curse, or an empty marker.
     * The hint is shown on blessings, and on curses only when {@code hintOnCurse} is true.
     */
    public ItemStack displaySlot(PlayerData data, org.bukkit.entity.Player p, int slot,
                                 String header, String hint, boolean hintOnCurse) {
        Curse c = data.getCurseAt(p, slot);
        if (c != null) return displayCurse(c, header, hintOnCurse ? hint : null);
        Blessing b = data.get(p, slot);
        return display(b, header, b == null ? null : hint);
    }

    public ItemStack button(Material mat, String name, String... lines) {
        List<Component> lore = new ArrayList<>();
        for (String l : lines) lore.add(plain(l, NamedTextColor.GRAY));
        return named(mat, name, lore, null);
    }

    public ItemStack filler() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(" "));
        meta.setHideTooltip(true);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack named(Material mat, String header, List<Component> lore, NamespacedKey model) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(header, NamedTextColor.WHITE));
        meta.lore(lore);
        if (model != null) meta.setItemModel(model);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * The craftable Reroll Totem. It is a Nether Star underneath (not a real totem of undying, so it
     * can never save you from death) with a custom name and a custom model from the resource pack.
     */
    public ItemStack createReroll() {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain("\u267B Reroll Totem", NamedTextColor.GOLD).decoration(TextDecoration.BOLD, true));
        meta.lore(List.of(
                plain("Right-click to reroll a blessing.", NamedTextColor.GRAY),
                plain("Lifts any curse (3% chance of a new one).", NamedTextColor.GRAY),
                Component.empty(),
                plain("Consumed on use.", NamedTextColor.YELLOW)));
        meta.setItemModel(model("reroll_totem"));
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(16);
        meta.getPersistentDataContainer().set(rerollKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isReroll(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(rerollKey, PersistentDataType.BYTE);
    }

    /** @return the blessing this item represents, or null if it is not a blessing item */
    public Blessing read(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        return Blessing.fromId(id);
    }
}
