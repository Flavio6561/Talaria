package main.java.org.talaria.ttcp.messages.restaurant;

public record RestaurantSummary(int id, String name, String address, String phone, String zoneName, boolean open,
                                String openingTime,
                                String closingTime, double latitude, double longitude) {
}