package space.ashalinux.server.Core.Listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import space.ashalinux.server.Core.Permissions.Permissions;
import space.ashalinux.server.Core.Scoreboard.Scoreboard;
import space.ashalinux.server.Core.Tags.Tags;

public class LoginListener implements Listener {
    private final Scoreboard scoreboard;
    private final Permissions permissions;

    public LoginListener(Scoreboard scoreboard, Permissions permissions) {
        this.scoreboard = scoreboard;
        this.permissions = permissions;
    }

    @EventHandler
    public void onLogin(PlayerJoinEvent event) {
        scoreboard.createBoard(event.getPlayer());
        String groupPrefix = permissions.getPrefix(event.getPlayer());
        event.getPlayer().sendActionBar(Tags.prefix() + "Willkommen auf " + Tags.title() + "§8, " + groupPrefix + "§7 " + event.getPlayer().getName() + ".");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        scoreboard.removeBoard(event.getPlayer());
    }
}
