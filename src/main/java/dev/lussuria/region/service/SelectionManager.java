package dev.lussuria.region.service;

import org.bukkit.Location;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SelectionManager {
    private final Map<UUID, Selection> selections = new ConcurrentHashMap<>();

    public void setFirst(UUID playerId, Location location) {
        selections.computeIfAbsent(playerId, ignored -> new Selection()).setFirst(location);
    }

    public void setSecond(UUID playerId, Location location) {
        selections.computeIfAbsent(playerId, ignored -> new Selection()).setSecond(location);
    }

    public Selection get(UUID playerId) {
        return selections.get(playerId);
    }

    public boolean hasCompleteSelection(UUID playerId) {
        Selection selection = selections.get(playerId);
        return selection != null && selection.isComplete();
    }

    public void clear(UUID playerId) {
        selections.remove(playerId);
    }

    public static final class Selection {
        private Location first;
        private Location second;

        public Location getFirst() {
            return first;
        }

        public void setFirst(Location first) {
            this.first = first == null ? null : first.toBlockLocation();
        }

        public Location getSecond() {
            return second;
        }

        public void setSecond(Location second) {
            this.second = second == null ? null : second.toBlockLocation();
        }

        public boolean isComplete() {
            if (first == null || second == null) {
                return false;
            }
            return first.getWorld() != null && first.getWorld().equals(second.getWorld());
        }
    }
}
