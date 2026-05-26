package main.java.org.talaria.ttcp.messages.order;

public record OrderDetailResponse(int id, String status, String restaurantName, double restaurantLatitude,
                                  double restaurantLongitude, double customerLatitude, double customerLongitude,
                                  Double riderLatitude, Double riderLongitude, int orderCode) implements OrderMessage {
    public OrderDetailResponse(int id, String status, String restaurantName, double restaurantLatitude, double restaurantLongitude, double customerLatitude, double customerLongitude) {
        this(id, status, restaurantName, restaurantLatitude, restaurantLongitude, customerLatitude, customerLongitude, null, null, 0);
    }
}