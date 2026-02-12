package dev.lussuria.region.db;

import dev.lussuria.region.model.FlagState;
import dev.lussuria.region.model.Region;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class RegionRepository {
    private final DatabaseManager databaseManager;

    public RegionRepository(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public void createSchema() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS regions (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        name VARCHAR(64) NOT NULL UNIQUE,
                        world_uuid VARCHAR(36) NOT NULL,
                        min_x INT NOT NULL,
                        min_y INT NOT NULL,
                        min_z INT NOT NULL,
                        max_x INT NOT NULL,
                        max_y INT NOT NULL,
                        max_z INT NOT NULL
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS region_whitelist (
                        region_id INT NOT NULL,
                        user_uuid VARCHAR(36) NOT NULL,
                        PRIMARY KEY (region_id, user_uuid),
                        FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE CASCADE
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS region_flags (
                        region_id INT NOT NULL,
                        flag_key VARCHAR(64) NOT NULL,
                        state VARCHAR(16) NOT NULL,
                        PRIMARY KEY (region_id, flag_key),
                        FOREIGN KEY (region_id) REFERENCES regions(id) ON DELETE CASCADE
                    )
                    """);
        }
    }

    public List<Region> loadAllRegions() throws SQLException {
        Map<Integer, Region> regionsById = new LinkedHashMap<>();

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM regions")) {
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    String worldString = resultSet.getString("world_uuid");
                    UUID worldId;
                    try {
                        worldId = UUID.fromString(worldString);
                    } catch (IllegalArgumentException ignored) {
                        continue;
                    }

                    Region region = new Region(
                            resultSet.getInt("id"),
                            resultSet.getString("name"),
                            worldId,
                            resultSet.getInt("min_x"),
                            resultSet.getInt("min_y"),
                            resultSet.getInt("min_z"),
                            resultSet.getInt("max_x"),
                            resultSet.getInt("max_y"),
                            resultSet.getInt("max_z")
                    );
                    regionsById.put(region.getId(), region);
                }
            }

            try (PreparedStatement whitelistStatement = connection.prepareStatement("SELECT region_id, user_uuid FROM region_whitelist");
                 ResultSet whitelistSet = whitelistStatement.executeQuery()) {
                while (whitelistSet.next()) {
                    Region region = regionsById.get(whitelistSet.getInt("region_id"));
                    if (region == null) {
                        continue;
                    }
                    try {
                        region.addWhitelisted(UUID.fromString(whitelistSet.getString("user_uuid")));
                    } catch (IllegalArgumentException ignored) {
                        // Ignore invalid UUID rows.
                    }
                }
            }

            try (PreparedStatement flagsStatement = connection.prepareStatement("SELECT region_id, flag_key, state FROM region_flags");
                 ResultSet flagsSet = flagsStatement.executeQuery()) {
                while (flagsSet.next()) {
                    Region region = regionsById.get(flagsSet.getInt("region_id"));
                    if (region == null) {
                        continue;
                    }
                    FlagState state = FlagState.fromInput(flagsSet.getString("state"));
                    if (state == null) {
                        continue;
                    }
                    region.setFlagState(flagsSet.getString("flag_key"), state);
                }
            }
        }

        return new ArrayList<>(regionsById.values());
    }

    public boolean insertRegion(Region region) {
        String sql = "INSERT INTO regions(name, world_uuid, min_x, min_y, min_z, max_x, max_y, max_z) VALUES(?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, region.getName());
            statement.setString(2, region.getWorldId().toString());
            statement.setInt(3, region.getMinX());
            statement.setInt(4, region.getMinY());
            statement.setInt(5, region.getMinZ());
            statement.setInt(6, region.getMaxX());
            statement.setInt(7, region.getMaxY());
            statement.setInt(8, region.getMaxZ());
            if (statement.executeUpdate() == 0) {
                return false;
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    region.setId(keys.getInt(1));
                }
            }
            return true;
        } catch (SQLException exception) {
            return false;
        }
    }

    public boolean renameRegion(int regionId, String newName) {
        String sql = "UPDATE regions SET name = ? WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newName);
            statement.setInt(2, regionId);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            return false;
        }
    }

    public boolean redefineRegion(int regionId, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        String sql = "UPDATE regions SET min_x = ?, min_y = ?, min_z = ?, max_x = ?, max_y = ?, max_z = ? WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, minX);
            statement.setInt(2, minY);
            statement.setInt(3, minZ);
            statement.setInt(4, maxX);
            statement.setInt(5, maxY);
            statement.setInt(6, maxZ);
            statement.setInt(7, regionId);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            return false;
        }
    }

    public boolean addWhitelistUser(int regionId, UUID userId) {
        String sql = "INSERT IGNORE INTO region_whitelist(region_id, user_uuid) VALUES(?, ?)";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, regionId);
            statement.setString(2, userId.toString());
            statement.executeUpdate();
            return true;
        } catch (SQLException exception) {
            return false;
        }
    }

    public boolean removeWhitelistUser(int regionId, UUID userId) {
        String sql = "DELETE FROM region_whitelist WHERE region_id = ? AND user_uuid = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, regionId);
            statement.setString(2, userId.toString());
            statement.executeUpdate();
            return true;
        } catch (SQLException exception) {
            return false;
        }
    }

    public boolean saveFlagState(int regionId, String flagKey, FlagState state) {
        String sql = "INSERT INTO region_flags(region_id, flag_key, state) VALUES(?, ?, ?) ON DUPLICATE KEY UPDATE state = VALUES(state)";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, regionId);
            statement.setString(2, flagKey.toLowerCase());
            statement.setString(3, state.name());
            statement.executeUpdate();
            return true;
        } catch (SQLException exception) {
            return false;
        }
    }
}
