package main.java.org.talaria.database.crud;

import main.java.org.talaria.entities.Customer;
import main.java.org.talaria.exceptions.DatabaseException;

import java.sql.*;

/**
 * CRUD operations for customers.
 *
 * @author Marco Stagi
 */
public class CustomerCRUD {
    private final Connection connection;

    /**
     * Constructor for CustomerCRUD.
     *
     * @param connection the database connection to use
     */
    public CustomerCRUD(Connection connection) {
        this.connection = connection;
    }

    /**
     * Inserts a new customer into the database.
     *
     * @param customer the customer to insert
     * @return true if the customer was inserted successfully, false otherwise
     * @throws DatabaseException.DatabaseInsertException if an error occurs during the insertion
     */
    public boolean insertCustomer(Customer customer) throws DatabaseException.DatabaseInsertException {
        String sql = "INSERT INTO customer (username, password, first_name, last_name, phone, zone_name, address, latitude, longitude, balance) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            preparedStatement.setString(1, customer.username);
            preparedStatement.setString(2, customer.password);
            preparedStatement.setString(3, customer.firstName);
            preparedStatement.setString(4, customer.lastName);
            preparedStatement.setString(5, customer.phone);
            preparedStatement.setString(6, customer.zoneName);
            preparedStatement.setString(7, customer.address);
            preparedStatement.setDouble(8, customer.latitude);
            preparedStatement.setDouble(9, customer.longitude);
            preparedStatement.setDouble(10, customer.balance);

            int rowCount = preparedStatement.executeUpdate();
            if (rowCount > 0) {
                try (ResultSet generatedKeys = preparedStatement.getGeneratedKeys()) {
                    if (generatedKeys.next())
                        customer.id = generatedKeys.getInt(1);
                }
                return true;
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseInsertException("Error inserting customer: " + sqlException.getMessage());
        }
        return false;
    }

    /**
     * Gets a customer by username.
     *
     * @param username the username of the customer to search for
     * @return the customer with the given username, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Customer getCustomer(String username) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM customer WHERE username = ?";
        Customer customer = null;

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, username);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    customer = extractCustomerFromResultSet(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error searching by username: " + sqlException.getMessage());
        }

        return customer;
    }

    /**
     * Gets a customer by id.
     *
     * @param id the id of the customer to search for
     * @return the customer with the given id, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Customer getCustomer(int id) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM customer WHERE id = ?";
        Customer customer = null;

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    customer = extractCustomerFromResultSet(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error searching by ID: " + sqlException.getMessage());
        }

        return customer;
    }

    /**
     * Gets a customer by phone number.
     *
     * @param phone the phone number of the customer
     * @return the customer with the given phone number, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Customer getCustomerByPhone(String phone) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM customer WHERE phone = ?";
        Customer customer = null;

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, phone);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    customer = extractCustomerFromResultSet(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error searching by phone: " + sqlException.getMessage());
        }
        return customer;
    }

    /**
     * Updates the balance of a customer.
     *
     * @param id         the id of the customer to update
     * @param newBalance the new balance to set
     * @return true if the balance was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateBalance(int id, double newBalance) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE customer SET balance = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setDouble(1, newBalance);
            preparedStatement.setInt(2, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error during balance update: " + sqlException.getMessage());
        }
    }

    /**
     * Updates a customer's profile.
     *
     * @param customer the customer to update
     * @return true if the customer's profile was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateCustomer(Customer customer) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE customer SET password = ?, first_name = ?, last_name = ?, phone = ?, zone_name = ?, address = ?, latitude = ?, longitude = ?, balance = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, customer.password);
            preparedStatement.setString(2, customer.firstName);
            preparedStatement.setString(3, customer.lastName);
            preparedStatement.setString(4, customer.phone);
            preparedStatement.setString(5, customer.zoneName);
            preparedStatement.setString(6, customer.address);
            preparedStatement.setDouble(7, customer.latitude);
            preparedStatement.setDouble(8, customer.longitude);
            preparedStatement.setDouble(9, customer.balance);
            preparedStatement.setInt(10, customer.id);

            int rowCount = preparedStatement.executeUpdate();
            return rowCount > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating customer profile: " + sqlException.getMessage());
        }
    }

    /**
     * Deletes a customer from the database.
     *
     * @param id the id of the customer to delete
     * @return true if the customer was deleted successfully, false otherwise
     * @throws DatabaseException.DatabaseDeleteException if an error occurs during the deletion
     */
    public boolean deleteCustomer(int id) throws DatabaseException.DatabaseDeleteException {
        String sql = "DELETE FROM customer WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseDeleteException("Error deleting customer: " + sqlException.getMessage());
        }
    }

    /**
     * Extracts a customer from a ResultSet.
     *
     * @param resultSet the ResultSet to extract from
     * @return the extracted customer
     * @throws SQLException if an error occurs while extracting the customer
     */
    private Customer extractCustomerFromResultSet(ResultSet resultSet) throws SQLException {
        return new Customer(
                resultSet.getInt("id"),
                resultSet.getString("username"),
                resultSet.getString("password"),
                resultSet.getString("first_name"),
                resultSet.getString("last_name"),
                resultSet.getString("phone"),
                resultSet.getString("zone_name"),
                resultSet.getString("address"),
                resultSet.getDouble("latitude"),
                resultSet.getDouble("longitude"),
                resultSet.getDouble("balance")
        );
    }
}