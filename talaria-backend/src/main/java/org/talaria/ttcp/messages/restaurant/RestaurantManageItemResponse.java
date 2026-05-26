package main.java.org.talaria.ttcp.messages.restaurant;

public record RestaurantManageItemResponse(boolean success, Integer id, String name, Double price,
                                           Integer timer) implements RestaurantMessage {
}