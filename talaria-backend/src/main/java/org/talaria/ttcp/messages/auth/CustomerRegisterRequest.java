package main.java.org.talaria.ttcp.messages.auth;

public record CustomerRegisterRequest(String role, String password, String zoneName, String phone, String username,
                                      String firstName, String lastName, String address, double latitude,
                                      double longitude) implements RegisterRequest {
}