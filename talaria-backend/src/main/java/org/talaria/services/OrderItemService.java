package main.java.org.talaria.services;

import main.java.org.talaria.database.crud.OrderCRUD;
import main.java.org.talaria.database.crud.OrderItemCRUD;
import main.java.org.talaria.entities.OrderItem;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;

import java.sql.Connection;
import java.util.ArrayList;

/**
 * Service class for managing order items.
 *
 * @author Marco Stagi
 */
public class OrderItemService {
    private final OrderItemCRUD orderItemCRUD;
    private final OrderCRUD orderCRUD;

    /**
     * Constructor for OrderItemService.
     *
     * @param connection the database connection to use
     */
    public OrderItemService(Connection connection) {
        this.orderItemCRUD = new OrderItemCRUD(connection);
        this.orderCRUD = new OrderCRUD(connection);
    }

    /**
     * Add an item to an order.
     *
     * @param orderId         the order id
     * @param productId       the product id
     * @param quantity        the quantity
     * @param priceAtPurchase the price
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public void addItemToOrder(int orderId, int productId, int quantity, double priceAtPurchase) throws DatabaseException, InvalidDataException {
        if (quantity <= 0)
            throw new InvalidDataException("Quantity must be greater than zero");

        if (priceAtPurchase < 0)
            throw new InvalidDataException("Price cannot be negative");

        OrderItem orderItem = new OrderItem(orderId, productId, quantity, priceAtPurchase);
        if (!orderItemCRUD.insertOrderItem(orderItem))
            throw new DatabaseException("Error adding item to order: database error");
    }

    /**
     * Calculate the total amount of an order.
     *
     * @param orderId the order id
     * @return the total amount of the order
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public double calculateOrderTotal(int orderId) throws DatabaseException, InvalidDataException {
        if (orderCRUD.getOrder(orderId) == null)
            throw new InvalidDataException("Invalid order id");

        ArrayList<OrderItem> orderItems = orderItemCRUD.getItemsByOrder(orderId);
        double total = 0;
        for (OrderItem orderItem : orderItems)
            total += (orderItem.priceAtPurchase * orderItem.quantity);

        return total;
    }

    /**
     * Remove an item from an order.
     *
     * @param orderId   the order id
     * @param productId the product id
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public void removeItemFromOrder(int orderId, int productId) throws DatabaseException, InvalidDataException {
        if (orderCRUD.getOrder(orderId) == null)
            throw new InvalidDataException("Invalid order id");

        orderItemCRUD.deleteOrderItem(orderId, productId);
    }

    /**
     * Clear all items from an order.
     *
     * @param orderId the order id
     * @return true if the order was cleared successfully, false otherwise
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public boolean clearOrder(int orderId) throws DatabaseException, InvalidDataException {
        if (orderCRUD.getOrder(orderId) == null)
            throw new InvalidDataException("Invalid order id");

        return orderItemCRUD.deleteAllItemsFromOrder(orderId);
    }
}