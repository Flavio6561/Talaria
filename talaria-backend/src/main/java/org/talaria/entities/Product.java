package main.java.org.talaria.entities;

/**
 * Represents a product.
 *
 * @author Marco Stagi
 */
public class Product {
    public int id;
    public int restaurantId;
    public String name;
    public double price;
    public int timer;

    public Product(int id, int restaurantId, String name, double price, int timer) {
        this.id = id;
        this.restaurantId = restaurantId;
        this.name = name;
        this.price = price;
        this.timer = timer;
    }
}