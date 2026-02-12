package dev.lussuria.region.menu;

import dev.lussuria.region.RegionPlugin;
import dev.lussuria.region.flag.RegionFlagDefinition;
import dev.lussuria.region.flag.RegionFlagRegistry;
import dev.lussuria.region.model.FlagState;
import dev.lussuria.region.model.Region;
import dev.lussuria.region.service.ChatPromptService;
import dev.lussuria.region.service.RegionService;
import dev.lussuria.region.service.SelectionManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class MenuManager implements Listener {
    private final RegionPlugin plugin;
    private final RegionService regionService;
    private final RegionFlagRegistry flagRegistry;
    private final ChatPromptService chatPromptService;
    private final SelectionManager selectionManager;

    public MenuManager(
            RegionPlugin plugin,
            RegionService regionService,
            RegionFlagRegistry flagRegistry,
            ChatPromptService chatPromptService,
            SelectionManager selectionManager
    ) {
        this.plugin = plugin;
        this.regionService = regionService;
        this.flagRegistry = flagRegistry;
        this.chatPromptService = chatPromptService;
        this.selectionManager = selectionManager;
    }

    public void openRegionsMenu(Player player) {
        openRegionsMenu(player, 0);
    }

    public void openRegionMenu(Player player, Region region) {
        RegionMenuHolder holder = new RegionMenuHolder(region.getName());
        Inventory inventory = Bukkit.createInventory(holder, 27, "Region: " + region.getName());
        holder.bind(inventory);
        inventory.setItem(10, namedItem(Material.NAME_TAG, ChatColor.GOLD + "Rename", List.of(ChatColor.GRAY + "Rename this region")));
        inventory.setItem(12, namedItem(Material.LIME_DYE, ChatColor.GREEN + "Whitelist add", List.of(ChatColor.GRAY + "Add a player to whitelist")));
        inventory.setItem(14, namedItem(Material.RED_DYE, ChatColor.RED + "Whitelist remove", List.of(ChatColor.GRAY + "Remove a player from whitelist")));
        inventory.setItem(16, namedItem(Material.WOODEN_AXE, ChatColor.YELLOW + "Redefine location", List.of(ChatColor.GRAY + "Use wand selection then click")));
        inventory.setItem(22, namedItem(Material.COMPARATOR, ChatColor.AQUA + "Edit flags", List.of(ChatColor.GRAY + "Open flags menu")));
        inventory.setItem(26, namedItem(Material.BARRIER, ChatColor.DARK_RED + "Back", List.of(ChatColor.GRAY + "Return to regions menu")));
        player.openInventory(inventory);
    }

    public void openFlagsMenu(Player player, Region region) {
        openFlagsMenu(player, region, 0);
    }

    private void openRegionsMenu(Player player, int page) {
        List<Region> regions = new ArrayList<>(regionService.allRegions());
        RegionsMenuHolder holder = new RegionsMenuHolder(page);
        Inventory inventory = Bukkit.createInventory(holder, 54, "Regions");
        holder.bind(inventory);

        int start = page * 45;
        int end = Math.min(regions.size(), start + 45);
        int slot = 0;

        for (int index = start; index < end; index++) {
            Region region = regions.get(index);
            List<String> lore = List.of(
                    ChatColor.GRAY + "Whitelist: " + region.getWhitelist().size() + " players",
                    ChatColor.DARK_GRAY + "Click to manage"
            );
            inventory.setItem(slot, namedItem(Material.GRASS_BLOCK, ChatColor.GREEN + region.getName(), lore));
            holder.slotToRegion.put(slot, region.getName());
            slot++;
        }

        if (page > 0) {
            inventory.setItem(45, namedItem(Material.ARROW, ChatColor.YELLOW + "Previous", Collections.emptyList()));
        }
        if (end < regions.size()) {
            inventory.setItem(53, namedItem(Material.ARROW, ChatColor.YELLOW + "Next", Collections.emptyList()));
        }
        inventory.setItem(49, namedItem(Material.BARRIER, ChatColor.DARK_RED + "Close", Collections.emptyList()));
        player.openInventory(inventory);
    }

    private void openFlagsMenu(Player player, Region region, int page) {
        List<RegionFlagDefinition> flags = new ArrayList<>(flagRegistry.all());
        FlagsMenuHolder holder = new FlagsMenuHolder(region.getName(), page);
        Inventory inventory = Bukkit.createInventory(holder, 54, "Flags: " + region.getName());
        holder.bind(inventory);

        int start = page * 45;
        int end = Math.min(flags.size(), start + 45);
        int slot = 0;

        for (int index = start; index < end; index++) {
            RegionFlagDefinition definition = flags.get(index);
            FlagState state = region.getFlagState(definition.key(), definition.defaultState());
            List<String> lore = List.of(
                    ChatColor.GRAY + "Current: " + state.displayName(),
                    ChatColor.DARK_GRAY + "Click to switch"
            );
            inventory.setItem(slot, namedItem(definition.material(), ChatColor.AQUA + definition.displayName(), lore));
            holder.slotToFlag.put(slot, definition.key());
            slot++;
        }

        if (page > 0) {
            inventory.setItem(45, namedItem(Material.ARROW, ChatColor.YELLOW + "Previous", Collections.emptyList()));
        }
        if (end < flags.size()) {
            inventory.setItem(53, namedItem(Material.ARROW, ChatColor.YELLOW + "Next", Collections.emptyList()));
        }
        inventory.setItem(49, namedItem(Material.BARRIER, ChatColor.DARK_RED + "Back", Collections.emptyList()));
        player.openInventory(inventory);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null) {
            return;
        }
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder == null) {
            return;
        }

        if (holder instanceof RegionsMenuHolder regionsHolder) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 49) {
                player.closeInventory();
                return;
            }
            if (slot == 45) {
                openRegionsMenu(player, Math.max(0, regionsHolder.page - 1));
                return;
            }
            if (slot == 53) {
                openRegionsMenu(player, regionsHolder.page + 1);
                return;
            }
            String regionName = regionsHolder.slotToRegion.get(slot);
            if (regionName == null) {
                return;
            }
            Region region = regionService.getByName(regionName);
            if (region == null) {
                player.sendMessage(ChatColor.RED + "Region no longer exists.");
                openRegionsMenu(player, 0);
                return;
            }
            openRegionMenu(player, region);
            return;
        }

        if (holder instanceof RegionMenuHolder regionHolder) {
            event.setCancelled(true);
            Region region = regionService.getByName(regionHolder.regionName);
            if (region == null) {
                player.closeInventory();
                player.sendMessage(ChatColor.RED + "Region no longer exists.");
                return;
            }

            int slot = event.getRawSlot();
            if (slot == 26) {
                openRegionsMenu(player);
                return;
            }
            if (slot == 22) {
                if (!player.hasPermission("region.flag")) {
                    player.sendMessage(ChatColor.RED + "No permission: region.flag");
                    return;
                }
                openFlagsMenu(player, region);
                return;
            }
            if (slot == 10) {
                if (!player.hasPermission("region.create")) {
                    player.sendMessage(ChatColor.RED + "No permission: region.create");
                    return;
                }
                chatPromptService.prompt(player, ChatColor.YELLOW + "Enter new name for region '" + region.getName() + "':", input -> {
                    if (isCancel(input)) {
                        player.sendMessage(ChatColor.GRAY + "Rename cancelled.");
                        return;
                    }
                    String error = regionService.renameRegion(region, input.trim());
                    if (error != null) {
                        player.sendMessage(ChatColor.RED + error);
                        return;
                    }
                    player.sendMessage(ChatColor.GREEN + "Region renamed to " + region.getName() + ".");
                    openRegionMenu(player, region);
                });
                return;
            }
            if (slot == 12) {
                if (!player.hasPermission("region.add")) {
                    player.sendMessage(ChatColor.RED + "No permission: region.add");
                    return;
                }
                chatPromptService.prompt(player, ChatColor.YELLOW + "Enter username to whitelist for '" + region.getName() + "':", input -> {
                    if (isCancel(input)) {
                        player.sendMessage(ChatColor.GRAY + "Whitelist add cancelled.");
                        return;
                    }
                    UUID userId = findUserId(input.trim());
                    if (userId == null) {
                        player.sendMessage(ChatColor.RED + "Player not found (must be online or cached)." );
                        return;
                    }
                    String error = regionService.addWhitelist(region, userId);
                    if (error != null) {
                        player.sendMessage(ChatColor.RED + error);
                        return;
                    }
                    player.sendMessage(ChatColor.GREEN + "User added to whitelist.");
                    openRegionMenu(player, region);
                });
                return;
            }
            if (slot == 14) {
                if (!player.hasPermission("region.remove")) {
                    player.sendMessage(ChatColor.RED + "No permission: region.remove");
                    return;
                }
                chatPromptService.prompt(player, ChatColor.YELLOW + "Enter username to remove from whitelist for '" + region.getName() + "':", input -> {
                    if (isCancel(input)) {
                        player.sendMessage(ChatColor.GRAY + "Whitelist remove cancelled.");
                        return;
                    }
                    UUID userId = findUserId(input.trim());
                    if (userId == null) {
                        player.sendMessage(ChatColor.RED + "Player not found (must be online or cached).");
                        return;
                    }
                    String error = regionService.removeWhitelist(region, userId);
                    if (error != null) {
                        player.sendMessage(ChatColor.RED + error);
                        return;
                    }
                    player.sendMessage(ChatColor.GREEN + "User removed from whitelist.");
                    openRegionMenu(player, region);
                });
                return;
            }
            if (slot == 16) {
                if (!player.hasPermission("region.create")) {
                    player.sendMessage(ChatColor.RED + "No permission: region.create");
                    return;
                }
                SelectionManager.Selection selection = selectionManager.get(player.getUniqueId());
                if (selection == null || !selection.isComplete()) {
                    player.sendMessage(ChatColor.RED + "Select two points with /region wand first.");
                    return;
                }
                String error = regionService.redefineRegion(region, selection.getFirst(), selection.getSecond());
                if (error != null) {
                    player.sendMessage(ChatColor.RED + error);
                    return;
                }
                player.sendMessage(ChatColor.GREEN + "Region location updated.");
                plugin.showRegionParticles(player, region);
                openRegionMenu(player, region);
            }
            return;
        }

        if (holder instanceof FlagsMenuHolder flagsHolder) {
            event.setCancelled(true);
            Region region = regionService.getByName(flagsHolder.regionName);
            if (region == null) {
                player.closeInventory();
                player.sendMessage(ChatColor.RED + "Region no longer exists.");
                return;
            }

            int slot = event.getRawSlot();
            if (slot == 49) {
                openRegionMenu(player, region);
                return;
            }
            if (slot == 45) {
                openFlagsMenu(player, region, Math.max(0, flagsHolder.page - 1));
                return;
            }
            if (slot == 53) {
                openFlagsMenu(player, region, flagsHolder.page + 1);
                return;
            }
            String flagKey = flagsHolder.slotToFlag.get(slot);
            if (flagKey == null) {
                return;
            }
            RegionFlagDefinition definition = flagRegistry.get(flagKey);
            if (definition == null) {
                return;
            }
            FlagState current = region.getFlagState(flagKey, definition.defaultState());
            FlagState next = nextState(current);
            String error = regionService.setFlag(region, flagKey, next);
            if (error != null) {
                player.sendMessage(ChatColor.RED + error);
                return;
            }
            openFlagsMenu(player, region, flagsHolder.page);
        }
    }

    private boolean isCancel(String input) {
        return "cancel".equalsIgnoreCase(input.trim());
    }

    private UUID findUserId(String username) {
        Player online = Bukkit.getPlayerExact(username);
        if (online != null) {
            return online.getUniqueId();
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(username);
        if (cached != null) {
            return cached.getUniqueId();
        }
        return null;
    }

    private FlagState nextState(FlagState current) {
        return switch (current) {
            case EVERYONE -> FlagState.WHITELIST;
            case WHITELIST -> FlagState.NONE;
            case NONE -> FlagState.EVERYONE;
        };
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setDisplayName(name);
        if (!lore.isEmpty()) {
            meta.setLore(lore);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private static final class RegionsMenuHolder implements InventoryHolder {
        private final int page;
        private final Map<Integer, String> slotToRegion = new HashMap<>();
        private Inventory inventory;

        private RegionsMenuHolder(int page) {
            this.page = page;
        }

        private void bind(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static final class RegionMenuHolder implements InventoryHolder {
        private final String regionName;
        private Inventory inventory;

        private RegionMenuHolder(String regionName) {
            this.regionName = regionName.toLowerCase(Locale.ROOT);
        }

        private void bind(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static final class FlagsMenuHolder implements InventoryHolder {
        private final String regionName;
        private final int page;
        private final Map<Integer, String> slotToFlag = new HashMap<>();
        private Inventory inventory;

        private FlagsMenuHolder(String regionName, int page) {
            this.regionName = regionName.toLowerCase(Locale.ROOT);
            this.page = page;
        }

        private void bind(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
