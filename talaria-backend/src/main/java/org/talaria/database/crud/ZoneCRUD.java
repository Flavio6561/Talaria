package main.java.org.talaria.database.crud;

import main.java.org.talaria.entities.Zone;
import main.java.org.talaria.exceptions.DatabaseException;

import java.sql.*;
import java.util.ArrayList;

/**
 * CRUD operations for zones.
 *
 * @author Marco Stagi
 */
public class ZoneCRUD {
    private final Connection connection;

    /**
     * Constructor for ZoneCRUD.
     *
     * @param connection the database connection to use
     */
    public ZoneCRUD(Connection connection) {
        this.connection = connection;
    }

    /**
     * Gets all zones from the database.
     *
     * @return an array list of zones
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Zone> getAllZones() throws DatabaseException.DatabaseQueryException {
        ArrayList<Zone> zones = new ArrayList<>();
        String sql = """
                SELECT zone.id, zone.name, zone.ip, zone.latitude, zone.longitude, zone.radius_meters, zone_phone_prefix.prefix
                FROM zone
                LEFT JOIN zone_phone_prefix ON zone_phone_prefix.zone_id = zone.id
                ORDER BY zone.name, zone_phone_prefix.prefix
                """;

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            String currentZoneId = null;
            Zone currentZone = null;

            while (resultSet.next()) {
                String zoneId = resultSet.getString("id");
                if (!zoneId.equals(currentZoneId)) {
                    currentZone = mapResultSetToZone(resultSet);
                    zones.add(currentZone);
                    currentZoneId = zoneId;
                }

                String prefix = resultSet.getString("prefix");
                if (prefix != null)
                    currentZone.phonePrefixes().add(prefix);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching zones: " + sqlException.getMessage());
        }
        return zones;
    }

    /**
     * Gets a zone by its name
     *
     * @param name the name of the zone
     * @return the zone, or null if not found
     */
    public Zone getZoneByName(String name) throws DatabaseException.DatabaseQueryException {
        String sql = """
                SELECT zone.id, zone.name, zone.ip, zone.latitude, zone.longitude, zone.radius_meters, zone_phone_prefix.prefix
                FROM zone
                LEFT JOIN zone_phone_prefix ON zone_phone_prefix.zone_id = zone.id
                WHERE zone.name = ?
                ORDER BY zone_phone_prefix.prefix
                """;

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, name);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                return mapSingleZoneWithPrefixes(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching zone by name: " + sqlException.getMessage());
        }
    }

    /**
     * Map a ResultSet row to a Zone object
     */
    private Zone mapResultSetToZone(ResultSet resultSet) throws SQLException {
        return new Zone(
                resultSet.getString("id"),
                resultSet.getString("name"),
                resultSet.getString("ip"),
                resultSet.getDouble("latitude"),
                resultSet.getDouble("longitude"),
                resultSet.getInt("radius_meters"),
                new ArrayList<>()
        );
    }

    /**
     * Map a ResultSet row to a Zone object with phone prefixes
     *
     * @param resultSet the ResultSet to map
     * @return the Zone object
     * @throws SQLException if an error occurs while mapping the ResultSet
     */
    private Zone mapSingleZoneWithPrefixes(ResultSet resultSet) throws SQLException {
        Zone zone = null;
        while (resultSet.next()) {
            if (zone == null)
                zone = mapResultSetToZone(resultSet);

            String prefix = resultSet.getString("prefix");
            if (prefix != null)
                zone.phonePrefixes().add(prefix);
        }
        return zone;
    }
}