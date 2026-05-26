package main.java.org.talaria.ttcp.messages.order.udp_application_system;

import main.java.org.talaria.entities.Order;
import main.java.org.talaria.ttcp.messages.order.OrderMessage;

public record OrderAvailableMessage(Order order) implements OrderMessage {
}