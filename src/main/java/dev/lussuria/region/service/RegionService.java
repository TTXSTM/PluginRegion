package dev.lussuria.region.service;

import dev.lussuria.region.db.RegionRepository;
import dev.lussuria.region.flag.RegionFlagDefinition;
import dev.lussuria.region.flag.RegionFlagRegistry;
import dev.lussuria.region.model.FlagState;
import dev.lussuria.region.model.Region;
import org.bukkit.Location;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class RegionService {
    private final RegionRepository repository;
    private final RegionFlagRegistry flagRegistry;
    private final Map<String, Region> regionsByName = new ConcurrentHashMap<>();

    public RegionService(RegionRepository repository, RegionFlagRegistry flagRegistry) {
        this.repository = repository;
        this.flagRegistry = flagRegistry;
    }

    public void loadRegions() throws SQLException {
        regionsByName.clear();
        for (Region region : repository.loadAllRegions()) {
            ensureDefaultFlags(region, true);
            regionsByName.put(region.getNameLower(), region);
        }
    }

    public Collection<Region> allRegions() {
        List<Region> regions = new ArrayList<>(regionsByName.values());
        regions.sort(Comparator.comparing(Region::getName, String.CASE_INSENSITIVE_ORDER));
        return regions;
    }

    public Region getByName(String name) {
        if (name == null) {
            return null;
        }
        return regionsByName.get(name.toLowerCase());
    }

    public Region getAt(Location location) {
        if (location == null || location.getWorld() == null) {
            return null;
        }
        for (Region region : regionsByName.values()) {
            if (region.contains(location)) {
                return region;
            }
        }
        return null;
    }

    public String createRegion(String name, Location first, Location second) {
        if (!isValidName(name)) {
            return "Region name must be 1-32 chars and contain only letters, numbers, '_' or '-'.";
        }
        if (getByName(name) != null) {
            return "Region with that name already exists.";
        }
        if (first == null || second == null || first.getWorld() == null || second.getWorld() == null || !first.getWorld().equals(second.getWorld())) {
            return "You must select two corners in the same world first.";
        }

        Region region = new Region(
                0,
                name,
                first.getWorld().getUID(),
                first.getBlockX(),
                first.getBlockY(),
                first.getBlockZ(),
                second.getBlockX(),
                second.getBlockY(),
                second.getBlockZ()
        );

        for (Region existing : regionsByName.values()) {
            if (region.intersects(existing)) {
                return "Selection overlaps region '" + existing.getName() + "'.";
            }
        }

        if (!repository.insertRegion(region)) {
            return "Failed to save region to MySQL.";
        }

        ensureDefaultFlags(region, true);
        regionsByName.put(region.getNameLower(), region);
        return null;
    }

    public String renameRegion(Region region, String newName) {
        if (region == null) {
            return "Region not found.";
        }
        if (!isValidName(newName)) {
            return "Region name must be 1-32 chars and contain only letters, numbers, '_' or '-'.";
        }
        Region existing = getByName(newName);
        if (existing != null && existing != region) {
            return "Region with that name already exists.";
        }

        if (!repository.renameRegion(region.getId(), newName)) {
            return "Failed to rename region in MySQL.";
        }

        regionsByName.remove(region.getNameLower());
        region.setName(newName);
        regionsByName.put(region.getNameLower(), region);
        return null;
    }

    public String redefineRegion(Region region, Location first, Location second) {
        if (region == null) {
            return "Region not found.";
        }
        if (first == null || second == null || first.getWorld() == null || second.getWorld() == null || !first.getWorld().equals(second.getWorld())) {
            return "You must select two corners in the same world first.";
        }
        if (!region.getWorldId().equals(first.getWorld().getUID())) {
            return "Region world cannot be changed.";
        }

        Region candidate = new Region(
                region.getId(),
                region.getName(),
                region.getWorldId(),
                first.getBlockX(),
                first.getBlockY(),
                first.getBlockZ(),
                second.getBlockX(),
                second.getBlockY(),
                second.getBlockZ()
        );

        for (Region other : regionsByName.values()) {
            if (other == region) {
                continue;
            }
            if (candidate.intersects(other)) {
                return "Selection overlaps region '" + other.getName() + "'.";
            }
        }

        if (!repository.redefineRegion(
                region.getId(),
                candidate.getMinX(),
                candidate.getMinY(),
                candidate.getMinZ(),
                candidate.getMaxX(),
                candidate.getMaxY(),
                candidate.getMaxZ()
        )) {
            return "Failed to update region in MySQL.";
        }

        region.redefine(
                candidate.getMinX(),
                candidate.getMinY(),
                candidate.getMinZ(),
                candidate.getMaxX(),
                candidate.getMaxY(),
                candidate.getMaxZ()
        );
        return null;
    }

    public String addWhitelist(Region region, java.util.UUID userId) {
        if (region == null) {
            return "Region not found.";
        }
        if (region.isWhitelisted(userId)) {
            return "User is already whitelisted.";
        }
        if (!repository.addWhitelistUser(region.getId(), userId)) {
            return "Failed to update whitelist in MySQL.";
        }
        region.addWhitelisted(userId);
        return null;
    }

    public String removeWhitelist(Region region, java.util.UUID userId) {
        if (region == null) {
            return "Region not found.";
        }
        if (!region.isWhitelisted(userId)) {
            return "User is not whitelisted.";
        }
        if (!repository.removeWhitelistUser(region.getId(), userId)) {
            return "Failed to update whitelist in MySQL.";
        }
        region.removeWhitelisted(userId);
        return null;
    }

    public String setFlag(Region region, String flagKey, FlagState state) {
        if (region == null) {
            return "Region not found.";
        }
        RegionFlagDefinition definition = flagRegistry.get(flagKey);
        if (definition == null) {
            return "Unknown flag: " + flagKey;
        }
        if (!repository.saveFlagState(region.getId(), definition.key(), state)) {
            return "Failed to update flag in MySQL.";
        }
        region.setFlagState(definition.key(), state);
        return null;
    }

    public void applyNewFlagToExistingRegions(RegionFlagDefinition definition) {
        for (Region region : regionsByName.values()) {
            if (region.getFlags().containsKey(definition.key())) {
                continue;
            }
            region.setFlagState(definition.key(), definition.defaultState());
            repository.saveFlagState(region.getId(), definition.key(), definition.defaultState());
        }
    }

    private boolean isValidName(String input) {
        return input != null && input.matches("[A-Za-z0-9_-]{1,32}");
    }

    private void ensureDefaultFlags(Region region, boolean persistMissing) {
        for (RegionFlagDefinition definition : flagRegistry.all()) {
            if (region.getFlags().containsKey(definition.key())) {
                continue;
            }
            region.setFlagState(definition.key(), definition.defaultState());
            if (persistMissing) {
                repository.saveFlagState(region.getId(), definition.key(), definition.defaultState());
            }
        }
    }
}
