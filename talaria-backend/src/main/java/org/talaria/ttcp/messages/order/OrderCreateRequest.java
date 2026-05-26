package main.java.org.talaria.ttcp.messages.order;

import java.util.List;

public record OrderCreateRequest(int restaurantId, List<OrderItemRequest> items) implements OrderMessage {
}