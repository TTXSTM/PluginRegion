package dev.lussuria.region.listener;

import dev.lussuria.region.RegionPlugin;
import dev.lussuria.region.service.SelectionManager;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class SelectionWandListener implements Listener {
    private final RegionPlugin plugin;
    private final SelectionManager selectionManager;

    public SelectionWandListener(RegionPlugin plugin, SelectionManager selectionManager) {
        this.plugin = plugin;
        this.selectionManager = selectionManager;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (!plugin.isWand(event.getItem())) {
            return;
        }
        if (event.getClickedBlock() == null) {
            return;
        }

        Player player = event.getPlayer();
        Location location = event.getClickedBlock().getLocation().toBlockLocation();

        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            selectionManager.setFirst(player.getUniqueId(), location);
            player.sendMessage(ChatColor.GREEN + "First position set to " + format(location));
            event.setCancelled(true);
            return;
        }

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            selectionManager.setSecond(player.getUniqueId(), location);
            player.sendMessage(ChatColor.GREEN + "Second position set to " + format(location));
            event.setCancelled(true);
        }
    }

    private String format(Location location) {
        return "(" + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ() + ")";
    }
}
