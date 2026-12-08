package dev.blessings;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class BlessingListener implements Listener {
    private final BlessingsPlugin plugin;
    private final BlessingManager manager;
    private final PlayerData data;
    private final BlessingItems items;

    public BlessingListener(BlessingsPlugin plugin, BlessingManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        this.data = manager.data();
        this.items = manager.items();
    }

    // ------------------------------------------------------------------ lifecycle

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        manager.ensureInitialized(p);
        p.discoverRecipe(BlessingsPlugin.rerollRecipeKey(plugin));
        String url = plugin.getConfig().getString("resource-pack.url", "");
        String sha1 = plugin.getConfig().getString("resource-pack.sha1", "");
        if (url != null && !url.isBlank() && sha1 != null && !sha1.isBlank()) {
            p.setResourcePack(url.trim(), sha1.trim(), plugin.getConfig().getBoolean("resource-pack.force", false));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        manager.invis().end(e.getPlayer(), false);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> manager.effects().refresh(p));
    }

    /** Player deaths: steal/drop blessings and Lifeblood on kill. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent e) {
        manager.handleDeath(e.getEntity(), e.getEntity().getKiller());
    }

    /**
     * Non-player deaths (mobs): Lifeblood on kill. PlayerDeathEvent has its own handler list, so
     * it is not delivered here - handleDeath covers player kills.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobDeath(EntityDeathEvent e) {
        if (e.getEntity() instanceof Player) return;
        Player killer = e.getEntity().getKiller();
        if (killer != null) manager.onKill(killer, false);
    }

    // ------------------------------------------------------------------ blessing items

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        EquipmentSlot hand = e.getHand();
        if (hand == null) return;
        ItemStack stack = e.getPlayer().getInventory().getItem(hand);
        if (items.isReroll(stack)) {
            e.setCancelled(true);
            manager.useRerollItem(e.getPlayer(), hand);
            return;
        }
        if (items.read(stack) == null) return;
        e.setCancelled(true);
        manager.redeem(e.getPlayer(), hand);
    }

    /** Stop blessing items and Reroll Totems from being used up as crafting ingredients. */
    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack ingredient : e.getInventory().getMatrix()) {
            if (items.read(ingredient) != null || items.isReroll(ingredient)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ menus

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        Object holder = e.getView().getTopInventory().getHolder(false);
        if (!(holder instanceof SwapMenu) && !(holder instanceof InfoMenu) && !(holder instanceof RerollMenu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        int raw = e.getRawSlot();

        if (holder instanceof SwapMenu menu) {
            int slot = switch (raw) {
                case SwapMenu.GUI_SLOT_ONE -> 1;
                case SwapMenu.GUI_SLOT_TWO -> 2;
                default -> 0;
            };
            if (slot == 0) return;
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                p.closeInventory();
                manager.swapIn(p, menu.hand(), menu.incoming(), slot);
            });
        } else if (holder instanceof RerollMenu menu) {
            int slot = switch (raw) {
                case RerollMenu.GUI_SLOT_ONE -> 1;
                case RerollMenu.GUI_SLOT_TWO -> 2;
                default -> 0;
            };
            if (slot == 0) return;
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                p.closeInventory();
                manager.rerollWithItem(p, menu.hand(), slot);
            });
        } else {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                switch (raw) {
                    case InfoMenu.SLOT_ONE -> manager.withdraw(p, 1);
                    case InfoMenu.SLOT_TWO -> manager.withdraw(p, 2);
                    case InfoMenu.SWAP -> manager.swapSlots(p);
                    default -> { return; }
                }
                InfoMenu.open(p, data, items); // refresh
            });
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent e) {
        Object holder = e.getView().getTopInventory().getHolder(false);
        if (holder instanceof SwapMenu || holder instanceof InfoMenu || holder instanceof RerollMenu) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ combat-based effects

    /** Leaper: no fall damage. */
    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (e.getEntity() instanceof Player p && data.has(p, Blessing.LEAPER)) {
            e.setCancelled(true);
        }
    }
}
