package main.java.org.talaria.ttcp.messages.restaurant;

import java.util.List;

public record RestaurantListResponse(List<RestaurantSummary> restaurants) implements RestaurantMessage {
}