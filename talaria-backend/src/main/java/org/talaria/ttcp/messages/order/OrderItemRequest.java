package main.java.org.talaria.ttcp.messages.order;

public record OrderItemRequest(int productId, int quantity) {
}