package space.ashalinux.server.Core.PlayerTag;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import space.ashalinux.server.Core.Permissions.PlayerGroupUpdateEvent;
import space.ashalinux.server.Core.Permissions.Permissions;

import java.util.Locale;

public class PlayerTag implements Listener {

    private static final String TEAM_PREFIX = "server_";
    private static final long UPDATE_INTERVAL_TICKS = 20L;
    private final JavaPlugin plugin;
    private final Permissions permissions;

    public PlayerTag(JavaPlugin plugin, Permissions permissions) {
        this.plugin = plugin;
        this.permissions = permissions;
        Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, 0L, UPDATE_INTERVAL_TICKS);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, this::updateAll, 5L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        String name = event.getPlayer().getName();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Scoreboard board = viewer.getScoreboard();
            if (board != null) {
                removeFromAllTeams(board, name);
            }
        }
    }

    @EventHandler
    public void onGroupUpdate(PlayerGroupUpdateEvent event) {
        Bukkit.getScheduler().runTask(plugin, this::updateAll);
    }

    private void updateAll() {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Scoreboard board = viewer.getScoreboard();
            if (board == null) {
                continue;
            }

            for (Player target : Bukkit.getOnlinePlayers()) {
                applyTag(board, target);
            }
        }
    }

    private void applyTag(Scoreboard board, Player target) {
        String teamName = teamNameForGroup(permissions.getGroup(target));
        Team team = board.getTeam(teamName);
        if (team == null) {
            team = board.registerNewTeam(teamName);
        }

        team.setPrefix(permissions.getPrefix(target) + " ");
        team.setColor(permissions.getTagColor(target));

        String entry = target.getName();
        if (!team.hasEntry(entry)) {
            removeFromAllTeams(board, entry);
            team.addEntry(entry);
        }
    }

    private void removeFromAllTeams(Scoreboard board, String entry) {
        for (Team team : board.getTeams()) {
            if (team.hasEntry(entry)) {
                team.removeEntry(entry);
            }
        }
    }

    private String teamNameForGroup(String group) {
        String normalized = group == null ? "default" : group.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        if (normalized.length() > 12) {
            normalized = Integer.toHexString(normalized.hashCode());
        }
        return TEAM_PREFIX + normalized;
    }
}
