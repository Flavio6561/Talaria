package main.java.org.talaria.ttcp.messages.auth;

import main.java.org.talaria.ttcp.messages.AuthMessage;

public record RegisterResponse(boolean success) implements AuthMessage {
}