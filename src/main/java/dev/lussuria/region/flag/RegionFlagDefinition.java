package dev.lussuria.region.flag;

import dev.lussuria.region.model.FlagState;
import org.bukkit.Material;

public record RegionFlagDefinition(String key, String displayName, Material material, FlagState defaultState) {
    public RegionFlagDefinition {
        key = key.toLowerCase();
    }
}
