package main.java.org.talaria.entities;

import java.sql.Time;
import java.time.LocalTime;

/**
 * Represents a restaurant.
 *
 * @author Marco Stagi
 */
public class Restaurant {
    public int id;
    public String vatNumber;
    public String name;
    public String password;
    public String phone;
    public String zoneName;
    public String address;
    public double latitude;
    public double longitude;
    public double balance;
    public Time openingTime;
    public Time closingTime;

    public Restaurant(int id, String vatNumber, String name, String password, String phone, String zoneName, String address, double latitude, double longitude, double balance, Time openingTime, Time closingTime) {
        this.id = id;
        this.vatNumber = vatNumber;
        this.name = name;
        this.password = password;
        this.phone = phone;
        this.zoneName = zoneName;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.balance = balance;
        this.openingTime = openingTime;
        this.closingTime = closingTime;
    }

    public boolean isOpen() {
        LocalTime now = LocalTime.now();
        LocalTime openingTime = this.openingTime.toLocalTime();
        LocalTime closingTime = this.closingTime.toLocalTime();

        if (closingTime.isBefore(openingTime) || closingTime.equals(LocalTime.MIDNIGHT))
            return !now.isBefore(openingTime) || now.isBefore(closingTime);
        else
            return !now.isBefore(openingTime) && !now.isAfter(closingTime);
    }
}