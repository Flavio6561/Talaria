package main.java.org.talaria.entities;

import java.sql.Timestamp;

/**
 * Represents an order.
 *
 * @author Marco Stagi
 */
public class Order {
    public int id;
    public int customerId;
    public int restaurantId;
    public int riderId;
    public double totalAmount;
    public String status;
    public Timestamp orderDate;

    public Order(int id, int customerId, int restaurantId, int riderId, double totalAmount, String status, Timestamp orderDate) {
        this.id = id;
        this.customerId = customerId;
        this.restaurantId = restaurantId;
        this.riderId = riderId;
        this.totalAmount = totalAmount;
        this.status = status;
        this.orderDate = orderDate;
    }
}