package dev.blessings;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

/** Small chat helper. */
public final class Msg {
    private static final Component PREFIX = Component.text("[Blessings] ", NamedTextColor.GOLD);

    private Msg() {}

    public static void send(CommandSender to, NamedTextColor color, String text) {
        to.sendMessage(PREFIX.append(Component.text(text, color)));
    }

    public static void good(CommandSender to, String text) { send(to, NamedTextColor.GREEN, text); }
    public static void bad(CommandSender to, String text) { send(to, NamedTextColor.RED, text); }
    public static void info(CommandSender to, String text) { send(to, NamedTextColor.GRAY, text); }
}
