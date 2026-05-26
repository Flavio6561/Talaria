package main.java.org.talaria.ttcp.messages.auth;

public record RiderRegisterRequest(String role, String password, String zoneName, String phone, String username,
                                   String firstName, String lastName) implements RegisterRequest {
}