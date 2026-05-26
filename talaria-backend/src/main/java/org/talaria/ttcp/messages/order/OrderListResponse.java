package main.java.org.talaria.ttcp.messages.order;

import java.util.List;

public record OrderListResponse(List<OrderSummary> orders) implements OrderMessage {
}