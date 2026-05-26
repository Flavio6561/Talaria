package main.java.org.talaria.ttcp.messages.customer;

public record CustomerBalanceRequest(double amount) implements CustomerMessage {
}