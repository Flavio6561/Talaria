package main.java.org.talaria.ttcp.messages.order;

public record OrderSummary(int id, String status, String orderDate, String restaurantName, double total, int riderId,
                           String customerPhone, String riderPhone, String restaurantPhone,
                           String zoneName, double restaurantLatitude, double restaurantLongitude,
                           double customerLatitude, double customerLongitude, double riderLatitude,
                           double riderLongitude, int orderCode) {
}