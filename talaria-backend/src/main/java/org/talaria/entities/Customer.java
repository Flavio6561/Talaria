package main.java.org.talaria.entities;

/**
 * Represents a customer.
 *
 * @author Marco Stagi
 */
public class Customer {
    public int id;
    public String username;
    public String password;
    public String firstName;
    public String lastName;
    public String phone;
    public String zoneName;
    public String address;
    public double latitude;
    public double longitude;
    public double balance;

    public Customer(int id, String username, String password, String firstName, String lastName, String phone, String zoneName, String address, double latitude, double longitude, double balance) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.zoneName = zoneName;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.balance = balance;
    }
}