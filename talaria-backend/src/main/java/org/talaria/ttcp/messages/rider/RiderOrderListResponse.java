package main.java.org.talaria.ttcp.messages.rider;

import java.util.List;

public record RiderOrderListResponse(List<RiderOrderSummary> orders) implements RiderMessage {
}