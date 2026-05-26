package main.java.org.talaria.ttcp.messages.auth;

public record RestaurantRegisterRequest(String role, String password, String zoneName, String phone, String vatNumber,
                                        String name, String address, double latitude, double longitude,
                                        String openingTime, String closingTime) implements RegisterRequest {
}