package main.java.org.talaria.database.crud;

import main.java.org.talaria.entities.OrderItem;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;

/**
 * CRUD operations for order items.
 *
 * @author Marco Stagi
 */
public class OrderItemCRUD {
    private final Connection connection;

    /**
     * Constructor for OrderItemCRUD.
     *
     * @param connection the database connection to use
     */
    public OrderItemCRUD(Connection connection) {
        this.connection = connection;
    }

    /**
     * Inserts a new order item into the database.
     *
     * @param orderItem the order item to insert
     * @return true if the order item was inserted successfully, false otherwise
     * @throws DatabaseException.DatabaseInsertException if an error occurs during the insertion
     */
    public boolean insertOrderItem(OrderItem orderItem) throws DatabaseException.DatabaseInsertException {
        String sql = "INSERT INTO order_items (order_id, product_id, quantity, price_at_purchase) VALUES (?, ?, ?, ?)";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, orderItem.orderId);
            preparedStatement.setInt(2, orderItem.productId);
            preparedStatement.setInt(3, orderItem.quantity);
            preparedStatement.setDouble(4, orderItem.priceAtPurchase);

            return preparedStatement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseInsertException("Error inserting order item: " + sqlException.getMessage());
        }
    }

    /**
     * Gets all items from an order.
     *
     * @param orderId the id of the order to get items from
     * @return a list of order items
     * @throws DatabaseException.DatabaseQueryException if an error occurs during the query
     */
    public ArrayList<OrderItem> getItemsByOrder(int orderId) throws DatabaseException.DatabaseQueryException {
        ArrayList<OrderItem> orderItems = new ArrayList<>();
        String sql = "SELECT * FROM order_items WHERE order_id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, orderId);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                while (resultSet.next()) {
                    orderItems.add(new OrderItem(
                            resultSet.getInt("order_id"),
                            resultSet.getInt("product_id"),
                            resultSet.getInt("quantity"),
                            resultSet.getDouble("price_at_purchase")
                    ));
                }
            }
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseQueryException("Error getting order items: " + sqlException.getMessage());
        }
        return orderItems;
    }

    /**
     * Deletes an order item from the database.
     *
     * @param orderId   the id of the order
     * @param productId the id of the product to delete
     * @throws DatabaseException.DatabaseDeleteException   if an error occurs during the deletion
     * @throws InvalidDataException.InvalidResultException if no order item is found
     */
    public void deleteOrderItem(int orderId, int productId) throws DatabaseException.DatabaseDeleteException, InvalidDataException.InvalidResultException {
        String sql = "DELETE FROM order_items WHERE order_id = ? AND product_id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, orderId);
            preparedStatement.setInt(2, productId);

            int rowCount = preparedStatement.executeUpdate();
            if (!(rowCount > 0))
                throw new InvalidDataException.InvalidResultException("No item found with product ID " + productId + " in order #" + orderId);
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseDeleteException("Error deleting order item: " + sqlException.getMessage());
        }
    }

    /**
     * Deletes all items from an order.
     *
     * @param orderId the id of the order to clear
     * @return true if all items were deleted successfully, false otherwise
     * @throws DatabaseException.DatabaseDeleteException if an error occurs during the deletion
     */
    public boolean deleteAllItemsFromOrder(int orderId) throws DatabaseException.DatabaseDeleteException {
        String sql = "DELETE FROM order_items WHERE order_id = ?";

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, orderId);
            int rowCount = preparedStatement.executeUpdate();
            return rowCount > 0;
        } catch (SQLException sqlException) {
            throw new DatabaseException.DatabaseDeleteException("Error clearing order items: " + sqlException.getMessage());
        }
    }
}