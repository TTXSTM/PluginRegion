package dev.lussuria.region.listener;

import dev.lussuria.region.RegionPlugin;
import dev.lussuria.region.model.Region;
import dev.lussuria.region.service.RegionService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerMovementListener implements Listener {
    private final RegionPlugin plugin;
    private final RegionService regionService;
    private final Map<UUID, String> lastRegionByPlayer = new ConcurrentHashMap<>();

    public PlayerMovementListener(RegionPlugin plugin, RegionService regionService) {
        this.plugin = plugin;
        this.regionService = regionService;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getWorld() == null || event.getTo().getWorld() == null) {
            return;
        }
        if (event.getFrom().getWorld().equals(event.getTo().getWorld())
                && event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }

        Player player = event.getPlayer();
        Region current = regionService.getAt(event.getTo());
        String previousName = lastRegionByPlayer.get(player.getUniqueId());
        String currentName = current == null ? null : current.getName().toLowerCase();

        if (previousName != null && previousName.equals(currentName)) {
            return;
        }

        if (currentName == null) {
            lastRegionByPlayer.remove(player.getUniqueId());
            return;
        }

        lastRegionByPlayer.put(player.getUniqueId(), currentName);
        if (plugin.isEnterTitleEnabled()) {
            player.sendTitle(current.getName(), "", 5, 30, 10);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastRegionByPlayer.remove(event.getPlayer().getUniqueId());
    }
}
