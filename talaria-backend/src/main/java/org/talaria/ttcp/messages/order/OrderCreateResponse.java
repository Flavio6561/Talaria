package main.java.org.talaria.ttcp.messages.order;

public record OrderCreateResponse(int id, String status) implements OrderMessage {
}