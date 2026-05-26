package main.java.org.talaria.ttcp.messages.auth;

import main.java.org.talaria.ttcp.messages.AuthMessage;

public record LoginRequest(String username, String password, String role) implements AuthMessage {
}