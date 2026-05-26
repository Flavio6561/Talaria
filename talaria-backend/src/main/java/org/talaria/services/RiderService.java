package main.java.org.talaria.services;

import main.java.org.talaria.database.crud.CustomerCRUD;
import main.java.org.talaria.database.crud.RestaurantCRUD;
import main.java.org.talaria.database.crud.RiderCRUD;
import main.java.org.talaria.entities.Rider;
import main.java.org.talaria.entities.Zone;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.exceptions.LoginFailedException;
import main.java.org.talaria.exceptions.RegisterFailedException;
import main.java.org.talaria.services.zone.ZoneService;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.Connection;

import static main.java.org.talaria.services.MiscService.*;

/**
 * Service class for managing riders.
 *
 * @author Marco Stagi
 */
public class RiderService {
    private final RiderCRUD riderCRUD;
    private final CustomerCRUD customerCRUD;
    private final RestaurantCRUD restaurantCRUD;
    private final ZoneService zoneService;

    /**
     * Constructor for RiderService.
     *
     * @param connection the database connection to use
     */
    public RiderService(Connection connection) {
        this.riderCRUD = new RiderCRUD(connection);
        this.customerCRUD = new CustomerCRUD(connection);
        this.restaurantCRUD = new RestaurantCRUD(connection);
        zoneService = new ZoneService(connection);
    }

    /**
     * Register a new rider.
     *
     * @param username  the username of the rider
     * @param password  the plain text password of the rider
     * @param firstName the first name of the rider
     * @param lastName  the last name of the rider
     * @param phone     the phone number of the rider
     * @param zoneName  the zone of the rider
     * @throws InvalidDataException                                   if invalid data is provided
     * @throws RegisterFailedException                                if registration fails
     * @throws RegisterFailedException.UsernameAlreadyExistsException if the username already exists
     * @throws DatabaseException                                      if database error occurs
     */
    public void registerRider(String username, String password, String firstName, String lastName, String phone, String zoneName) throws InvalidDataException, DatabaseException {
        checkExistingUsername(username, customerCRUD, riderCRUD);
        phone = checkFieldsAndUpdatePhoneNumber(username, password, firstName, lastName, phone);
        checkExistingPhoneNumber(phone, customerCRUD, restaurantCRUD, riderCRUD);

        Zone zone = zoneService.getZoneByName(zoneName);
        if (zone == null)
            throw new InvalidDataException("Registration failed: invalid zone name");

        String hashed = BCrypt.hashpw(password, BCrypt.gensalt());
        Rider rider = new Rider(-1, username, hashed, firstName, lastName, phone, zoneName, zone.latitude(), zone.longitude(), 0.0, "FREE", -1);
        if (!riderCRUD.insertRider(rider))
            throw new RegisterFailedException("Registration failed: database error");
    }

    /**
     * Perform a login for a rider.
     *
     * @param username      the username of the rider
     * @param plainPassword the plain text password of the rider
     * @return the rider if login is successful, null otherwise
     * @throws LoginFailedException.UsernameNotFoundException  if the username is not found
     * @throws LoginFailedException.IncorrectPasswordException if the password is incorrect
     * @throws DatabaseException                               if database error occurs
     */
    public Rider performLogin(String username, String plainPassword) throws LoginFailedException, DatabaseException {
        Rider rider = riderCRUD.getRiderByUsername(username);
        if (rider == null)
            throw new LoginFailedException.UsernameNotFoundException(username);

        if (BCrypt.checkpw(plainPassword, rider.password)) {
            System.out.println("Rider login successful: welcome " + rider.firstName);
            return rider;
        }
        throw new LoginFailedException.IncorrectPasswordException(username);
    }

    /**
     * Pay a rider.
     *
     * @param id  the id of the rider
     * @param fee the amount to pay
     * @return true if payment is successful, false otherwise
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public boolean payRider(int id, double fee) throws DatabaseException, InvalidDataException {
        if (fee <= 0)
            throw new InvalidDataException("Payment failed: fee must be greater than zero");

        Rider rider = riderCRUD.getRiderById(id);
        if (rider == null)
            throw new InvalidDataException("Payment failed: rider not found");

        double newBalance = rider.balance + fee;
        if (riderCRUD.updateBalance(id, newBalance)) {
            System.out.println("Successfully paid €" + fee + " to rider ID " + id + ". New balance: €" + newBalance);
            return true;
        }
        return false;
    }

    /**
     * Update the location of a rider.
     *
     * @param id        the id of the rider
     * @param latitude  the latitude of the rider
     * @param longitude the longitude of the rider
     * @return true if the location was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if database error occurs
     */
    public boolean updateLocation(int id, double latitude, double longitude) throws DatabaseException.DatabaseUpdateException {
        return riderCRUD.updateLocation(id, latitude, longitude);
    }

    /**
     * Get rider details by id.
     *
     * @param id the id of the rider
     * @return the rider with the given id
     * @throws DatabaseException if database error occurs
     */
    public Rider getRiderById(int id) throws DatabaseException {
        return riderCRUD.getRiderById(id);
    }

    /**
     * Delete a rider account.
     *
     * @param id the id of the rider
     * @return true if deletion is successful, false otherwise\
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public boolean deleteRiderAccount(int id) throws DatabaseException, InvalidDataException {
        if (riderCRUD.getRiderById(id) == null)
            throw new InvalidDataException("Invalid rider ID");

        if (riderCRUD.deleteRider(id)) {
            System.out.println("Rider account ID " + id + " has been deleted");
            return true;
        }
        return false;
    }

    /**
     * Update a rider's profile.
     *
     * @param rider the rider to update
     * @return true if the profile was updated successfully, false otherwise
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public boolean updateRiderProfile(Rider rider) throws DatabaseException, InvalidDataException {
        if (riderCRUD.getRiderById(rider.id) == null)
            throw new InvalidDataException("Update failed: rider with ID " + rider.id + " not found");

        if (rider.password != null && !rider.password.trim().isEmpty())
            rider.password = BCrypt.hashpw(rider.password, BCrypt.gensalt());

        return riderCRUD.updateRider(rider);
    }
}