package main.java.org.talaria.ttcp.messages.restaurant;

import java.util.List;

public record MenuResponse(List<MenuProductSummary> menu) implements RestaurantMessage {
}