package main.java.org.talaria.ttcp.messages.order.udp_application_system;

import main.java.org.talaria.entities.Rider;
import main.java.org.talaria.ttcp.messages.order.OrderMessage;

public record OrderCandidacyMessage(int orderId, Rider rider) implements OrderMessage {
}