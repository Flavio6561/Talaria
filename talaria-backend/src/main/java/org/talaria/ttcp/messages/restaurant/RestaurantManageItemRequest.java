package main.java.org.talaria.ttcp.messages.restaurant;

public record RestaurantManageItemRequest(String name, double price, int timer) implements RestaurantMessage {
}