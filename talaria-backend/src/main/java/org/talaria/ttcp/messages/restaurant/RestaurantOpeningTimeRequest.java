package main.java.org.talaria.ttcp.messages.restaurant;

public record RestaurantOpeningTimeRequest(String openingTime, String closingTime) implements RestaurantMessage {
}