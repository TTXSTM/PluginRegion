package dev.lussuria.region;

import dev.lussuria.region.command.RegionCommand;
import dev.lussuria.region.db.DatabaseManager;
import dev.lussuria.region.db.RegionRepository;
import dev.lussuria.region.flag.RegionFlagDefinition;
import dev.lussuria.region.flag.RegionFlagRegistry;
import dev.lussuria.region.listener.ChatPromptListener;
import dev.lussuria.region.listener.PlayerMovementListener;
import dev.lussuria.region.listener.ProtectionListener;
import dev.lussuria.region.listener.SelectionWandListener;
import dev.lussuria.region.menu.MenuManager;
import dev.lussuria.region.model.FlagState;
import dev.lussuria.region.model.Region;
import dev.lussuria.region.service.ChatPromptService;
import dev.lussuria.region.service.RegionProtectionService;
import dev.lussuria.region.service.RegionService;
import dev.lussuria.region.service.SelectionManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.SQLException;
import java.util.logging.Level;

public final class RegionPlugin extends JavaPlugin {
    private NamespacedKey wandKey;
    private String wandName;
    private boolean particlePreviewEnabled;
    private boolean enterTitleEnabled;

    private DatabaseManager databaseManager;
    private RegionFlagRegistry flagRegistry;
    private RegionService regionService;
    private RegionProtectionService protectionService;
    private SelectionManager selectionManager;
    private ChatPromptService chatPromptService;
    private MenuManager menuManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wandKey = new NamespacedKey(this, "region_wand");
        wandName = ChatColor.translateAlternateColorCodes('&', getConfig().getString("wand-name", "&aRegion Wand"));
        particlePreviewEnabled = getConfig().getBoolean("features.particle-preview", true);
        enterTitleEnabled = getConfig().getBoolean("features.enter-title", true);

        flagRegistry = new RegionFlagRegistry();
        registerDefaultFlags();

        selectionManager = new SelectionManager();
        chatPromptService = new ChatPromptService(this);

        try {
            setupDatabase();
            regionService = new RegionService(new RegionRepository(databaseManager), flagRegistry);
            regionService.loadRegions();
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE, "Failed to start plugin. Check MySQL settings/driver/build.", exception);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        protectionService = new RegionProtectionService(regionService, flagRegistry);
        menuManager = new MenuManager(this, regionService, flagRegistry, chatPromptService, selectionManager);

        Bukkit.getPluginManager().registerEvents(new SelectionWandListener(this, selectionManager), this);
        Bukkit.getPluginManager().registerEvents(new ProtectionListener(protectionService), this);
        Bukkit.getPluginManager().registerEvents(new ChatPromptListener(chatPromptService), this);
        Bukkit.getPluginManager().registerEvents(new PlayerMovementListener(this, regionService), this);
        Bukkit.getPluginManager().registerEvents(menuManager, this);

        RegionCommand regionCommand = new RegionCommand(this, regionService, selectionManager, menuManager, flagRegistry);
        PluginCommand command = getCommand("region");
        if (command != null) {
            command.setExecutor(regionCommand);
            command.setTabCompleter(regionCommand);
        } else {
            getLogger().severe("Command 'region' not found in plugin.yml");
        }

        getLogger().info("Region plugin enabled with " + regionService.allRegions().size() + " loaded regions.");
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) {
            databaseManager.close();
        }
    }

    public void registerFlag(String key, String displayName, Material material, FlagState defaultState) {
        flagRegistry.registerFlag(key, displayName, material, defaultState);
        if (regionService != null) {
            RegionFlagDefinition definition = flagRegistry.get(key);
            if (definition != null) {
                regionService.applyNewFlagToExistingRegions(definition);
            }
        }
    }

    public boolean isActionAllowed(Player player, Location location, String flagKey) {
        if (protectionService == null) {
            return true;
        }
        return protectionService.isAllowed(player, location, flagKey);
    }

    public ItemStack createWandItem() {
        ItemStack wand = new ItemStack(Material.STICK);
        ItemMeta meta = wand.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(wandName);
            meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
            wand.setItemMeta(meta);
        }
        return wand;
    }

    public boolean isWand(ItemStack item) {
        if (item == null || item.getType() != Material.STICK || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        Byte marked = meta.getPersistentDataContainer().get(wandKey, PersistentDataType.BYTE);
        return marked != null && marked == (byte) 1;
    }

    public void showRegionParticles(Player player, Region region) {
        if (!particlePreviewEnabled) {
            return;
        }
        World world = Bukkit.getWorld(region.getWorldId());
        if (world == null) {
            return;
        }

        new BukkitRunnable() {
            private int ticks;

            @Override
            public void run() {
                if (!player.isOnline() || ticks >= 20) {
                    cancel();
                    return;
                }
                spawnOutline(world, player, region);
                ticks++;
            }
        }.runTaskTimer(this, 0L, 10L);
    }

    public boolean isEnterTitleEnabled() {
        return enterTitleEnabled;
    }

    private void setupDatabase() throws SQLException {
        String host = getConfig().getString("mysql.host", "127.0.0.1");
        int port = getConfig().getInt("mysql.port", 3306);
        String database = getConfig().getString("mysql.database", "minecraft");
        String user = getConfig().getString("mysql.user", "root");
        String password = getConfig().getString("mysql.password", "password");
        int poolSize = Math.max(2, getConfig().getInt("mysql.pool-size", 10));

        databaseManager = new DatabaseManager(host, port, database, user, password, poolSize);
        new RegionRepository(databaseManager).createSchema();
    }

    private void registerDefaultFlags() {
        registerFlag("block_break", "Block Break", Material.IRON_PICKAXE, FlagState.WHITELIST);
        registerFlag("block_place", "Block Place", Material.BRICKS, FlagState.WHITELIST);
        registerFlag("interact", "Interact", Material.LEVER, FlagState.WHITELIST);
        registerFlag("entity_damage", "Entity Damage", Material.IRON_SWORD, FlagState.WHITELIST);
    }

    private void spawnOutline(World world, Player player, Region region) {
        int minX = region.getMinX();
        int minY = region.getMinY();
        int minZ = region.getMinZ();
        int maxX = region.getMaxX();
        int maxY = region.getMaxY();
        int maxZ = region.getMaxZ();

        int stepX = Math.max(1, Math.abs(maxX - minX) / 30);
        int stepY = Math.max(1, Math.abs(maxY - minY) / 20);
        int stepZ = Math.max(1, Math.abs(maxZ - minZ) / 30);

        double topY = maxY + 1.1;
        for (int x = minX; x <= maxX; x += stepX) {
            world.spawnParticle(Particle.END_ROD, x + 0.5, topY, minZ + 0.5, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.END_ROD, x + 0.5, topY, maxZ + 0.5, 1, 0, 0, 0, 0);
        }
        for (int z = minZ; z <= maxZ; z += stepZ) {
            world.spawnParticle(Particle.END_ROD, minX + 0.5, topY, z + 0.5, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.END_ROD, maxX + 0.5, topY, z + 0.5, 1, 0, 0, 0, 0);
        }
        for (int y = minY; y <= maxY; y += stepY) {
            world.spawnParticle(Particle.END_ROD, minX + 0.5, y + 0.2, minZ + 0.5, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.END_ROD, minX + 0.5, y + 0.2, maxZ + 0.5, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.END_ROD, maxX + 0.5, y + 0.2, minZ + 0.5, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.END_ROD, maxX + 0.5, y + 0.2, maxZ + 0.5, 1, 0, 0, 0, 0);
        }
    }
}
