package space.ashalinux.server.Core.RandomTeleport;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import space.ashalinux.server.Core.Tags.Tags;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class RandomTeleport implements Listener {

    private static final String MENU_TITLE = "Zufallsteleport";
    private static final String KEY_WORLD = "rtp_world";
    private static final int MAX_ATTEMPTS = 250;
    private static final int END_MAIN_ISLAND_RADIUS = 220;
    private static final Set<Material> DENIED_GROUND = Set.of(
            Material.AIR,
            Material.CAVE_AIR,
            Material.VOID_AIR,
            Material.BEDROCK,
            Material.DIRT,
            Material.STONE,
            Material.DEEPSLATE,
            Material.GRAVEL,
            Material.GRANITE,
            Material.DIORITE,
            Material.ANDESITE,
            Material.CALCITE,
            Material.SMOOTH_BASALT,
            Material.AMETHYST_BLOCK,
            Material.LAVA,
            Material.MAGMA_BLOCK,
            Material.WATER,
            Material.FIRE
    );
    private static final Set<Material> END_ALLOWED_GROUND = Set.of(
            Material.END_STONE,
            Material.OBSIDIAN
    );

    private final JavaPlugin plugin;
    private final NamespacedKey worldKey;

    public RandomTeleport(JavaPlugin plugin) {
        this.plugin = plugin;
        this.worldKey = new NamespacedKey(plugin, KEY_WORLD);
    }

    @EventHandler
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (player.isSneaking()) {
            return;
        }

        event.setCancelled(true);
        player.openInventory(createMenu());
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (isTeleportMenu(event.getView())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!isTeleportMenu(event.getView())) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        player.closeInventory();

        if (clicked == null || clicked.getType() == Material.AIR || clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) {
            return;
        }

        ItemMeta meta = clicked.getItemMeta();
        if (meta == null) {
            return;
        }

        String worldName = meta.getPersistentDataContainer().get(worldKey, PersistentDataType.STRING);
        if (worldName == null || worldName.isBlank()) {
            return;
        }

        randomTeleport(player, worldName);
    }

    private Inventory createMenu() {
        Inventory inventory = Bukkit.createInventory((InventoryHolder) null, org.bukkit.event.inventory.InventoryType.HOPPER, MENU_TITLE);
        inventory.setItem(1, createPane());
        inventory.setItem(3, createPane());

        inventory.setItem(0, createTeleportItem(
                Material.GRASS_BLOCK,
                "&fZufallsteleport in die &aOverworld",
                List.of("&8-> &7Zufallsteleport in die Overworld &8(Farmwelt)", "", "&8random_teleport"),
                "world"
        ));
        inventory.setItem(2, createTeleportItem(
                Material.NETHERRACK,
                "&fZufallsteleport in den &cNether",
                List.of("&8-> &7Zufallsteleport in den Nether", "", "&8random_teleport"),
                "world_nether"
        ));
        inventory.setItem(4, createTeleportItem(
                Material.END_STONE,
                "&fZufallsteleport zum &eEnd",
                List.of("&8-> &7Zufallsteleport zum End", "", "&8random_teleport"),
                "world_the_end"
        ));
        return inventory;
    }

    private ItemStack createPane() {
        ItemStack stack = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = Objects.requireNonNull(stack.getItemMeta());
        meta.setDisplayName(color("&r"));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack createTeleportItem(Material material, String name, List<String> lore, String worldName) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = Objects.requireNonNull(stack.getItemMeta());
        meta.setDisplayName(color(name));
        meta.setLore(lore.stream().map(this::color).toList());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(worldKey, PersistentDataType.STRING, worldName);
        stack.setItemMeta(meta);
        return stack;
    }

    private boolean isTeleportMenu(InventoryView view) {
        return MENU_TITLE.equals(view.getTitle());
    }

    private String color(String input) {
        return ChatColor.translateAlternateColorCodes('&', input);
    }

    private void randomTeleport(Player player, String worldName) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            player.sendMessage(Tags.prefix() + "\u00a7cWelt nicht gefunden: \u00a7f" + worldName);
            return;
        }

        int minY = getMinSearchY(worldName);
        int maxY = getMaxSearchY(worldName);
        int worldMin = world.getMinHeight();
        int worldMax = world.getMaxHeight() - 2;
        minY = Math.max(minY, worldMin);
        maxY = Math.min(maxY, worldMax);

        if (minY > maxY) {
            player.sendMessage(Tags.prefix() + "\u00a7cKeine gueltige Hoehe fuer Teleport gefunden.");
            return;
        }

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            org.bukkit.Location destination;
            if ("world_the_end".equals(worldName)) {
                int x = ThreadLocalRandom.current().nextInt(-END_MAIN_ISLAND_RADIUS, END_MAIN_ISLAND_RADIUS + 1);
                int z = ThreadLocalRandom.current().nextInt(-END_MAIN_ISLAND_RADIUS, END_MAIN_ISLAND_RADIUS + 1);
                destination = findSafeEndLocation(world, x, z);
            } else {
                int x = ThreadLocalRandom.current().nextInt(-1024, 1025);
                int z = ThreadLocalRandom.current().nextInt(-1024, 1025);
                int startY = ThreadLocalRandom.current().nextInt(minY, maxY + 1);
                destination = findSafeLocation(world, x, z, minY, maxY, startY);
            }

            if (destination == null) {
                continue;
            }

            player.teleport(destination);
            if (!player.getLocation().clone().add(new Vector(0.0, -0.5, 0.0)).getBlock().isSolid()) {
                continue;
            }
            return;
        }

        player.sendMessage(Tags.prefix() + "\u00a7cKein sicherer Teleportpunkt gefunden, bitte erneut versuchen.");
    }

    private org.bukkit.Location findSafeEndLocation(World world, int x, int z) {
        int y = world.getHighestBlockYAt(x, z);
        if (y <= world.getMinHeight()) {
            return null;
        }

        Material ground = world.getBlockAt(x, y, z).getType();
        if (!END_ALLOWED_GROUND.contains(ground)) {
            return null;
        }

        Material feet = world.getBlockAt(x, y + 1, z).getType();
        Material head = world.getBlockAt(x, y + 2, z).getType();
        if (!feet.isAir() || !head.isAir()) {
            return null;
        }

        return new org.bukkit.Location(world, x + 0.5, y + 1, z + 0.5);
    }

    private org.bukkit.Location findSafeLocation(World world, int x, int z, int minY, int maxY, int startY) {
        // Keep the script behavior first: search upward from the random Y.
        for (int y = startY; y <= maxY; y++) {
            Material feet = world.getBlockAt(x, y, z).getType();
            Material head = world.getBlockAt(x, y + 1, z).getType();
            Material below = world.getBlockAt(x, y - 1, z).getType();

            if (!feet.isAir() || !head.isAir()) {
                continue;
            }
            if (DENIED_GROUND.contains(below)) {
                continue;
            }
            if (!below.isSolid()) {
                continue;
            }

            return new org.bukkit.Location(world, x + 0.5, y, z + 0.5);
        }

        // Fallback: if nothing found above (common in The End), also scan downward.
        for (int y = startY - 1; y >= minY; y--) {
            Material feet = world.getBlockAt(x, y, z).getType();
            Material head = world.getBlockAt(x, y + 1, z).getType();
            Material below = world.getBlockAt(x, y - 1, z).getType();

            if (!feet.isAir() || !head.isAir()) {
                continue;
            }
            if (DENIED_GROUND.contains(below)) {
                continue;
            }
            if (!below.isSolid()) {
                continue;
            }

            return new org.bukkit.Location(world, x + 0.5, y, z + 0.5);
        }
        return null;
    }

    private int getMinSearchY(String worldName) {
        return switch (worldName) {
            case "world_nether" -> 64;
            case "world_the_end" -> 64;
            default -> 0;
        };
    }

    private int getMaxSearchY(String worldName) {
        return switch (worldName) {
            case "world_nether" -> 128;
            case "world_the_end" -> 256;
            default -> 256;
        };
    }
}
