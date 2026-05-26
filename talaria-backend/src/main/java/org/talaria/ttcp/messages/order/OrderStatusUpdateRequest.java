package main.java.org.talaria.ttcp.messages.order;

public record OrderStatusUpdateRequest(String status, int orderCode) implements OrderMessage {
}