package main.java.org.talaria.ttcp.messages;

import main.java.org.talaria.ttcp.Message;

public record GenericResponse(boolean success) implements Message {
}