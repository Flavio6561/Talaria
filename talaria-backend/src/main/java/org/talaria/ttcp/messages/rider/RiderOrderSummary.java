package main.java.org.talaria.ttcp.messages.rider;

public record RiderOrderSummary(int id, String restaurantName, double restaurantLatitude, double restaurantLongitude,
                                String customerAddress, double total, double compensation, double customerLatitude,
                                double customerLongitude) {
}