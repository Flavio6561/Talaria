package main.java.org.talaria.database.crud;

import main.java.org.talaria.entities.Order;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;

import java.sql.*;
import java.util.ArrayList;

/**
 * CRUD operations for orders.
 *
 * @author Marco Stagi
 */
public class OrderCRUD {
    private final Connection connection;

    /**
     * Constructor for OrderCRUD.
     *
     * @param connection the database connection to use
     */
    public OrderCRUD(Connection connection) {
        this.connection = connection;
    }

    /**
     * Inserts a new order into the database.
     *
     * @param order the order to insert
     * @return true if the order was inserted successfully, false otherwise
     * @throws DatabaseException.DatabaseInsertException if an error occurs during the insertion
     */
    public boolean insertOrder(Order order) throws DatabaseException.DatabaseInsertException {
        String sql = "INSERT INTO orders (customer_id, restaurant_id, total_amount, status) VALUES (?, ?, ?, ?)";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            preparedStatement.setInt(1, order.customerId);
            preparedStatement.setInt(2, order.restaurantId);
            preparedStatement.setDouble(3, order.totalAmount);
            preparedStatement.setString(4, order.status);

            if (preparedStatement.executeUpdate() > 0) {
                try (ResultSet generatedKeys = preparedStatement.getGeneratedKeys()) {
                    if (generatedKeys.next())
                        order.id = generatedKeys.getInt(1);
                }
                return true;
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseInsertException("Error inserting order: " + sqlException.getMessage());
        }
        return false;
    }

    /**
     * Assigns a rider to an order.
     *
     * @param id      the id of the order to assign the rider to
     * @param riderId the id of the rider to assign
     * @return true if the rider was assigned successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the assignment
     */
    public boolean assignRider(int id, int riderId) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE orders SET rider_id = ? WHERE id = ? AND rider_id IS NULL AND status = 'PREPARING'";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, riderId);
            preparedStatement.setInt(2, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error assigning rider: " + sqlException.getMessage());
        }
    }

    /**
     * Updates the status of an order.
     *
     * @param id        the id of the order to update
     * @param newStatus the new status of the order
     * @return true if the status was updated successfully, false otherwise
     * @throws DatabaseException.DatabaseUpdateException if an error occurs during the update
     */
    public boolean updateStatus(int id, String newStatus) throws DatabaseException.DatabaseUpdateException {
        String sql = "UPDATE orders SET status = ? WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, newStatus);
            preparedStatement.setInt(2, id);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseUpdateException("Error updating order status: " + sqlException.getMessage());
        }
    }

    /**
     * Gets an order by its id.
     *
     * @param id the id of the order to get
     * @return the order with the given id, or null if not found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public Order getOrder(int id) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT * FROM orders WHERE id = ?";

        return getOrder(id, sql);
    }

    /**
     * Gets all orders.
     *
     * @return an array list of all orders, or an empty array list if none found
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Order> getOrders() throws DatabaseException.DatabaseQueryException {
        ArrayList<Order> orders = new ArrayList<>();
        String sql = "SELECT * FROM orders ORDER BY id DESC";

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {

            while (resultSet.next())
                orders.add(getOrder(resultSet));
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting orders: " + sqlException.getMessage());
        }
        return orders;
    }

    /**
     * Gets all orders for a customer.
     *
     * @param customerId the id of the customer to get orders for
     * @return an array list of orders for the customer
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Order> getOrdersByCustomer(int customerId) throws DatabaseException.DatabaseQueryException {
        ArrayList<Order> orders = new ArrayList<>();
        String sql = "SELECT * FROM orders WHERE customer_id = ? ORDER BY id DESC";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, customerId);
            getOrdersFromPreparedStatement(orders, preparedStatement);
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting orders by customer ID: " + sqlException.getMessage());
        }
        return orders;
    }

    /**
     * Gets all orders by status.
     *
     * @param status the status to filter by
     * @return an array list of orders with the given status
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Order> getOrdersByStatus(String status) throws DatabaseException.DatabaseQueryException {
        ArrayList<Order> orders = new ArrayList<>();
        String sql = "SELECT * FROM orders WHERE status = ? ORDER BY id DESC";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, status);
            getOrdersFromPreparedStatement(orders, preparedStatement);
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting orders by status: " + sqlException.getMessage());
        }
        return orders;
    }

    /**
     * Gets all orders by zone.
     *
     * @param zoneName the name of the zone to filter by
     * @return an array list of orders in the given zone
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Order> getOrdersByZone(String zoneName) throws DatabaseException.DatabaseQueryException {
        ArrayList<Order> orders = new ArrayList<>();
        String sql = "SELECT orders.* FROM orders INNER JOIN restaurant ON restaurant.id = orders.restaurant_id WHERE restaurant.zone_name = ? ORDER BY orders.id DESC";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, zoneName);
            getOrdersFromPreparedStatement(orders, preparedStatement);
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting orders by zone: " + sqlException.getMessage());
        }
        return orders;
    }

    /**
     * Gets all orders by rider.
     *
     * @param riderId the id of the rider to filter by (Fixed to int)
     * @return an array list of orders assigned to the given rider
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Order> getOrdersByRider(int riderId) throws DatabaseException.DatabaseQueryException {
        ArrayList<Order> orders = new ArrayList<>();
        String sql = "SELECT * FROM orders WHERE rider_id = ? ORDER BY id DESC";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, riderId);
            getOrdersFromPreparedStatement(orders, preparedStatement);
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting orders by rider: " + sqlException.getMessage());
        }
        return orders;
    }

    /**
     * Gets the current applying order assigned to a rider.
     *
     * @param riderId the rider id
     * @return the order, or null if none
     * @throws DatabaseException.DatabaseQueryException if query execution fails
     */
    public Order getCurrentRiderAppliedOrder(int riderId) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT orders.* FROM orders JOIN rider ON orders.id = rider.id_order_applied_to WHERE rider.id = ?";

        return getOrder(riderId, sql);
    }

    /**
     * Gets the current order assigned to a rider.
     *
     * @param riderId the rider id
     * @param sql     the SQL query
     * @return the order, or null if none
     * @throws DatabaseException.DatabaseQueryException if query execution fails
     */
    private Order getOrder(int riderId, String sql) throws DatabaseException.DatabaseQueryException {
        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, riderId);
            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return getOrder(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting order by ID: " + sqlException.getMessage());
        }
        return null;
    }

    /**
     * Counts orders assigned to a rider since a given timestamp.
     *
     * @param riderId the rider id
     * @param since   the lower-bound timestamp (inclusive)
     * @return number of non-canceled orders for the rider in the time window
     * @throws DatabaseException.DatabaseQueryException if query execution fails
     */
    public int countOrdersByRiderSince(int riderId, Timestamp since) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT COUNT(*) AS total FROM orders WHERE rider_id = ? AND date >= ? AND status <> 'CANCELLED'";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, riderId);
            preparedStatement.setTimestamp(2, since);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return resultSet.getInt("total");
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error counting rider orders in time window: " + sqlException.getMessage());
        }
        return 0;
    }

    /**
     * Returns the timestamp of the most recent order assigned to a rider.
     *
     * @param riderId the rider id
     * @return latest assigned order timestamp, or null if rider has no orders
     * @throws DatabaseException.DatabaseQueryException if query execution fails
     */
    public Timestamp getMostRecentOrderDateByRider(int riderId) throws DatabaseException.DatabaseQueryException {
        String sql = "SELECT MAX(date) AS last_date FROM orders WHERE rider_id = ? AND status <> 'CANCELLED'";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, riderId);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                if (resultSet.next())
                    return resultSet.getTimestamp("last_date");
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error fetching rider last order date: " + sqlException.getMessage());
        }
        return null;
    }

    /**
     * Gets all orders by restaurant.
     *
     * @param restaurantId the ID of the restaurant to filter by
     * @return an array list of orders for the given restaurant
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<Order> getOrdersByRestaurant(int restaurantId) throws DatabaseException.DatabaseQueryException {
        ArrayList<Order> orders = new ArrayList<>();
        String sql = "SELECT * FROM orders WHERE restaurant_id = ? ORDER BY id DESC";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, restaurantId);
            getOrdersFromPreparedStatement(orders, preparedStatement);
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting orders by restaurant: " + sqlException.getMessage());
        }
        return orders;
    }

    /**
     * Deletes an order from the database.
     *
     * @param id the id of the order to delete
     * @throws DatabaseException.DatabaseDeleteException   if an error occurs during the deletion
     * @throws InvalidDataException.InvalidResultException if no order is found with the given id
     */
    public void deleteOrder(int id) throws DatabaseException.DatabaseDeleteException, InvalidDataException.InvalidResultException {
        String sql = "UPDATE orders SET status = 'CANCELLED' WHERE id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, id);
            int rowCount = preparedStatement.executeUpdate();
            if (!(rowCount > 0))
                throw new InvalidDataException.InvalidResultException("No order found with ID: " + id);
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseDeleteException("Error deleting order: " + sqlException.getMessage());
        }
    }

    /**
     * Gets orders from a prepared statement.
     *
     * @param orders            the array list to add the orders to
     * @param preparedStatement the prepared statement to get the orders from
     * @throws SQLException if an error occurs during the prepared statement execution
     */
    private void getOrdersFromPreparedStatement(ArrayList<Order> orders, PreparedStatement preparedStatement) throws SQLException {
        try (ResultSet resultSet = preparedStatement.executeQuery()) {
            while (resultSet.next())
                orders.add(getOrder(resultSet));
        }
    }

    /**
     * Gets an order from a result set.
     *
     * @param resultSet the result set to get the order from
     * @return the order
     * @throws SQLException if an error occurs during the result set retrieval
     */
    private Order getOrder(ResultSet resultSet) throws SQLException {
        return new Order(
                resultSet.getInt("id"),
                resultSet.getInt("customer_id"),
                resultSet.getInt("restaurant_id"),
                resultSet.getInt("rider_id"),
                resultSet.getDouble("total_amount"),
                resultSet.getString("status"),
                resultSet.getTimestamp("date")
        );
    }
}