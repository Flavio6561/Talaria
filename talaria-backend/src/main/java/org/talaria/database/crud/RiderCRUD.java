package main.java.org.talaria.database.crud;

import main.java.org.talaria.entities.Rider;
import main.java.org.talaria.exceptions.DatabaseException;

import java.sql.*;
import java.util.ArrayList;

/**
 * CRUD operations for riders.
 *
 * @author Marco Stagi
 */
public class RiderCRUD {
    private final Connection connection;

    /**
     * Constructor for RiderCRUD.
     *
     * @param connection the database connection to use
     */
    public RiderCRUD(Connection connection) {
        this.connection = connection;
    }

    /**
     * Inserts a new rider into the database.
     *
     * @param rider the rider to insert
     * @return true if the rider was inserted successfully, false otherwise
     * @throws DatabaseException.DatabaseInsertException if an error occurs during the insertion
     */
    public boolean insertRider(Rider rider) throws DatabaseException.DatabaseInsertException {
        String sql = "INSERT INTO rider (username, password, first_name, last_name, phone, zone_name, latitude, longitude, balance, status, id_order_applied_to) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            prepareStatement(rider, preparedStatement);

            if (preparedStatement.executeUpdate() > 0) {
                try (ResultSet generatedKeys = preparedStatement.getGeneratedKeys()) {
                    if (generatedKeys.next())
                        rider.id = generatedKeys.getInt(1);
                }
                return true;
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseInsertException("Error inserting rider: " + sqlException.getMessage());
        }
        return false;
    }

    /**
     * Gets a rider by their username
     *
     * @param username the username of the rider to search for
     * @return the rider with the given username, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Rider getRiderByUsername(String username) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM rider WHERE username = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, username);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return getRider(resultSet);
                else return null;
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching rider by username: " + sqlException.getMessage());
        }
    }

    /**
     * Gets a rider by their id.
     *
     * @param id the id of the rider to search for
     * @return the rider with the given id, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Rider getRiderById(int id) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM rider WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return getRider(resultSet);
                else return null;
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching rider by ID: " + sqlException.getMessage());
        }
    }

    /**
     * Gets a rider by their phone number.
     *
     * @param phone the phone number of the rider to search for
     * @return the rider with the given phone number, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Rider getRiderByPhone(String phone) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM rider WHERE phone = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, phone);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return getRider(resultSet);
                else return null;
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching rider by phone: " + sqlException.getMessage());
        }
    }

    /**
     * Gets all available riders in a zone.
     *
     * @param zoneName the zone name
     * @return a list of available riders
     */
    public ArrayList<Rider> getAvailableRidersByZone(String zoneName) throws DatabaseException.DatabaseQueryException {
        ArrayList<Rider> availableRiders = new ArrayList<>();
        String sql = "SELECT * FROM rider WHERE zone_name = ? AND status = 'FREE'";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, zoneName);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                while (resultSet.next())
                    availableRiders.add(getRider(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching available riders: " + sqlException.getMessage());
        }
        return availableRiders;
    }

    /**
     * Gets all available riders in a zone.
     *
     * @param zoneName the zone name
     * @return a list of available riders
     */
    public ArrayList<Rider> getAvailableRidersByZoneAndAppliedToOrder(String zoneName, int orderId) throws DatabaseException.DatabaseQueryException {
        ArrayList<Rider> availableRiders = new ArrayList<>();
        String sql = "SELECT * FROM rider WHERE zone_name = ? AND status = 'FREE' AND id_order_applied_to = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, zoneName);
            preparedStatement.setInt(2, orderId);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                while (resultSet.next())
                    availableRiders.add(getRider(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching available riders: " + sqlException.getMessage());
        }
        return availableRiders;
    }

    /**
     * Updates a rider's entire profile.
     *
     * @param rider the rider to update
     * @return true if the rider was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateRider(Rider rider) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE rider SET username = ?, password = ?, first_name = ?, last_name = ?, phone = ?, zone_name = ?, latitude = ?, longitude = ?, balance = ?, status = ?, id_order_applied_to = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            prepareStatement(rider, preparedStatement);
            preparedStatement.setInt(12, rider.id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating rider profile: " + sqlException.getMessage());
        }
    }

    /**
     * Updates the balance of a rider.
     *
     * @param id         the id of the rider to update
     * @param newBalance the new balance to set
     * @return true if the balance was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateBalance(int id, double newBalance) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE rider SET balance = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setDouble(1, newBalance);
            preparedStatement.setInt(2, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating rider balance: " + sqlException.getMessage());
        }
    }

    /**
     * Updates the location of a rider.
     *
     * @param id        the id of the rider to update
     * @param latitude  the new latitude
     * @param longitude the new longitude
     * @return true if the location was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateLocation(int id, double latitude, double longitude) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE rider SET latitude = ?, longitude = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setDouble(1, latitude);
            preparedStatement.setDouble(2, longitude);
            preparedStatement.setInt(3, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating rider location: " + sqlException.getMessage());
        }
    }

    /**
     * Updates the status of a rider.
     *
     * @param id     the id of the rider to update
     * @param status the new status
     * @return true if the status was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateStatus(int id, String status) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE rider SET status = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, status);
            preparedStatement.setInt(2, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating rider status: " + sqlException.getMessage());
        }
    }

    /**
     * Clears all order applications for a specific order.
     *
     * @param orderId the id of the order to clear applications for
     * @return true if all applications were cleared successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean clearAllOrderApplications(int orderId) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE rider SET id_order_applied_to = NULL WHERE id_order_applied_to = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, orderId);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error clearing all rider applications: " + sqlException.getMessage());
        }
    }

    /**
     * Clears all order applications for all orders.
     *
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    @SuppressWarnings("SqlWithoutWhere")
    public void clearAllOrdersApplications() throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE rider SET id_order_applied_to = NULL";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.executeUpdate();
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error clearing all rider applications: " + sqlException.getMessage());
        }
    }

    /**
     * "Deletes" a rider from the database by setting them as inactive
     *
     * @param id the id of the rider to delete
     * @return true if the rider was disabled successfully, false otherwise
     * @throws DatabaseException.DatabaseDeleteException if an error occurs during the deletion
     */
    public boolean deleteRider(int id) throws DatabaseException.DatabaseDeleteException {
        String sql = "DELETE FROM rider WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);
            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseDeleteException("Error deleting on rider: " + sqlException.getMessage());
        }
    }

    /**
     * Prepares a PreparedStatement for inserting or updating a rider.
     *
     * @param rider             the rider to prepare
     * @param preparedStatement the prepared statement to prepare
     * @throws SQLException if an error occurs during the preparation
     */
    private void prepareStatement(Rider rider, PreparedStatement preparedStatement) throws SQLException {
        preparedStatement.setString(1, rider.username);
        preparedStatement.setString(2, rider.password);
        preparedStatement.setString(3, rider.firstName);
        preparedStatement.setString(4, rider.lastName);
        preparedStatement.setString(5, rider.phone);
        preparedStatement.setString(6, rider.zoneName);
        preparedStatement.setDouble(7, rider.latitude);
        preparedStatement.setDouble(8, rider.longitude);
        preparedStatement.setDouble(9, rider.balance);
        preparedStatement.setString(10, rider.status);
        if (rider.idOrderAppliedTo == -1)
            preparedStatement.setNull(11, Types.INTEGER);
        else
            preparedStatement.setInt(11, rider.idOrderAppliedTo);
    }

    /**
     * Gets a Rider object from a ResultSet.
     *
     * @param resultSet the ResultSet to get the Rider from
     * @return the Rider object, or null if no Rider is found
     * @throws SQLException if an error occurs during the ResultSet retrieval
     */
    private Rider getRider(ResultSet resultSet) throws SQLException {
        return new Rider(
                resultSet.getInt("id"),
                resultSet.getString("username"),
                resultSet.getString("password"),
                resultSet.getString("first_name"),
                resultSet.getString("last_name"),
                resultSet.getString("phone"),
                resultSet.getString("zone_name"),
                resultSet.getDouble("latitude"),
                resultSet.getDouble("longitude"),
                resultSet.getDouble("balance"),
                resultSet.getString("status"),
                resultSet.getInt("id_order_applied_to")
        );
    }
}