package main.java.org.talaria.ttcp.messages.auth;

import main.java.org.talaria.ttcp.messages.AuthMessage;

public record LoginResponse(String username, String role, String token, Object id, String zoneName,
                            double balance) implements AuthMessage {
}