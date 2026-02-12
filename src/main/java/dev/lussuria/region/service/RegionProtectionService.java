package dev.lussuria.region.service;

import dev.lussuria.region.flag.RegionFlagDefinition;
import dev.lussuria.region.flag.RegionFlagRegistry;
import dev.lussuria.region.model.FlagState;
import dev.lussuria.region.model.Region;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class RegionProtectionService {
    private final RegionService regionService;
    private final RegionFlagRegistry flagRegistry;

    public RegionProtectionService(RegionService regionService, RegionFlagRegistry flagRegistry) {
        this.regionService = regionService;
        this.flagRegistry = flagRegistry;
    }

    public boolean isAllowed(Player player, Location location, String flagKey) {
        if (player.hasPermission("region.bypass")) {
            return true;
        }

        Region region = regionService.getAt(location);
        if (region == null) {
            return true;
        }

        RegionFlagDefinition definition = flagRegistry.get(flagKey);
        if (definition == null) {
            return true;
        }

        FlagState state = region.getFlagState(definition.key(), definition.defaultState());
        return switch (state) {
            case EVERYONE -> true;
            case WHITELIST -> region.isWhitelisted(player.getUniqueId());
            case NONE -> false;
        };
    }
}
