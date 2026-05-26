package main.java.org.talaria.database.crud;

import main.java.org.talaria.entities.Restaurant;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;

import java.sql.*;
import java.util.ArrayList;

/**
 * CRUD operations for restaurants.
 *
 * @author Marco Stagi
 */
public class RestaurantCRUD {
    private final Connection connection;

    /**
     * Constructor for RestaurantCRUD.
     *
     * @param connection the database connection to use
     */
    public RestaurantCRUD(Connection connection) {
        this.connection = connection;
    }

    /**
     * Inserts a new restaurant into the database.
     *
     * @param restaurant the restaurant to insert
     * @return true if the restaurant was inserted successfully, false otherwise
     * @throws DatabaseException.DatabaseInsertException if an error occurs during the insertion
     */
    public boolean insertRestaurant(Restaurant restaurant) throws DatabaseException.DatabaseInsertException {
        String sql = "INSERT INTO restaurant (vat_number, name, password, phone, zone_name, address, latitude, longitude, balance, opening_time, closing_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            prepareStatementParameters(restaurant, preparedStatement);

            if (preparedStatement.executeUpdate() > 0)
                try (ResultSet generatedKeys = preparedStatement.getGeneratedKeys()) {
                    if (generatedKeys.next())
                        restaurant.id = generatedKeys.getInt(1);
                    return true;
                }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseInsertException("Error inserting restaurant: " + sqlException.getMessage());
        }
        return false;
    }

    /**
     * Gets a restaurant by its ID.
     *
     * @param id the ID of the restaurant to get
     * @return the restaurant with the given ID, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Restaurant getRestaurantById(int id) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM restaurant WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return getRestaurant(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting restaurant by ID: " + sqlException.getMessage());
        }
        return null;
    }

    /**
     * Gets a restaurant by its VAT number.
     *
     * @param vatNumber the VAT number of the restaurant to get
     * @return the restaurant with the given VAT number, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Restaurant getRestaurantByVat(String vatNumber) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM restaurant WHERE vat_number = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, vatNumber);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return getRestaurant(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting restaurant by VAT: " + sqlException.getMessage());
        }
        return null;
    }

    /**
     * Gets a restaurant by its phone number.
     *
     * @param phone the phone number of the restaurant to get
     * @return the restaurant with the given phone number, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Restaurant getRestaurantByPhone(String phone) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM restaurant WHERE phone = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, phone);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return getRestaurant(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting restaurant by phone: " + sqlException.getMessage());
        }
        return null;
    }

    /**
     * Gets all restaurants from the database.
     *
     * @return an ArrayList of all active restaurants
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Restaurant> getAllRestaurants() throws DatabaseException.DatabaseQueryException {
        ArrayList<Restaurant> restaurants = new ArrayList<>();
        String sql = "SELECT * FROM restaurant";

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {

            while (resultSet.next())
                restaurants.add(getRestaurant(resultSet));
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching restaurants: " + sqlException.getMessage());
        }
        return restaurants;
    }

    /**
     * Gets all restaurants in a specific zone.
     *
     * @param zoneName the name of the zone to get restaurants from
     * @return an ArrayList of restaurants in that zone
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Restaurant> getRestaurantsByZone(String zoneName) throws DatabaseException.DatabaseQueryException {
        ArrayList<Restaurant> restaurants = new ArrayList<>();
        String sql = "SELECT * FROM restaurant WHERE zone_name = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, zoneName);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                while (resultSet.next())
                    restaurants.add(getRestaurant(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching restaurants by zone: " + sqlException.getMessage());
        }
        return restaurants;
    }

    /**
     * Updates a restaurant in the database.
     *
     * @param restaurant the restaurant to update
     * @return true if the restaurant was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateRestaurant(Restaurant restaurant) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE restaurant SET vat_number = ?, name = ?, password = ?, phone = ?, zone_name = ?, address = ?, latitude = ?, longitude = ?, balance = ?, opening_time = ?, closing_time = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            prepareStatementParameters(restaurant, preparedStatement);
            preparedStatement.setInt(12, restaurant.id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating restaurant: " + sqlException.getMessage());
        }
    }

    /**
     * Updates the balance of a restaurant.
     *
     * @param id         the ID of the restaurant to update
     * @param newBalance the new balance to set
     * @return true if the balance was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateBalance(int id, double newBalance) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE restaurant SET balance = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setDouble(1, newBalance);
            preparedStatement.setInt(2, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating restaurant balance: " + sqlException.getMessage());
        }
    }

    /**
     * Deletes a restaurant from the database logically.
     *
     * @param id the ID of the restaurant to disable
     * @throws DatabaseException.DatabaseDeleteException   if an error occurs during the deletion
     * @throws InvalidDataException.InvalidResultException if no restaurant is found with the given ID
     */
    public void deleteRestaurant(int id) throws DatabaseException.DatabaseDeleteException, InvalidDataException.InvalidResultException {
        String sql = "DELETE FROM restaurant WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);
            int rowCount = preparedStatement.executeUpdate();
            if (!(rowCount > 0))
                throw new InvalidDataException.InvalidResultException("No restaurant found with ID: " + id);
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseDeleteException("Error deleting on restaurant: " + sqlException.getMessage());
        }
    }

    /**
     * Prepares a PreparedStatement for inserting or updating a restaurant.
     *
     * @param restaurant        the restaurant to prepare
     * @param preparedStatement the prepared statement to prepare
     * @throws SQLException if an error occurs during the preparation
     */
    private void prepareStatementParameters(Restaurant restaurant, PreparedStatement preparedStatement) throws SQLException {
        preparedStatement.setString(1, restaurant.vatNumber);
        preparedStatement.setString(2, restaurant.name);
        preparedStatement.setString(3, restaurant.password);
        preparedStatement.setString(4, restaurant.phone);
        preparedStatement.setString(5, restaurant.zoneName);
        preparedStatement.setString(6, restaurant.address);
        preparedStatement.setDouble(7, restaurant.latitude);
        preparedStatement.setDouble(8, restaurant.longitude);
        preparedStatement.setDouble(9, restaurant.balance);
        preparedStatement.setTime(10, restaurant.openingTime);
        preparedStatement.setTime(11, restaurant.closingTime);
    }

    /**
     * Gets a Restaurant object from a ResultSet.
     *
     * @param resultSet the ResultSet to get the Restaurant from
     * @return the Restaurant object, or null if no Restaurant is found
     * @throws SQLException if an error occurs during the ResultSet retrieval
     */
    private Restaurant getRestaurant(ResultSet resultSet) throws SQLException {
        return new Restaurant(
                resultSet.getInt("id"),
                resultSet.getString("vat_number"),
                resultSet.getString("name"),
                resultSet.getString("password"),
                resultSet.getString("phone"),
                resultSet.getString("zone_name"),
                resultSet.getString("address"),
                resultSet.getDouble("latitude"),
                resultSet.getDouble("longitude"),
                resultSet.getDouble("balance"),
                resultSet.getTime("opening_time"),
                resultSet.getTime("closing_time")
        );
    }
}