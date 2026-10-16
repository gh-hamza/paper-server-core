package space.ashalinux.server;

import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.Bukkit;
import space.ashalinux.server.Core.AntiTab.AntiTab;
import space.ashalinux.server.Core.Chat.Chat;
import space.ashalinux.server.Core.Listener.LoginListener;
import space.ashalinux.server.Core.Permissions.Permissions;
import space.ashalinux.server.Core.PlayerTag.PlayerTag;
import space.ashalinux.server.Core.RandomTeleport.RandomTeleport;
import space.ashalinux.server.Core.Scoreboard.Scoreboard;
import space.ashalinux.server.Core.Tablist.Tablist;
import space.ashalinux.server.Core.Tablist.TablistName;
import space.ashalinux.server.Core.Tags.Tags;

public final class Server extends JavaPlugin {

    private Scoreboard scoreboard;
    private Permissions permissions;

    @Override
    public void onEnable() {
        getLogger().info("Starte Serversystem...");
        try {
            getLogger().info("Initialisiere Tablist...");
            Tablist tablist = new Tablist(this);
            tablist.start();

            getLogger().info("Initialisiere Scoreboard...");
            scoreboard = new Scoreboard(this);

            getLogger().info("Initialisiere Permissions...");
            permissions = new Permissions(this);
            Bukkit.getPluginManager().registerEvents(permissions, this);
            if (getCommand("setgroup") != null) {
                getCommand("setgroup").setExecutor(permissions);
                getCommand("setgroup").setTabCompleter(permissions);
            } else {
                getLogger().warning("Command setgroup ist nicht in plugin.yml eingetragen.");
            }
            if (getCommand("reloadpermissions") != null) {
                getCommand("reloadpermissions").setExecutor(permissions);
                getCommand("reloadpermissions").setTabCompleter(permissions);
            } else {
                getLogger().warning("Command reloadpermissions ist nicht in plugin.yml eingetragen.");
            }

            getLogger().info("Registriere LoginListener...");
            Bukkit.getPluginManager().registerEvents(new LoginListener(scoreboard, permissions), this);

            getLogger().info("Registriere Chat...");
            Bukkit.getPluginManager().registerEvents(new Chat(this, permissions), this);

            getLogger().info("Registriere TablistName...");
            Bukkit.getPluginManager().registerEvents(new TablistName(this, permissions), this);

            getLogger().info("Registriere PlayerTag...");
            Bukkit.getPluginManager().registerEvents(new PlayerTag(this, permissions), this);

            getLogger().info("Registriere RandomTeleport...");
            Bukkit.getPluginManager().registerEvents(new RandomTeleport(this), this);

            getLogger().info("Registriere AntiTab...");
            Bukkit.getPluginManager().registerEvents(new AntiTab(permissions), this);
            getLogger().info("Serversystem erfolgreich aktiviert.");
        } catch (Throwable t) {
            getLogger().severe("Fehler in onEnable: " + t.getClass().getName() + ": " + t.getMessage());
            throw t;
        }
    }

    @Override
    public void onDisable() {
        System.out.println(Tags.prefix() + "Serversystem wird deaktiviert...");
    }

    public Scoreboard getScoreboard() {
        return scoreboard;
    }
}
