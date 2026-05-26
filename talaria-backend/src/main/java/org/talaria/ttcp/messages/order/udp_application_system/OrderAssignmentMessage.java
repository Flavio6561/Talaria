package main.java.org.talaria.ttcp.messages.order.udp_application_system;

import main.java.org.talaria.ttcp.messages.order.OrderMessage;

public record OrderAssignmentMessage(int orderId, int riderId) implements OrderMessage {
}