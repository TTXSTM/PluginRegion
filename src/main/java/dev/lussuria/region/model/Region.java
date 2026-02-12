package dev.lussuria.region.model;

import org.bukkit.Location;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Region {
    private int id;
    private String name;
    private final UUID worldId;
    private int minX;
    private int minY;
    private int minZ;
    private int maxX;
    private int maxY;
    private int maxZ;
    private final Set<UUID> whitelist;
    private final Map<String, FlagState> flags;

    public Region(int id, String name, UUID worldId, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.id = id;
        this.name = name;
        this.worldId = worldId;
        this.minX = Math.min(minX, maxX);
        this.minY = Math.min(minY, maxY);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxY = Math.max(minY, maxY);
        this.maxZ = Math.max(minZ, maxZ);
        this.whitelist = ConcurrentHashMap.newKeySet();
        this.flags = new ConcurrentHashMap<>();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public String getNameLower() {
        return name.toLowerCase();
    }

    public void setName(String name) {
        this.name = name;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public int getMinX() {
        return minX;
    }

    public int getMinY() {
        return minY;
    }

    public int getMinZ() {
        return minZ;
    }

    public int getMaxX() {
        return maxX;
    }

    public int getMaxY() {
        return maxY;
    }

    public int getMaxZ() {
        return maxZ;
    }

    public void redefine(int firstX, int firstY, int firstZ, int secondX, int secondY, int secondZ) {
        this.minX = Math.min(firstX, secondX);
        this.minY = Math.min(firstY, secondY);
        this.minZ = Math.min(firstZ, secondZ);
        this.maxX = Math.max(firstX, secondX);
        this.maxY = Math.max(firstY, secondY);
        this.maxZ = Math.max(firstZ, secondZ);
    }

    public boolean contains(Location location) {
        if (location.getWorld() == null) {
            return false;
        }
        if (!location.getWorld().getUID().equals(worldId)) {
            return false;
        }
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        return x >= minX && x <= maxX
                && y >= minY && y <= maxY
                && z >= minZ && z <= maxZ;
    }

    public boolean intersects(Region other) {
        if (!worldId.equals(other.worldId)) {
            return false;
        }
        return minX <= other.maxX && maxX >= other.minX
                && minY <= other.maxY && maxY >= other.minY
                && minZ <= other.maxZ && maxZ >= other.minZ;
    }

    public Set<UUID> getWhitelist() {
        return whitelist;
    }

    public boolean isWhitelisted(UUID uniqueId) {
        return whitelist.contains(uniqueId);
    }

    public void addWhitelisted(UUID uniqueId) {
        whitelist.add(uniqueId);
    }

    public void removeWhitelisted(UUID uniqueId) {
        whitelist.remove(uniqueId);
    }

    public Map<String, FlagState> getFlags() {
        return flags;
    }

    public FlagState getFlagState(String flagKey, FlagState defaultState) {
        return flags.getOrDefault(flagKey.toLowerCase(), defaultState);
    }

    public void setFlagState(String flagKey, FlagState state) {
        flags.put(flagKey.toLowerCase(), state);
    }
}
