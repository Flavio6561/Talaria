package main.java.org.talaria.services;

import main.java.org.talaria.database.crud.CustomerCRUD;
import main.java.org.talaria.database.crud.OrderCRUD;
import main.java.org.talaria.database.crud.RestaurantCRUD;
import main.java.org.talaria.database.crud.RiderCRUD;
import main.java.org.talaria.entities.Customer;
import main.java.org.talaria.entities.Order;
import main.java.org.talaria.exceptions.*;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.Connection;
import java.util.ArrayList;

import static main.java.org.talaria.services.MiscService.*;

/**
 * Service class for managing customers.
 *
 * @author Marco Stagi
 */
public class CustomerService {
    private final CustomerCRUD customerCRUD;
    private final RiderCRUD riderCRUD;
    private final RestaurantCRUD restaurantCRUD;
    private final OrderCRUD orderCRUD;

    /**
     * Constructor for CustomerService.
     *
     * @param connection the database connection to use
     */
    public CustomerService(Connection connection) {
        this.customerCRUD = new CustomerCRUD(connection);
        this.riderCRUD = new RiderCRUD(connection);
        this.restaurantCRUD = new RestaurantCRUD(connection);
        this.orderCRUD = new OrderCRUD(connection);
    }

    /**
     * Register a new customer.
     *
     * @param username  the username of the customer
     * @param password  the plain text password of the customer
     * @param firstName the first name of the customer
     * @param lastName  the last name of the customer
     * @param phone     the phone number of the customer
     * @param zoneName  the zone of the customer
     * @param address   the address of the customer
     * @param latitude  the latitude of the customer
     * @param longitude the longitude of the customer
     * @throws RegisterFailedException if registration fails
     * @throws DatabaseException       if database error occurs
     */
    public void registerNewCustomer(String username, String password, String firstName, String lastName, String phone, String zoneName, String address, double latitude, double longitude) throws RegisterFailedException, DatabaseException {
        checkExistingUsername(username, customerCRUD, riderCRUD);
        phone = checkFieldsAndUpdatePhoneNumber(username, password, firstName, lastName, phone);
        checkExistingPhoneNumber(phone, customerCRUD, restaurantCRUD, riderCRUD);

        String hashedPassword = BCrypt.hashpw(password, BCrypt.gensalt());
        Customer customer = new Customer(-1, username, hashedPassword, firstName, lastName, phone, zoneName, address, latitude, longitude, 0);
        boolean isSaved = customerCRUD.insertCustomer(customer);

        if (isSaved) {
            System.out.println("Registration completed! Welcome, " + firstName + ". (ID: " + customer.id + ")");
        } else
            throw new RegisterFailedException("Error saving to database");
    }

    /**
     * Perform login for a customer.
     *
     * @param username          the username of the customer
     * @param plainTextPassword the plain text password of the customer
     * @return the customer if login is successful, null otherwise
     * @throws LoginFailedException if login fails
     * @throws DatabaseException    if database error occurs
     */
    public Customer performLogin(String username, String plainTextPassword) throws LoginFailedException, DatabaseException {
        Customer customer = customerCRUD.getCustomer(username);
        if (customer == null)
            throw new LoginFailedException.UsernameNotFoundException(username);

        if (BCrypt.checkpw(plainTextPassword, customer.password)) {
            System.out.println("Login successful! Hello " + customer.firstName);
            return customer;
        } else
            throw new LoginFailedException.IncorrectPasswordException(username);
    }

    /**
     * Get customer details.
     *
     * @param id the customer id
     * @return the customer details
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public Customer getCustomerDetails(int id) throws DatabaseException, InvalidDataException {
        Customer customer = customerCRUD.getCustomer(id);
        if (customer == null)
            throw new InvalidDataException("Customer with ID " + id + " not found");

        return customer;
    }

    /**
     * Add to customer balance.
     *
     * @param id          the customer id
     * @param amountToAdd the amount to add
     * @return true if the balance was updated successfully, false otherwise
     * @throws InvalidDataException if invalid data is provided
     * @throws DatabaseException    if database error occurs
     */
    public boolean addToBalance(int id, double amountToAdd) throws InvalidDataException, DatabaseException {
        if (amountToAdd <= 0)
            throw new InvalidDataException("Amount must be higher than zero");

        Customer customer = customerCRUD.getCustomer(id);
        if (customer == null)
            throw new InvalidDataException("Customer does not exist");

        double newBalance = customer.balance + amountToAdd;
        boolean isUpdated = customerCRUD.updateBalance(id, newBalance);

        if (isUpdated)
            System.out.println("Add €" + amountToAdd + " successfully. New balance: €" + newBalance);

        return isUpdated;
    }

    /**
     * Remove from customer balance.
     *
     * @param id             the customer id
     * @param amountToRemove the amount to remove
     * @return true if the balance was updated successfully, false otherwise
     * @throws InvalidDataException if invalid data is provided
     * @throws DatabaseException    if database error occurs
     */
    public boolean removeFromBalance(int id, double amountToRemove) throws InvalidDataException, DatabaseException {
        if (amountToRemove <= 0)
            throw new InvalidDataException("Amount must be higher than zero");

        Customer customer = customerCRUD.getCustomer(id);
        if (customer == null)
            throw new InvalidDataException("Customer does not exist");

        double newBalance = customer.balance - amountToRemove;
        if (newBalance < 0)
            throw new InvalidDataException("Insufficient balance");

        boolean isUpdated = customerCRUD.updateBalance(id, newBalance);

        if (isUpdated)
            System.out.println("Removed €" + amountToRemove + " successfully. New balance: €" + newBalance);

        return isUpdated;
    }

    /**
     * Update customer position.
     *
     * @param id              the customer id
     * @param zoneName        the zone name
     * @param customerAddress the customer address
     * @param latitude        the latitude
     * @param longitude       the longitude
     * @return true if the position was updated successfully, false otherwise
     * @throws DatabaseException         if database error occurs
     * @throws InvalidOperationException if an invalid operation is performed
     */
    public boolean updatePosition(int id, String zoneName, String customerAddress, double latitude, double longitude) throws DatabaseException, InvalidOperationException {
        Customer customer = customerCRUD.getCustomer(id);
        if (customer == null)
            throw new InvalidDataException("Customer does not exist");

        ArrayList<Order> orders = orderCRUD.getOrders();
        for (Order order : orders)
            if (order.customerId == id && (order.status.equals("CREATED") || order.status.equals("PREPARING") || order.status.equals("PICKED_UP")))
                throw new InvalidOperationException("Customer cannot change position while having one or more orders in process");

        customer.zoneName = zoneName;
        customer.address = customerAddress;
        customer.latitude = latitude;
        customer.longitude = longitude;

        return customerCRUD.updateCustomer(customer);
    }

    /**
     * Delete a customer account.
     *
     * @param id the customer id
     * @return true if the account was deleted successfully, false otherwise
     * @throws DatabaseException if database error occurs
     */
    public boolean deleteCustomerAccount(int id) throws DatabaseException {
        boolean isDeleted = customerCRUD.deleteCustomer(id);

        if (isDeleted)
            System.out.println("Account ID " + id + " deleted successfully");

        return isDeleted;
    }

    /**
     * Update customer profile.
     *
     * @param customer the customer to update
     * @return true if the profile was updated successfully, false otherwise
     * @throws InvalidDataException if invalid data is provided
     * @throws DatabaseException    if database error occurs
     */
    public boolean updateCustomerProfile(Customer customer) throws DatabaseException, InvalidDataException {
        if (customerCRUD.getCustomer(customer.id) == null)
            throw new InvalidDataException("Customer does not exist");

        if (customer.password != null && !customer.password.trim().isEmpty())
            customer.password = BCrypt.hashpw(customer.password, BCrypt.gensalt());

        return customerCRUD.updateCustomer(customer);
    }
}