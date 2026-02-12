package dev.lussuria.region.flag;

import dev.lussuria.region.model.FlagState;
import org.bukkit.Material;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RegionFlagRegistry {
    private final Map<String, RegionFlagDefinition> flags = new LinkedHashMap<>();

    public void registerFlag(String key, String displayName, Material material, FlagState defaultState) {
        String normalized = key.toLowerCase();
        if (flags.containsKey(normalized)) {
            throw new IllegalArgumentException("Flag already registered: " + key);
        }
        flags.put(normalized, new RegionFlagDefinition(normalized, displayName, material, defaultState));
    }

    public boolean isRegistered(String key) {
        return flags.containsKey(key.toLowerCase());
    }

    public RegionFlagDefinition get(String key) {
        return flags.get(key.toLowerCase());
    }

    public Collection<RegionFlagDefinition> all() {
        return Collections.unmodifiableCollection(flags.values());
    }
}
