package space.ashalinux.server.Core.Permissions;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.permissions.Permission;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class Permissions implements Listener, CommandExecutor, TabCompleter {

    private static final String FILE_NAME = "permissions.yml";

    private final JavaPlugin plugin;
    private final Map<String, GroupData> groups = new HashMap<>();
    private final Map<String, String> playerGroupsByUuid = new HashMap<>();
    private final Map<String, String> legacyPlayerGroupsByName = new HashMap<>();
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();
    private final Set<UUID> temporaryOpPlayers = new HashSet<>();

    private String defaultGroup = "default";
    private boolean opBypass = true;
    private String noCommandMessage = "&cDu darfst den Befehl &f/{command} &cnicht benutzen.";

    public Permissions(JavaPlugin plugin) {
        this.plugin = plugin;
        ensurePermissionsFile();
        reload();

        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    public void reload() {
        groups.clear();
        playerGroupsByUuid.clear();
        legacyPlayerGroupsByName.clear();

        File file = new File(plugin.getDataFolder(), FILE_NAME);
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        defaultGroup = cfg.getString("settings.default-group", "default").toLowerCase(Locale.ROOT);
        opBypass = cfg.getBoolean("settings.op-bypass", true);
        noCommandMessage = cfg.getString("settings.messages.no-command", noCommandMessage);

        ConfigurationSection groupsSection = cfg.getConfigurationSection("groups");
        if (groupsSection != null) {
            for (String groupName : groupsSection.getKeys(false)) {
                ConfigurationSection groupSection = groupsSection.getConfigurationSection(groupName);
                if (groupSection == null) {
                    continue;
                }

                GroupData data = GroupData.from(groupSection);
                groups.put(groupName.toLowerCase(Locale.ROOT), data);
            }
        }

        ConfigurationSection playersSection = cfg.getConfigurationSection("players");
        if (playersSection != null) {
            for (String key : playersSection.getKeys(false)) {
                String value;
                if (playersSection.isString(key)) {
                    value = playersSection.getString(key, defaultGroup);
                } else {
                    value = playersSection.getString(key + ".group", defaultGroup);
                }

                if (value != null && !value.isBlank()) {
                    String normalizedKey = key.toLowerCase(Locale.ROOT);
                    String normalizedGroup = value.toLowerCase(Locale.ROOT);
                    if (isUuid(normalizedKey)) {
                        playerGroupsByUuid.put(normalizedKey, normalizedGroup);
                    } else {
                        legacyPlayerGroupsByName.put(normalizedKey, normalizedGroup);
                    }
                }
            }
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    public void apply(Player player) {
        clear(player);

        PermissionAttachment attachment = player.addAttachment(plugin);
        GroupData groupData = getGroupData(player);

        boolean hasStar = false;
        Set<String> deniedNodes = new HashSet<>();
        for (String permission : groupData.permissions) {
            if (permission.equals("*")) {
                hasStar = true;
                continue;
            }

            if (permission.equals("server.*")) {
                attachment.setPermission("server.permission", true);
            }

            if (permission.startsWith("-")) {
                String node = permission.substring(1);
                if (!node.isBlank()) {
                    attachment.setPermission(node, false);
                    deniedNodes.add(node);
                }
                continue;
            }

            attachment.setPermission(permission, true);
        }

        if (hasStar) {
            // Emulate OP-style access: grant all currently registered permissions.
            for (Permission registered : Bukkit.getPluginManager().getPermissions()) {
                attachment.setPermission(registered.getName(), true);
            }
            attachment.setPermission("server.permission", true);
            // Explicit deny nodes from config still win over star.
            for (String denied : deniedNodes) {
                attachment.setPermission(denied, false);
            }
        }

        attachments.put(player.getUniqueId(), attachment);
        boolean elevateToOp = hasStar || groupData.allowAllCommands;
        if (groupData.allowAllCommands) {
            attachment.setPermission("server.permission", true);
        }
        syncTemporaryOp(player, elevateToOp);
    }

    public void clear(Player player) {
        PermissionAttachment old = attachments.remove(player.getUniqueId());
        if (old != null) {
            player.removeAttachment(old);
        }
        if (temporaryOpPlayers.remove(player.getUniqueId()) && player.isOnline()) {
            player.setOp(false);
        }
    }

    public boolean isBypass(Player player) {
        return opBypass && player.isOp();
    }

    public String getNoCommandMessage(String command) {
        String message = noCommandMessage == null ? "&cDu darfst diesen Befehl nicht benutzen." : noCommandMessage;
        return message.replace("{command}", command).replace('&', '\u00a7');
    }

    public String getGroup(Player player) {
        String byUuid = playerGroupsByUuid.get(player.getUniqueId().toString().toLowerCase(Locale.ROOT));
        if (byUuid != null) {
            return byUuid;
        }

        String byName = legacyPlayerGroupsByName.get(player.getName().toLowerCase(Locale.ROOT));
        if (byName != null) {
            return byName;
        }

        return defaultGroup;
    }

    public String getPrefix(Player player) {
        return getGroupData(player).prefix;
    }

    public ChatColor getTagColor(Player player) {
        return getGroupData(player).tagColor;
    }

    public int getWeight(Player player) {
        return getGroupData(player).weight;
    }

    public boolean canExecuteCommand(Player player, String command) {
        String normalizedCommand = normalizeCommand(command);
        if (isControlCommand(normalizedCommand) && hasControlPermission(player)) {
            return true;
        }

        GroupData group = getGroupData(player);
        if (!group.canUseCommands) {
            return false;
        }

        if (group.allowAllCommands) {
            return true;
        }

        return group.allowedCommands.contains(normalizedCommand);
    }

    public boolean canTabCommand(Player player, String command) {
        String normalized = normalizeCommand(command);
        if (isControlCommand(normalized) && hasControlPermission(player)) {
            return true;
        }

        GroupData group = getGroupData(player);
        if (!group.canUseCommands) {
            return false;
        }

        if (group.allowAllTab || group.allowAllCommands) {
            return true;
        }

        return group.allowedTab.contains(normalized) || group.allowedCommands.contains(normalized);
    }

    public boolean hasGroup(String group) {
        return groups.containsKey(group.toLowerCase(Locale.ROOT));
    }

    public void setGroup(String playerOrUuid, String group) {
        TargetPlayer target = resolveTargetPlayer(playerOrUuid);
        if (target == null) {
            return;
        }

        String groupKey = group.toLowerCase(Locale.ROOT);

        playerGroupsByUuid.put(target.uuidKey, groupKey);
        if (target.legacyNameKeyToRemove != null) {
            legacyPlayerGroupsByName.remove(target.legacyNameKeyToRemove);
        }
        savePlayerEntry(target.uuidKey, target.displayName, groupKey, target.legacyNameKeyToRemove);

        if (target.onlinePlayer != null) {
            apply(target.onlinePlayer);
            target.onlinePlayer.updateCommands();
            Bukkit.getPluginManager().callEvent(new PlayerGroupUpdateEvent(target.onlinePlayer));
        }
    }

    public void applyLiveUpdatesToOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
            player.updateCommands();
            Bukkit.getPluginManager().callEvent(new PlayerGroupUpdateEvent(player));
        }
    }

    private GroupData getGroupData(Player player) {
        String groupName = getGroup(player);
        return groups.getOrDefault(groupName, GroupData.denyAll(""));
    }

    private String normalizeCommand(String command) {
        if (command == null || command.isBlank()) {
            return "";
        }

        String clean = command.startsWith("/") ? command.substring(1) : command;
        String[] parts = clean.split("\\s+", 2);
        return parts[0].toLowerCase(Locale.ROOT);
    }

    private TargetPlayer resolveTargetPlayer(String playerOrUuid) {
        String input = playerOrUuid.toLowerCase(Locale.ROOT);

        if (isUuid(input)) {
            UUID uuid = UUID.fromString(input);
            Player online = Bukkit.getPlayer(uuid);
            String displayName = online != null ? online.getName() : input;
            return new TargetPlayer(input, displayName, online, null);
        }

        Player onlineByName = Bukkit.getPlayerExact(playerOrUuid);
        if (onlineByName != null) {
            String legacyKey = playerOrUuid.toLowerCase(Locale.ROOT);
            return new TargetPlayer(
                    onlineByName.getUniqueId().toString().toLowerCase(Locale.ROOT),
                    onlineByName.getName(),
                    onlineByName,
                    legacyKey
            );
        }

        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerOrUuid);
        if (offlinePlayer == null || (!offlinePlayer.hasPlayedBefore() && !offlinePlayer.isOnline())) {
            return null;
        }

        String uuidKey = offlinePlayer.getUniqueId().toString().toLowerCase(Locale.ROOT);
        String name = offlinePlayer.getName() != null ? offlinePlayer.getName() : playerOrUuid;
        return new TargetPlayer(uuidKey, name, offlinePlayer.getPlayer(), playerOrUuid.toLowerCase(Locale.ROOT));
    }

    private void syncPlayerIdentity(Player player) {
        String uuidKey = player.getUniqueId().toString().toLowerCase(Locale.ROOT);
        String currentName = player.getName();
        String group = playerGroupsByUuid.get(uuidKey);
        String legacyKey = currentName.toLowerCase(Locale.ROOT);

        if (group == null) {
            group = legacyPlayerGroupsByName.get(legacyKey);
        }
        if (group == null) {
            group = defaultGroup;
        }

        playerGroupsByUuid.put(uuidKey, group.toLowerCase(Locale.ROOT));
        legacyPlayerGroupsByName.remove(legacyKey);
        savePlayerEntry(uuidKey, currentName, group.toLowerCase(Locale.ROOT), legacyKey);
    }

    private boolean isUuid(String value) {
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    private void savePlayerEntry(String uuidKey, String playerName, String groupKey, String legacyNameKeyToRemove) {
        File file = new File(plugin.getDataFolder(), FILE_NAME);
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        cfg.set("players." + uuidKey + ".group", groupKey);
        cfg.set("players." + uuidKey + ".name", playerName);
        if (legacyNameKeyToRemove != null && !legacyNameKeyToRemove.isBlank()) {
            cfg.set("players." + legacyNameKeyToRemove, null);
        }

        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Konnte permissions.yml nicht speichern: " + e.getMessage());
        }
    }

    private void ensurePermissionsFile() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Konnte Plugin-Datenordner nicht erstellen.");
            return;
        }

        File permissionsFile = new File(plugin.getDataFolder(), FILE_NAME);
        File legacyGroupsFile = new File(plugin.getDataFolder(), "groups.yml");

        if (!permissionsFile.exists() && legacyGroupsFile.exists()) {
            try {
                Files.copy(legacyGroupsFile.toPath(), permissionsFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                plugin.getLogger().info("groups.yml wurde nach permissions.yml migriert.");
            } catch (IOException e) {
                plugin.getLogger().warning("Migration groups.yml -> permissions.yml fehlgeschlagen: " + e.getMessage());
            }
        }

        if (!permissionsFile.exists()) {
            plugin.saveResource(FILE_NAME, false);
        }

        try {
            if (!permissionsFile.exists() && !permissionsFile.createNewFile()) {
                plugin.getLogger().warning("Konnte permissions.yml nicht erstellen.");
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Fehler beim Erstellen von permissions.yml: " + e.getMessage());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        syncPlayerIdentity(event.getPlayer());
        apply(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clear(event.getPlayer());
    }

    private void syncTemporaryOp(Player player, boolean shouldBeTemporaryOp) {
        UUID uuid = player.getUniqueId();
        if (shouldBeTemporaryOp) {
            if (!player.isOp()) {
                player.setOp(true);
                temporaryOpPlayers.add(uuid);
            }
            return;
        }

        if (temporaryOpPlayers.remove(uuid)) {
            player.setOp(false);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("server.permission")) {
            if (!hasControlPermission(sender)) {
                sender.sendMessage("\u00a7cDafuer hast du keine Rechte.");
                return true;
            }
        }

        if (command.getName().equalsIgnoreCase("reloadpermissions")
                || command.getName().equalsIgnoreCase("permissionsreload")) {
            reload();
            applyLiveUpdatesToOnlinePlayers();
            sender.sendMessage("\u00a7apermissions.yml wurde neu geladen und angewendet.");
            return true;
        }

        if (!command.getName().equalsIgnoreCase("setgroup")) {
            return false;
        }

        if (args.length != 2) {
            sender.sendMessage("\u00a7cVerwendung: /setgroup <name|uuid> <gruppe>");
            return true;
        }

        String playerKey = args[0];
        String group = args[1].toLowerCase(Locale.ROOT);

        if (!hasGroup(group)) {
            sender.sendMessage("\u00a7cDiese Gruppe existiert nicht: \u00a7f" + group);
            return true;
        }

        TargetPlayer target = resolveTargetPlayer(playerKey);
        if (target == null) {
            sender.sendMessage("\u00a7cSpieler nicht gefunden. Nutze UUID oder einen Spieler, der bereits auf dem Server war.");
            return true;
        }

        setGroup(playerKey, group);
        sender.sendMessage("\u00a7aGruppe gesetzt: \u00a7f" + playerKey + " \u00a77-> \u00a7f" + group);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!hasControlPermission(sender)) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            List<String> suggestions = new ArrayList<>();
            for (Player player : Bukkit.getOnlinePlayers()) {
                suggestions.add(player.getName());
            }
            return suggestions;
        }

        if (args.length == 2) {
            return new ArrayList<>(groups.keySet());
        }

        return Collections.emptyList();
    }

    private boolean hasControlPermission(CommandSender sender) {
        if (sender.hasPermission("server.permission")) {
            return true;
        }

        if (!(sender instanceof Player player)) {
            return false;
        }

        if (isBypass(player)) {
            return true;
        }

        GroupData groupData = getGroupData(player);
        return groupData.permissions.contains("*")
                || groupData.permissions.contains("server.*")
                || groupData.permissions.contains("server.permission")
                || groupData.allowAllCommands;
    }

    private boolean hasControlPermission(Player player) {
        if (player.hasPermission("server.permission")) {
            return true;
        }

        if (isBypass(player)) {
            return true;
        }

        GroupData groupData = getGroupData(player);
        return groupData.permissions.contains("*")
                || groupData.permissions.contains("server.*")
                || groupData.permissions.contains("server.permission")
                || groupData.allowAllCommands;
    }

    private boolean isControlCommand(String command) {
        return command.equals("setgroup")
                || command.equals("reloadpermissions")
                || command.equals("permissionsreload");
    }

    private static class TargetPlayer {
        private final String uuidKey;
        private final String displayName;
        private final Player onlinePlayer;
        private final String legacyNameKeyToRemove;

        private TargetPlayer(String uuidKey, String displayName, Player onlinePlayer, String legacyNameKeyToRemove) {
            this.uuidKey = uuidKey;
            this.displayName = displayName;
            this.onlinePlayer = onlinePlayer;
            this.legacyNameKeyToRemove = legacyNameKeyToRemove;
        }
    }

    private static class GroupData {
        private final String prefix;
        private final ChatColor tagColor;
        private final int weight;
        private final Set<String> permissions;
        private final boolean canUseCommands;
        private final boolean allowAllCommands;
        private final Set<String> allowedCommands;
        private final boolean allowAllTab;
        private final Set<String> allowedTab;

        private GroupData(String prefix,
                          ChatColor tagColor,
                          int weight,
                          Set<String> permissions,
                          boolean canUseCommands,
                          boolean allowAllCommands,
                          Set<String> allowedCommands,
                          boolean allowAllTab,
                          Set<String> allowedTab) {
            this.prefix = prefix;
            this.tagColor = tagColor;
            this.weight = weight;
            this.permissions = permissions;
            this.canUseCommands = canUseCommands;
            this.allowAllCommands = allowAllCommands;
            this.allowedCommands = allowedCommands;
            this.allowAllTab = allowAllTab;
            this.allowedTab = allowedTab;
        }

        private static GroupData from(ConfigurationSection section) {
            String prefix = section.getString("prefix", "").replace('&', '\u00a7');
            String configuredTagColor = section.getString("tag-color");
            if (configuredTagColor == null || configuredTagColor.isBlank()) {
                configuredTagColor = section.getString("name-color", "gray");
            }
            ChatColor tagColor = parseTagColor(configuredTagColor, prefix);
            int weight = section.getInt("weight", 0);

            Set<String> permissions = new LinkedHashSet<>();
            for (String permission : section.getStringList("permissions")) {
                if (permission != null && !permission.isBlank()) {
                    permissions.add(permission.toLowerCase(Locale.ROOT));
                }
            }

            boolean canUseCommands = section.getBoolean("commands.can-use", false);

            Set<String> allowedCommands = normalizeList(section.getStringList("commands.allowed"));
            boolean allowAllCommands = allowedCommands.contains("*");

            Set<String> allowedTab = normalizeList(section.getStringList("commands.tab"));
            boolean allowAllTab = allowedTab.contains("*");

            return new GroupData(prefix, tagColor, weight, permissions, canUseCommands, allowAllCommands, allowedCommands, allowAllTab, allowedTab);
        }

        private static Set<String> normalizeList(List<String> values) {
            Set<String> normalized = new LinkedHashSet<>();
            for (String value : values) {
                if (value == null || value.isBlank()) {
                    continue;
                }

                String cmd = value.startsWith("/") ? value.substring(1) : value;
                normalized.add(cmd.toLowerCase(Locale.ROOT));
            }
            return normalized;
        }

        private static GroupData denyAll(String prefix) {
            return new GroupData(prefix, ChatColor.GRAY, 0, Collections.emptySet(), false, false, Collections.emptySet(), false, Collections.emptySet());
        }

        private static ChatColor parseTagColor(String raw, String prefix) {
            if (raw == null || raw.isBlank()) {
                return ChatColor.GRAY;
            }

            String normalized = raw.trim();
            if (normalized.equalsIgnoreCase("group") || normalized.equalsIgnoreCase("prefix")) {
                return extractPrefixPrimaryColor(prefix, ChatColor.GRAY);
            }

            if ((normalized.startsWith("&") || normalized.startsWith("\u00a7")) && normalized.length() >= 2) {
                ChatColor byCode = ChatColor.getByChar(normalized.charAt(1));
                if (byCode != null && byCode.isColor()) {
                    return byCode;
                }
            }

            try {
                ChatColor byName = ChatColor.valueOf(normalized.toUpperCase(Locale.ROOT));
                if (byName.isColor()) {
                    return byName;
                }
            } catch (IllegalArgumentException ignored) {
            }

            return ChatColor.GRAY;
        }

        private static ChatColor extractPrefixPrimaryColor(String prefix, ChatColor fallback) {
            if (prefix == null || prefix.isBlank()) {
                return fallback;
            }

            for (int i = 0; i <= prefix.length() - 2; i++) {
                if (prefix.charAt(i) == '\u00a7') {
                    ChatColor byCode = ChatColor.getByChar(prefix.charAt(i + 1));
                    if (byCode != null && byCode.isColor()) {
                        return byCode;
                    }
                }
            }
            return fallback;
        }
    }
}
