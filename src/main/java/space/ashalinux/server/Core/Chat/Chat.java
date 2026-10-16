package space.ashalinux.server.Core.Chat;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.java.JavaPlugin;
import space.ashalinux.server.Core.Permissions.Permissions;
import space.ashalinux.server.Core.Tags.Tags;

public class Chat implements Listener {

    private static final String ALLOWED_CHARS =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 .!?,-<>'^_:;+="
                    + "\u20ac*$\u00a7@&%#[(]{)}\\/\u00b0\u263a\u2639\"\u00e4\u00c4\u00fc\u00dc\u00f6\u00d6\u00df";

    private final JavaPlugin plugin;
    private final Permissions permissions;

    public Chat(JavaPlugin plugin, Permissions permissions) {
        this.plugin = plugin;
        this.permissions = permissions;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncPlayerChatEvent event) {
        String message = event.getMessage();
        if (!isMessageValid(message)) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin, () ->
                    event.getPlayer().sendMessage(
                            Tags.prefix() + "\u00a7cDeine Nachricht enth\u00e4lt ung\u00fcltige Zeichen."
                    )
            );
            return;
        }

        event.setCancelled(true);
        String groupPrefix = permissions.getPrefix(event.getPlayer());
        String formatted = groupPrefix + " \u00a77" + event.getPlayer().getName() + " \u00a78\u00bb \u00a77" + message;

        Bukkit.getScheduler().runTask(plugin, () -> Bukkit.broadcastMessage(formatted));
    }

    private boolean isMessageValid(String message) {
        for (int i = 0; i < message.length(); i++) {
            if (ALLOWED_CHARS.indexOf(message.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }
}
