package main.java.org.talaria.ttcp.messages.rider;

public record RiderPositionUpdateRequest(double latitude, double longitude) implements RiderMessage {
}