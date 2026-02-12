package dev.lussuria.region.command;

import dev.lussuria.region.RegionPlugin;
import dev.lussuria.region.flag.RegionFlagDefinition;
import dev.lussuria.region.flag.RegionFlagRegistry;
import dev.lussuria.region.menu.MenuManager;
import dev.lussuria.region.model.FlagState;
import dev.lussuria.region.model.Region;
import dev.lussuria.region.service.RegionService;
import dev.lussuria.region.service.SelectionManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

public final class RegionCommand implements CommandExecutor, TabCompleter {
    private final RegionPlugin plugin;
    private final RegionService regionService;
    private final SelectionManager selectionManager;
    private final MenuManager menuManager;
    private final RegionFlagRegistry flagRegistry;

    public RegionCommand(
            RegionPlugin plugin,
            RegionService regionService,
            SelectionManager selectionManager,
            MenuManager menuManager,
            RegionFlagRegistry flagRegistry
    ) {
        this.plugin = plugin;
        this.regionService = regionService;
        this.selectionManager = selectionManager;
        this.menuManager = menuManager;
        this.flagRegistry = flagRegistry;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Only players can open menus.");
                return true;
            }
            if (!player.hasPermission("region.menu")) {
                player.sendMessage(ChatColor.RED + "No permission: region.menu");
                return true;
            }
            menuManager.openRegionsMenu(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("wand")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Only players can use this command.");
                return true;
            }
            if (!player.hasPermission("region.create")) {
                player.sendMessage(ChatColor.RED + "No permission: region.create");
                return true;
            }
            player.getInventory().addItem(plugin.createWandItem());
            player.sendMessage(ChatColor.GREEN + "Region wand received.");
            return true;
        }

        if (sub.equals("create")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Only players can create regions.");
                return true;
            }
            if (!player.hasPermission("region.create")) {
                player.sendMessage(ChatColor.RED + "No permission: region.create");
                return true;
            }
            if (args.length < 2) {
                player.sendMessage(ChatColor.RED + "Usage: /region create <name>");
                return true;
            }
            SelectionManager.Selection selection = selectionManager.get(player.getUniqueId());
            if (selection == null || !selection.isComplete()) {
                player.sendMessage(ChatColor.RED + "Select two points first with /region wand.");
                return true;
            }
            String error = regionService.createRegion(args[1], selection.getFirst(), selection.getSecond());
            if (error != null) {
                player.sendMessage(ChatColor.RED + error);
                return true;
            }
            Region created = regionService.getByName(args[1]);
            if (created != null) {
                String ownerAddError = regionService.addWhitelist(created, player.getUniqueId());
                if (ownerAddError != null && !ownerAddError.equalsIgnoreCase("User is already whitelisted.")) {
                    player.sendMessage(ChatColor.YELLOW + "Region created, but failed to add you to whitelist: " + ownerAddError);
                }
                plugin.showRegionParticles(player, created);
            }
            player.sendMessage(ChatColor.GREEN + "Region '" + args[1] + "' created.");
            return true;
        }

        if (sub.equals("add")) {
            if (!sender.hasPermission("region.add")) {
                sender.sendMessage(ChatColor.RED + "No permission: region.add");
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(ChatColor.RED + "Usage: /region add <name> <username>");
                return true;
            }
            Region region = regionService.getByName(args[1]);
            if (region == null) {
                sender.sendMessage(ChatColor.RED + "Region not found.");
                return true;
            }
            UUID userId = findUserId(args[2]);
            if (userId == null) {
                sender.sendMessage(ChatColor.RED + "Player not found (must be online or cached).");
                return true;
            }
            String error = regionService.addWhitelist(region, userId);
            if (error != null) {
                sender.sendMessage(ChatColor.RED + error);
                return true;
            }
            sender.sendMessage(ChatColor.GREEN + "User added to region whitelist.");
            return true;
        }

        if (sub.equals("remove")) {
            if (!sender.hasPermission("region.remove")) {
                sender.sendMessage(ChatColor.RED + "No permission: region.remove");
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(ChatColor.RED + "Usage: /region remove <name> <username>");
                return true;
            }
            Region region = regionService.getByName(args[1]);
            if (region == null) {
                sender.sendMessage(ChatColor.RED + "Region not found.");
                return true;
            }
            UUID userId = findUserId(args[2]);
            if (userId == null) {
                sender.sendMessage(ChatColor.RED + "Player not found (must be online or cached).");
                return true;
            }
            String error = regionService.removeWhitelist(region, userId);
            if (error != null) {
                sender.sendMessage(ChatColor.RED + error);
                return true;
            }
            sender.sendMessage(ChatColor.GREEN + "User removed from region whitelist.");
            return true;
        }

        if (sub.equals("whitelist")) {
            if (!sender.hasPermission("region.whitelist")) {
                sender.sendMessage(ChatColor.RED + "No permission: region.whitelist");
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage(ChatColor.RED + "Usage: /region whitelist <name>");
                return true;
            }
            Region region = regionService.getByName(args[1]);
            if (region == null) {
                sender.sendMessage(ChatColor.RED + "Region not found.");
                return true;
            }
            if (region.getWhitelist().isEmpty()) {
                sender.sendMessage(ChatColor.YELLOW + "Whitelist is empty.");
                return true;
            }
            List<String> names = new ArrayList<>();
            for (UUID userId : region.getWhitelist()) {
                OfflinePlayer player = Bukkit.getOfflinePlayer(userId);
                names.add(player.getName() == null ? userId.toString() : player.getName());
            }
            sender.sendMessage(ChatColor.AQUA + "Whitelist for '" + region.getName() + "': " + String.join(", ", names));
            return true;
        }

        if (sub.equals("flag")) {
            if (!sender.hasPermission("region.flag")) {
                sender.sendMessage(ChatColor.RED + "No permission: region.flag");
                return true;
            }
            if (args.length < 4) {
                sender.sendMessage(ChatColor.RED + "Usage: /region flag <name> <flag> <state>");
                return true;
            }
            Region region = regionService.getByName(args[1]);
            if (region == null) {
                sender.sendMessage(ChatColor.RED + "Region not found.");
                return true;
            }
            if (!flagRegistry.isRegistered(args[2])) {
                sender.sendMessage(ChatColor.RED + "Unknown flag. Use one of: " + flagRegistry.all().stream().map(RegionFlagDefinition::key).collect(Collectors.joining(", ")));
                return true;
            }
            FlagState state = FlagState.fromInput(args[3]);
            if (state == null) {
                sender.sendMessage(ChatColor.RED + "State must be one of: everyone, whitelist, none.");
                return true;
            }
            String error = regionService.setFlag(region, args[2], state);
            if (error != null) {
                sender.sendMessage(ChatColor.RED + error);
                return true;
            }
            sender.sendMessage(ChatColor.GREEN + "Flag updated.");
            return true;
        }

        Region region = regionService.getByName(args[0]);
        if (region != null) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Only players can open menus.");
                return true;
            }
            if (!player.hasPermission("region.menu")) {
                player.sendMessage(ChatColor.RED + "No permission: region.menu");
                return true;
            }
            menuManager.openRegionMenu(player, region);
            return true;
        }

        sender.sendMessage(ChatColor.RED + "Unknown region or subcommand.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> base = new ArrayList<>(List.of("create", "wand", "add", "remove", "whitelist", "flag"));
            for (Region region : regionService.allRegions()) {
                base.add(region.getName());
            }
            return filter(base, args[0]);
        }

        if (args.length == 2 && List.of("add", "remove", "whitelist", "flag").contains(args[0].toLowerCase(Locale.ROOT))) {
            return filter(regionService.allRegions().stream().map(Region::getName).collect(Collectors.toList()), args[1]);
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("flag")) {
            List<String> flags = flagRegistry.all().stream().map(RegionFlagDefinition::key).toList();
            return filter(flags, args[2]);
        }

        if (args.length == 4 && args[0].equalsIgnoreCase("flag")) {
            return filter(List.of("everyone", "whitelist", "none"), args[3]);
        }

        if (args.length == 3 && List.of("add", "remove").contains(args[0].toLowerCase(Locale.ROOT))) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[2]);
        }

        return Collections.emptyList();
    }

    private List<String> filter(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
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
}
