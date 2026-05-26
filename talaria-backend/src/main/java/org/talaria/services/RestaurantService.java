package main.java.org.talaria.services;

import main.java.org.talaria.database.crud.CustomerCRUD;
import main.java.org.talaria.database.crud.RestaurantCRUD;
import main.java.org.talaria.database.crud.RiderCRUD;
import main.java.org.talaria.entities.Restaurant;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.exceptions.LoginFailedException;
import main.java.org.talaria.exceptions.RegisterFailedException;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.Connection;
import java.sql.Time;
import java.util.ArrayList;

import static main.java.org.talaria.services.MiscService.checkExistingPhoneNumber;

/**
 * Service class for managing restaurants.
 *
 * @author Marco Stagi
 */
public class RestaurantService {
    private final RestaurantCRUD restaurantCRUD;
    private final CustomerCRUD customerCRUD;
    private final RiderCRUD riderCRUD;

    /**
     * Constructor for RestaurantService.
     *
     * @param connection the database connection to use
     */
    public RestaurantService(Connection connection) {
        this.restaurantCRUD = new RestaurantCRUD(connection);
        this.customerCRUD = new CustomerCRUD(connection);
        this.riderCRUD = new RiderCRUD(connection);
    }

    /**
     * Register a new restaurant.
     *
     * @param vatNumber    the VAT number of the restaurant
     * @param name         the name of the restaurant
     * @param password     the password of the restaurant
     * @param phone        the phone number of the restaurant
     * @param zoneName     the zone of the restaurant
     * @param address      the address of the restaurant
     * @param latitude     the latitude of the restaurant
     * @param longitude    the longitude of the restaurant
     * @param opening_time the opening time of the restaurant
     * @param closing_time the closing time of the restaurant
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public void registerRestaurant(String vatNumber, String name, String password, String phone, String zoneName, String address, double latitude, double longitude, Time opening_time, Time closing_time) throws DatabaseException, InvalidDataException {
        if (vatNumber == null || !vatNumber.matches("^IT\\d{11}$"))
            throw new RegisterFailedException.BadVatNumber();

        if (name == null || !name.matches("^(?=(?:.*[a-zA-Z0-9_]){4,})[a-zA-Z0-9_ ]{1,40}$"))
            throw new RegisterFailedException.BadCharacters("a-Z / 0-9 / _ / ' '", "Name", 4, 40);

        if (password == null || !password.matches("^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d).{8,200}$"))
            throw new RegisterFailedException.BadPassword();

        if (phone == null || !phone.replace(" ", "").matches("^0\\d{1,3}\\s?\\d{5,8}$"))
            throw new RegisterFailedException("Invalid phone number");
        phone = "+39" + phone.replace(" ", "");

        checkExistingPhoneNumber(phone, customerCRUD, restaurantCRUD, riderCRUD);

        if (restaurantCRUD.getRestaurantByVat(vatNumber) != null)
            throw new InvalidDataException("Registration failed: restaurant with VAT " + vatNumber + " already exists");

        String hashedPwd = BCrypt.hashpw(password, BCrypt.gensalt());
        Restaurant restaurant = new Restaurant(-1, vatNumber, name, hashedPwd, phone, zoneName, address, latitude, longitude, 0.0, opening_time, closing_time);

        if (!restaurantCRUD.insertRestaurant(restaurant))
            throw new RegisterFailedException("Registration failed: database error");
    }

    /**
     * Perform login for a restaurant.
     *
     * @param vatNumber the VAT number of the restaurant
     * @param password  the plain text password of the restaurant
     * @return the restaurant if login is successful, null otherwise
     * @throws DatabaseException    if database error occurs
     * @throws LoginFailedException if login fails
     */
    public Restaurant performLogin(String vatNumber, String password) throws DatabaseException, LoginFailedException {
        Restaurant restaurant = restaurantCRUD.getRestaurantByVat(vatNumber);
        if (restaurant == null)
            throw new LoginFailedException.VatNumberNotFoundException(vatNumber);

        if (BCrypt.checkpw(password, restaurant.password)) {
            System.out.println("Login successful! Welcome back, " + restaurant.name);
            return restaurant;
        } else
            throw new LoginFailedException.IncorrectPasswordException(vatNumber);
    }

    /**
     * Delete a restaurant account.
     *
     * @param id the id of the restaurant
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public void deleteAccount(int id) throws DatabaseException, InvalidDataException {
        Restaurant restaurant = restaurantCRUD.getRestaurantById(id);
        if (restaurant == null)
            throw new InvalidDataException("Invalid restaurant ID");

        restaurantCRUD.deleteRestaurant(id);
        System.out.println("Account with ID " + id + " has been successfully deleted");
    }

    /**
     * Add funds to a restaurant's balance.
     *
     * @param id     the id of the restaurant
     * @param amount the amount to add
     * @return true if the funds were added successfully, false otherwise
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public boolean addFunds(int id, double amount) throws DatabaseException, InvalidDataException {
        if (amount <= 0)
            throw new InvalidDataException("Balance update failed: amount must be greater than zero");

        Restaurant restaurant = restaurantCRUD.getRestaurantById(id);
        if (restaurant == null)
            throw new InvalidDataException("Invalid restaurant ID");

        double updatedBalance = restaurant.balance + amount;
        if (restaurantCRUD.updateBalance(id, updatedBalance)) {
            System.out.println("Successfully added €" + amount + " to '" + restaurant.name + "'. New balance: €" + updatedBalance);
            return true;
        }
        return false;
    }

    /**
     * Update restaurant details.
     *
     * @param restaurant the restaurant to update
     * @return true if the details were updated successfully, false otherwise
     * @throws DatabaseException if database error occurs
     */
    public boolean updateRestaurant(Restaurant restaurant) throws DatabaseException {
        return restaurantCRUD.updateRestaurant(restaurant);
    }

    /**
     * Get all restaurants.
     *
     * @return all restaurants
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Restaurant> getAllRestaurants() throws DatabaseException {
        return restaurantCRUD.getAllRestaurants();
    }

    /**
     * Get a restaurant by ID.
     *
     * @param id the ID of the restaurant
     * @return the restaurant
     * @throws DatabaseException if database error occurs
     */
    public Restaurant getRestaurantById(int id) throws DatabaseException {
        return restaurantCRUD.getRestaurantById(id);
    }

    /**
     * Get a restaurant by VAT number.
     *
     * @param vatNumber the VAT number of the restaurant
     * @return the restaurant
     * @throws DatabaseException if database error occurs
     */
    public Restaurant getRestaurantByVat(String vatNumber) throws DatabaseException {
        return restaurantCRUD.getRestaurantByVat(vatNumber);
    }

    /**
     * Get a restaurant by zone name.
     *
     * @param zoneName the zone name
     * @return the restaurant
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Restaurant> getRestaurantByZone(String zoneName) throws DatabaseException {
        return restaurantCRUD.getRestaurantsByZone(zoneName);
    }
}