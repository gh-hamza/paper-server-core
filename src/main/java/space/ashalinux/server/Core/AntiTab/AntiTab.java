package space.ashalinux.server.Core.AntiTab;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.server.TabCompleteEvent;
import space.ashalinux.server.Core.Permissions.Permissions;
import space.ashalinux.server.Core.Tags.Tags;

import java.util.Collections;
import java.util.Locale;

public class AntiTab implements Listener {

    private final Permissions permissions;

    public AntiTab(Permissions permissions) {
        this.permissions = permissions;
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (permissions.isBypass(player)) {
            return;
        }

        String command = extractCommand(event.getMessage());
        if (!permissions.canExecuteCommand(player, command)) {
            event.setCancelled(true);
            player.sendMessage(Tags.prefix() + permissions.getNoCommandMessage(command));
        }
    }

    @EventHandler
    public void onCommandSend(PlayerCommandSendEvent event) {
        Player player = event.getPlayer();
        if (permissions.isBypass(player)) {
            return;
        }

        event.getCommands().removeIf(cmd -> !permissions.canTabCommand(player, cmd));
    }

    @EventHandler
    public void onTabComplete(TabCompleteEvent event) {
        if (!(event.getSender() instanceof Player player)) {
            return;
        }

        if (permissions.isBypass(player)) {
            return;
        }

        if (!event.getBuffer().startsWith("/")) {
            return;
        }

        String command = extractCommand(event.getBuffer());
        if (command.isBlank()) {
            event.setCompletions(Collections.emptyList());
            return;
        }

        if (!permissions.canTabCommand(player, command)) {
            event.setCompletions(Collections.emptyList());
            return;
        }

        if (!event.getBuffer().contains(" ")) {
            event.setCompletions(event.getCompletions().stream()
                    .filter(suggestion -> permissions.canTabCommand(player, suggestion))
                    .toList());
        }
    }

    private String extractCommand(String message) {
        if (message == null || message.isBlank()) {
            return "";
        }

        String clean = message.startsWith("/") ? message.substring(1) : message;
        String[] parts = clean.split("\\s+", 2);
        return parts[0].toLowerCase(Locale.ROOT);
    }
}
