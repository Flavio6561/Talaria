package main.java.org.talaria.entities;

/**
 * Represents an item in an order.
 *
 * @author Marco Stagi
 */
public class OrderItem {
    public int orderId;
    public int productId;
    public int quantity;
    public double priceAtPurchase;

    public OrderItem(int orderId, int productId, int quantity, double priceAtPurchase) {
        this.orderId = orderId;
        this.productId = productId;
        this.quantity = quantity;
        this.priceAtPurchase = priceAtPurchase;
    }
}