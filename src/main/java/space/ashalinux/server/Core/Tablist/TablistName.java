package space.ashalinux.server.Core.Tablist;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import space.ashalinux.server.Core.Permissions.PlayerGroupUpdateEvent;
import space.ashalinux.server.Core.Permissions.Permissions;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class TablistName implements Listener {

    private final Permissions permissions;
    private final Method setPlayerListOrderMethod;

    public TablistName(JavaPlugin plugin, Permissions permissions) {
        this.permissions = permissions;
        this.setPlayerListOrderMethod = resolveSetPlayerListOrderMethod();
        Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, 0L, 40L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        updateAll();
    }

    @EventHandler
    public void onGroupUpdate(PlayerGroupUpdateEvent event) {
        updateAll();
    }

    private void updateAll() {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(
                Comparator.comparingInt((Player p) -> permissions.getWeight(p))
                        .thenComparing(Player::getName, String.CASE_INSENSITIVE_ORDER)
        );

        int order = 1;
        for (Player player : players) {
            apply(player);
            applyListOrder(player, order++);
        }
    }

    private void apply(Player player) {
        String prefix = permissions.getPrefix(player).trim();
        String value = prefix.isEmpty() ? "\u00a77" + player.getName() : prefix + " \u00a77" + player.getName();

        try {
            player.setPlayerListName(value);
        } catch (IllegalArgumentException ignored) {
            player.setPlayerListName(player.getName());
        }
    }

    private Method resolveSetPlayerListOrderMethod() {
        try {
            return Player.class.getMethod("setPlayerListOrder", int.class);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private void applyListOrder(Player player, int order) {
        if (setPlayerListOrderMethod == null) {
            return;
        }

        try {
            setPlayerListOrderMethod.invoke(player, order);
        } catch (ReflectiveOperationException ignored) {
        }
    }
}
