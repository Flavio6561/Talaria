package main.java.org.talaria.ttcp.messages.rider;

public record RiderPositionResponse(int id, double latitude, double longitude) implements RiderMessage {
}