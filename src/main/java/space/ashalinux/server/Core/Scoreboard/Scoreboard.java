package space.ashalinux.server.Core.Scoreboard;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.ScoreboardManager;
import space.ashalinux.server.Core.Tags.Tags;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Scoreboard {

    private static final String OBJECTIVE_NAME = "server_sb";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final Map<UUID, org.bukkit.scoreboard.Scoreboard> boards = new HashMap<>();

    public Scoreboard(Plugin plugin) {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                org.bukkit.scoreboard.Scoreboard board = boards.get(player.getUniqueId());
                if (board != null) {
                    updateBoard(player, board);
                }
            }
        }, 0L, 5L);
    }

    public void createBoard(Player player) {
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        if (manager == null) {
            return;
        }

        org.bukkit.scoreboard.Scoreboard board = manager.getNewScoreboard();
        Objective objective = board.registerNewObjective(OBJECTIVE_NAME, "dummy", Tags.title());
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);

        boards.put(player.getUniqueId(), board);
        player.setScoreboard(board);
        updateBoard(player, board);
    }

    public void removeBoard(Player player) {
        boards.remove(player.getUniqueId());
    }

    private void updateBoard(Player player, org.bukkit.scoreboard.Scoreboard board) {
        if (!player.isOnline()) {
            boards.remove(player.getUniqueId());
            return;
        }

        Objective objective = board.getObjective(OBJECTIVE_NAME);
        if (objective == null) {
            objective = board.registerNewObjective(OBJECTIVE_NAME, "dummy", Tags.title());
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        }

        for (String entry : board.getEntries()) {
            board.resetScores(entry);
        }

        List<String> lines = List.of(
                "§4Leben: §c" + Math.round(player.getHealth()),
                "§1",
                "§4Hunger: §c" + player.getFoodLevel(),
                "§r",
                "§4TPS: §c" + String.format("%.2f", Bukkit.getServer().getTPS()[0]),
                "§2",
                "§4X: §c" + String.format("%.1f", player.getLocation().getX()) +
                        " §4Y: §c" + String.format("%.1f", player.getLocation().getY()) +
                        " §4Z: §c" + String.format("%.1f", player.getLocation().getZ()),
                "§3",
                "§4Uhrzeit: §c" + LocalTime.now().format(TIME_FORMAT),
                "§4",
                "§4RAM: §c" + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024 / 1024 +
                        "MB§8/§c" + Runtime.getRuntime().maxMemory() / 1024 / 1024 + "MB",
                "§5",
                "§4Spieler: §c" + Bukkit.getOnlinePlayers().size()
        );

        int score = lines.size();
        for (String line : lines) {
            objective.getScore(line).setScore(score--);
        }
    }
}
