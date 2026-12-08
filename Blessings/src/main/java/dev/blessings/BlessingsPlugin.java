package dev.blessings;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

public final class BlessingsPlugin extends JavaPlugin {
    public static NamespacedKey rerollRecipeKey(JavaPlugin plugin) {
        return new NamespacedKey(plugin, "reroll_totem");
    }

    private EffectManager effects;
    private InvisibilityManager invis;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        PlayerData data = new PlayerData(this);
        BlessingItems items = new BlessingItems(this);
        effects = new EffectManager(this, data);
        invis = new InvisibilityManager(this, data);
        invis.cleanupStale();
        HudManager hud = new HudManager(this, data, invis);
        BlessingManager manager = new BlessingManager(this, data, items, effects, invis);

        registerRerollRecipe(items);

        getServer().getPluginManager().registerEvents(new BlessingListener(this, manager), this);

        PluginCommand command = getCommand("blessings");
        if (command != null) {
            BlessingCommand handler = new BlessingCommand(manager);
            command.setExecutor(handler);
            command.setTabCompleter(handler);
        }

        // Passive effects once per second; Phantom's full invisibility every 2 ticks.
        getServer().getScheduler().runTaskTimer(this, effects::refreshAll, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, invis::tick, 20L, 2L);
        // Action bar showing each player's two slots.
        long hudInterval = Math.max(5, getConfig().getInt("actionbar.interval-ticks", 20));
        getServer().getScheduler().runTaskTimer(this, hud::tick, 20L, hudInterval);

        // Support /reload and late enabling.
        for (Player p : getServer().getOnlinePlayers()) {
            manager.ensureInitialized(p);
        }
        getLogger().info("Blessings enabled: " + Blessing.values().length + " blessings, "
                + Curse.values().length + " curses.");
    }

    /**
     * Reroll Totem recipe:
     *   D G D
     *   G T G     D = diamond, G = golden apple, T = totem of undying
     *   D G D
     */
    private void registerRerollRecipe(BlessingItems items) {
        NamespacedKey key = rerollRecipeKey(this);
        getServer().removeRecipe(key); // safe on /reload
        ShapedRecipe recipe = new ShapedRecipe(key, items.createReroll());
        recipe.shape("DGD", "GTG", "DGD");
        recipe.setIngredient('D', Material.DIAMOND);
        recipe.setIngredient('G', Material.GOLDEN_APPLE);
        recipe.setIngredient('T', Material.TOTEM_OF_UNDYING);
        getServer().addRecipe(recipe);
    }

    @Override
    public void onDisable() {
        getServer().removeRecipe(rerollRecipeKey(this));
        if (invis != null) invis.endAll();
        if (effects != null) {
            for (Player p : getServer().getOnlinePlayers()) effects.clear(p);
        }
    }
}
