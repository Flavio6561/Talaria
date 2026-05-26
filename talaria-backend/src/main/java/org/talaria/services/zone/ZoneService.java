package main.java.org.talaria.services.zone;

import main.java.org.talaria.database.crud.ZoneCRUD;
import main.java.org.talaria.entities.Zone;
import main.java.org.talaria.exceptions.DatabaseException;

import java.sql.Connection;
import java.util.ArrayList;

/**
 * Service class for managing zones.
 *
 * @author Marco Stagi
 * @author Flavio
 */
public class ZoneService {
    private final ZoneCRUD zoneCRUD;

    /**
     * Constructor for ZoneService.
     *
     * @param connection the database connection to use
     */
    public ZoneService(Connection connection) {
        this.zoneCRUD = new ZoneCRUD(connection);
    }

    /**
     * Calculate the distance in meters between two geographic points.
     *
     * @param latitude1  1st point latitude
     * @param longitude1 1st point longitude
     * @param latitude2  2nd point latitude
     * @param longitude2 2nd point longitude
     * @return distance in meters
     */
    public static double calculateDistance(double latitude1, double longitude1, double latitude2, double longitude2) {
        final double RADIUS_METERS = 6371000;

        double latitudeDistance = Math.toRadians(latitude2 - latitude1);
        double longitudeDistance = Math.toRadians(longitude2 - longitude1);

        double a = Math.pow(Math.sin(latitudeDistance / 2), 2)
                + Math.cos(Math.toRadians(latitude1))
                * Math.cos(Math.toRadians(latitude2))
                * Math.pow(Math.sin(longitudeDistance / 2), 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return RADIUS_METERS * c;
    }

    /**
     * Get all zones.
     *
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Zone> getAllZones() throws DatabaseException {
        return zoneCRUD.getAllZones();
    }

    /**
     * Get zone by name.
     *
     * @param name the name of the zone
     * @return the zone
     * @throws DatabaseException if database error occurs
     */
    public Zone getZoneByName(String name) throws DatabaseException {
        return zoneCRUD.getZoneByName(name);
    }
}