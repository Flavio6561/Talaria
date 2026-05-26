package main.java.org.talaria.ttcp.messages.customer;

public record CustomerPositionRequest(String zoneName, String address, double latitude,
                                      double longitude) implements CustomerMessage {
}