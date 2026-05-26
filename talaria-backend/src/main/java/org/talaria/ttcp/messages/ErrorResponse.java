package main.java.org.talaria.ttcp.messages;

import main.java.org.talaria.ttcp.Message;

public record ErrorResponse(String code, String message) implements Message {
}