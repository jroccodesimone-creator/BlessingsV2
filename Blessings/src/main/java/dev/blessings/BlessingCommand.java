package dev.blessings;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BlessingCommand implements TabExecutor {
    private final BlessingManager manager;
    private final PlayerData data;
    private final BlessingItems items;

    public BlessingCommand(BlessingManager manager) {
        this.manager = manager;
        this.data = manager.data();
        this.items = manager.items();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        // Bare /blessings opens the menu for players, and prints text for the console.
        String sub = args.length == 0 ? (sender instanceof Player ? "menu" : "info") : args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "menu" -> {
                Player p = playerOnly(sender);
                if (p != null) InfoMenu.open(p, data, items);
            }
            case "info" -> info(sender, args);
            case "list" -> list(sender);
            case "withdraw" -> {
                Player p = playerOnly(sender);
                if (p == null) return true;
                if (args.length < 2) { Msg.bad(sender, "Usage: /" + label + " withdraw <1|2>"); return true; }
                int slot = parseSlot(args[1]);
                if (slot == 0) { Msg.bad(sender, "Slot must be 1 or 2."); return true; }
                manager.withdraw(p, slot);
            }
            case "swap" -> {
                Player p = playerOnly(sender);
                if (p != null) manager.swapSlots(p);
            }
            case "reroll" -> {
                Player p = playerOnly(sender);
                if (p == null) return true;
                int slot = 0;
                if (args.length >= 2) {
                    slot = parseSlot(args[1]);
                    if (slot == 0) { Msg.bad(sender, "Slot must be 1 or 2."); return true; }
                }
                if (!manager.plugin().getConfig().getBoolean("reroll.command-enabled", true)) {
                    Msg.bad(sender, "Rerolling by command is disabled - craft a Reroll Totem instead.");
                    return true;
                }
                manager.reroll(p, slot, false);
            }
            case "admin" -> admin(sender, label, args);
            default -> Msg.info(sender, "Usage: /" + label + " [info|list|withdraw <slot>|swap|reroll [slot]]");
        }
        return true;
    }

    // ------------------------------------------------------------------ player subcommands

    private Component slotLine(Player target, int slot) {
        Component line = Component.text("Slot " + slot + ": ", NamedTextColor.WHITE);
        Curse c = data.getCurseAt(target, slot);
        Blessing b = data.get(target, slot);
        if (c != null) {
            return line.append(Component.text(c.label(), c.color))
                    .append(Component.text(" (curse) - " + c.description, NamedTextColor.GRAY));
        }
        if (b != null) {
            return line.append(Component.text(b.label(), b.color))
                    .append(Component.text(" - " + b.description, NamedTextColor.GRAY));
        }
        return line.append(Component.text("(empty)", NamedTextColor.DARK_GRAY));
    }

    private void info(CommandSender sender, String[] args) {
        Player target;
        if (args.length >= 2 && sender.hasPermission("blessings.admin")) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { Msg.bad(sender, "Player not found."); return; }
        } else {
            target = playerOnly(sender);
            if (target == null) return;
        }

        sender.sendMessage(Component.text("=== " + target.getName() + "'s Blessings ===", NamedTextColor.GOLD));
        sender.sendMessage(slotLine(target, 1));
        sender.sendMessage(slotLine(target, 2));
    }

    private void list(CommandSender sender) {
        sender.sendMessage(Component.text("=== Blessings ===", NamedTextColor.GOLD));
        for (Blessing b : Blessing.values()) {
            sender.sendMessage(Component.text(b.label(), b.color)
                    .append(Component.text(" - " + b.description, NamedTextColor.GRAY)));
        }
        sender.sendMessage(Component.text("=== Curses (take up a slot until rerolled) ===", NamedTextColor.DARK_RED));
        for (Curse c : Curse.values()) {
            sender.sendMessage(Component.text(c.label(), c.color)
                    .append(Component.text(" - " + c.description, NamedTextColor.GRAY)));
        }
    }

    // ------------------------------------------------------------------ admin

    private void admin(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission("blessings.admin")) {
            Msg.bad(sender, "You don't have permission.");
            return;
        }
        if (args.length < 2) {
            Msg.info(sender, "/" + label + " admin give <player> <blessing> [slot]");
            Msg.info(sender, "/" + label + " admin item <player> <blessing>");
            Msg.info(sender, "/" + label + " admin curse <player> <curse|none> [slot]");
            Msg.info(sender, "/" + label + " admin clear <player>");
            Msg.info(sender, "/" + label + " admin phantom <player>   (test full invisibility)");
            Msg.info(sender, "/" + label + " admin reload");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);

        if (action.equals("reload")) {
            manager.reloadConfig();
            Msg.good(sender, "Config reloaded.");
            return;
        }
        if (args.length < 3) { Msg.bad(sender, "Missing player."); return; }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) { Msg.bad(sender, "Player not found."); return; }

        switch (action) {
            case "give" -> {
                Blessing b = args.length >= 4 ? Blessing.fromId(args[3]) : null;
                if (b == null) { Msg.bad(sender, "Unknown blessing. Use /" + label + " list."); return; }
                if (!manager.canHold(target, b)) {
                    Msg.bad(sender, target.getName() + " has the Recklessness curse and can't hold " + b.displayName + ".");
                    return;
                }
                int slot = data.firstEmptySlot(target);
                if (args.length >= 5) slot = parseSlot(args[4]);
                if (slot == 0) slot = 1;
                // keep blessings unique across the two slots
                int other = PlayerData.otherSlot(slot);
                if (data.get(target, other) == b) data.clear(target, other);
                data.set(target, slot, b);
                manager.effects().refresh(target);
                Msg.good(sender, "Gave " + b.displayName + " to " + target.getName() + " (slot " + slot + ").");
            }
            case "item" -> {
                Blessing b = args.length >= 4 ? Blessing.fromId(args[3]) : null;
                if (b == null) { Msg.bad(sender, "Unknown blessing."); return; }
                manager.giveItem(target, items.create(b));
                Msg.good(sender, "Gave a " + b.displayName + " blessing item to " + target.getName() + ".");
            }
            case "curse" -> {
                if (args.length < 4) { Msg.bad(sender, "Specify a curse or 'none'."); return; }
                if (args[3].equalsIgnoreCase("none")) {
                    manager.removeAllCurses(target);
                    Msg.good(sender, "Removed all curses from " + target.getName() + ".");
                    return;
                }
                Curse c = Curse.fromId(args[3]);
                if (c == null) { Msg.bad(sender, "Unknown curse."); return; }
                int slot = data.firstEmptySlot(target);
                if (args.length >= 5) slot = parseSlot(args[4]);
                if (slot == 0) slot = 1;
                manager.placeCurse(target, slot, c);
                Msg.good(sender, "Put the " + c.displayName + " curse in " + target.getName() + "'s slot " + slot + ".");
            }
            case "clear" -> {
                data.clear(target, 1);
                data.clear(target, 2);
                data.setBonusHp(target, 0);
                manager.invis().end(target, false);
                manager.effects().refresh(target);
                Msg.good(sender, "Cleared both slots for " + target.getName() + ".");
            }
            case "phantom" -> {
                if (manager.invis().test(target)) {
                    Msg.good(sender, "Started full invisibility for " + target.getName()
                            + " (ignores health and cooldown). Have another player look at them.");
                } else {
                    Msg.bad(sender, target.getName() + " doesn't hold the Phantom blessing. "
                            + "Use /" + label + " admin give " + target.getName() + " phantom first.");
                }
            }
            default -> Msg.bad(sender, "Unknown admin action.");
        }
    }

    // ------------------------------------------------------------------ helpers

    private Player playerOnly(CommandSender sender) {
        if (sender instanceof Player p) return p;
        Msg.bad(sender, "This command can only be used by a player.");
        return null;
    }

    private int parseSlot(String s) {
        return switch (s) {
            case "1" -> 1;
            case "2" -> 2;
            default -> 0;
        };
    }

    // ------------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("info", "list", "withdraw", "swap", "reroll"));
            if (sender.hasPermission("blessings.admin")) out.add("admin");
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("withdraw") || args[0].equalsIgnoreCase("reroll"))) {
            out.addAll(List.of("1", "2"));
        } else if (args[0].equalsIgnoreCase("admin") && sender.hasPermission("blessings.admin")) {
            if (args.length == 2) {
                out.addAll(List.of("give", "item", "curse", "clear", "phantom", "reload"));
            } else if (args.length == 3) {
                for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
            } else if (args.length == 4 && (args[1].equalsIgnoreCase("give") || args[1].equalsIgnoreCase("item"))) {
                for (Blessing b : Blessing.values()) out.add(b.id);
            } else if (args.length == 4 && args[1].equalsIgnoreCase("curse")) {
                out.add("none");
                for (Curse c : Curse.values()) out.add(c.id);
            } else if (args.length == 5 && (args[1].equalsIgnoreCase("give") || args[1].equalsIgnoreCase("curse"))) {
                out.addAll(List.of("1", "2"));
            }
        }
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(prefix));
        return out;
    }
}
