package main.java.org.talaria.entities;

/**
 * Represents a rider.
 *
 * @author Marco Stagi
 */
public class Rider {
    public int id;
    public String username;
    public String password;
    public String firstName;
    public String lastName;
    public String phone;
    public String zoneName;
    public double latitude;
    public double longitude;
    public double balance;
    public String status;
    public int idOrderAppliedTo;

    public Rider(int id, String username, String password, String firstName, String lastName, String phone, String zoneName, double latitude, double longitude, double balance, String status, int idOrderAppliedTo) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.zoneName = zoneName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.balance = balance;
        this.status = status;
        this.idOrderAppliedTo = idOrderAppliedTo;
    }
}