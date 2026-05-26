package main.java.org.talaria.ttcp.messages.profile;

public record ProfileResponse(int id, String username, String role, String name, String zoneName, double balance,
                              String address, String vatNumber, String openingTime, String closingTime,
                              double latitude, double longitude, int radiusMeters) implements ProfileMessage {
}