package main.java.org.talaria.services.order;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import main.java.org.talaria.communication.secure.multicast_chat.udp.UdpChatClient;
import main.java.org.talaria.communication.secure.multicast_chat.udp.UdpChatServer;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.Order;
import main.java.org.talaria.entities.Restaurant;
import main.java.org.talaria.entities.Rider;
import main.java.org.talaria.entities.Zone;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.services.RestaurantService;
import main.java.org.talaria.services.zone.ZoneService;
import main.java.org.talaria.ttcp.MessageEnvelope;
import main.java.org.talaria.ttcp.messages.order.udp_application_system.OrderAssignmentMessage;
import main.java.org.talaria.ttcp.messages.order.udp_application_system.OrderAvailableMessage;
import main.java.org.talaria.ttcp.messages.order.udp_application_system.OrderCandidacyMessage;

import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service class for managing multicast chat servers.
 *
 * @author Flavio
 */
public class MulticastServer {
    /**
     * The active zone chat servers.
     */
    private static final ConcurrentHashMap<String, UdpChatServer> activeZoneChatServers = new ConcurrentHashMap<>();
    /**
     * The active zone managers.
     */
    private static final ConcurrentHashMap<String, UdpChatClient> zoneManagers = new ConcurrentHashMap<>();
    /**
     * Contains the order candidates for each order.
     */
    private static final ConcurrentHashMap<Integer, List<Rider>> orderCandidates = new ConcurrentHashMap<>();
    private static final Gson gson = new Gson();
    private static final int ELECTION_DURATION_MS = 15000;
    private static final int ELECTION_RETRY_PERIOD_MS = 25000;

    /**
     * Get or start a chat server for a zone.
     *
     * @param zone the zone
     * @return the host port of the chat server
     */
    static int getOrStartZoneChatServer(Zone zone) {
        UdpChatServer udpChatServer = activeZoneChatServers.get(zone.name());
        if (udpChatServer != null)
            return udpChatServer.hostPort;

        udpChatServer = new UdpChatServer(true);
        int kdcHostPort = udpChatServer.hostPort;
        activeZoneChatServers.put(zone.name(), udpChatServer);

        new Thread(() -> {
            try (UdpChatClient udpChatClient = new UdpChatClient("UDP SERVER MANAGER FOR ZONE " + zone.name(), kdcHostPort, false, false, zone.ip(), false)) {
                Thread.sleep(200);
                udpChatClient.connect();
                zoneManagers.put(zone.name(), udpChatClient);
                while (true)
                    handleMulticastMessage(udpChatClient.receiveMessage());
            } catch (GeneralSecurityException | InterruptedException exception) {
                System.err.println("Error in UDP server manager for zone " + zone.name() + ": " + exception.getMessage());
            }
        }, "UDP SERVER MANAGER FOR ZONE " + zone.name()).start();

        return udpChatServer.hostPort;
    }

    /**
     * Handles a multicast message.
     *
     * @param message the message to handle
     */
    private static void handleMulticastMessage(String message) {
        JsonObject envelopeJson = JsonParser.parseString(message).getAsJsonObject();
        String messageType = envelopeJson.get("messageType").getAsString();
        JsonObject messageJson = envelopeJson.get("message").getAsJsonObject();

        if ("OrderCandidacyMessage".equals(messageType)) {
            OrderCandidacyMessage orderCandidacyMessage = gson.fromJson(messageJson, OrderCandidacyMessage.class);
            orderCandidates.computeIfAbsent(orderCandidacyMessage.orderId(), ignored -> Collections.synchronizedList(new ArrayList<>())).add(orderCandidacyMessage.rider());
            System.out.println("Received candidacy from rider " + orderCandidacyMessage.rider().id + " for order " + orderCandidacyMessage.orderId());
        }
    }

    /**
     * Publishes an order to the multicast group and starts the election process.
     *
     * @param order the order to publish
     * @param zone  the zone to publish to
     */
    static void publishOrder(Order order, Zone zone) {
        UdpChatClient udpChatClient = zoneManagers.get(zone.name());
        if (udpChatClient == null) {
            getOrStartZoneChatServer(zone);
            try {
                Thread.sleep(1000);
            } catch (InterruptedException interruptedException) {
                System.err.println("Error sleeping while waiting for zone server to start: " + interruptedException.getMessage());
            }
            udpChatClient = zoneManagers.get(zone.name());

            if (udpChatClient == null)
                throw new RuntimeException("Failed to start UDP server for zone " + zone.name());
        }

        OrderAvailableMessage orderAvailableMessage = new OrderAvailableMessage(order);
        MessageEnvelope messageEnvelope = new MessageEnvelope(orderAvailableMessage);
        udpChatClient.sendChatMessage(gson.toJson(messageEnvelope));

        new Timer().schedule(new TimerTask() {
            @SuppressWarnings("BusyWait")
            @Override
            public void run() {
                while (!processElection(order.id, zone.name())) {
                    try {
                        Thread.sleep(ELECTION_RETRY_PERIOD_MS);
                    } catch (InterruptedException interruptedException) {
                        System.err.println("Error sleeping while waiting for re-election: " + interruptedException.getMessage());
                    }
                }
            }
        }, ELECTION_DURATION_MS);
    }

    /**
     * Publishes all orders to the multicast group.
     *
     * @param connection the database connection
     * @throws DatabaseException if an error occurs during the database operation
     */
    public static void publishOrders(Connection connection) throws DatabaseException {
        ZoneService zoneService = new ZoneService(connection);
        OrderService orderService = new OrderService(connection);
        ArrayList<Zone> allZones = zoneService.getAllZones();

        for (Zone zone : allZones) {
            ArrayList<Order> orders = orderService.getOrdersByZone(zone.name());
            for (Order order : orders)
                if (order.riderId <= 0 && "PREPARING".equals(order.status))
                    publishOrder(order, zone);
        }
    }

    /**
     * Processes the election for an order.
     *
     * @param orderId  the order id
     * @param zoneName the zone name
     * @return true if the election was successful, false otherwise
     */
    private static boolean processElection(int orderId, String zoneName) {
        try {
            Connection connection = DatabaseManager.connectToExistingDatabase();
            OrderService orderService = new OrderService(connection);

            Order order = orderService.getOrderById(orderId);
            if (order == null || !order.status.equals("PREPARING"))
                return true;

            List<Rider> candidates = orderCandidates.remove(order.id);
            if (candidates == null || candidates.isEmpty()) {
                System.out.println("No candidates for order " + order.id);
                return false;
            }

            RestaurantService restaurantService = new RestaurantService(connection);
            Restaurant restaurant = restaurantService.getRestaurantById(order.restaurantId);

            OrderService.RiderCandidate bestRiderCandidate = orderService.selectBestRiderCandidate(restaurant, order.id);
            if (bestRiderCandidate != null) {
                orderService.assignRiderToOrder(order.id, bestRiderCandidate.rider().id);

                OrderAssignmentMessage orderAssignmentMessage = new OrderAssignmentMessage(order.id, bestRiderCandidate.rider().id);
                MessageEnvelope messageEnvelope = new MessageEnvelope(orderAssignmentMessage);
                zoneManagers.get(zoneName).sendChatMessage(gson.toJson(messageEnvelope));
                System.out.println("Order " + order.id + " assigned to rider " + bestRiderCandidate.rider().id);
                return true;
            } else {
                System.out.println("No rider candidate found for order " + order.id);
                return false;
            }
        } catch (InvalidDataException | DatabaseException | SQLException exception) {
            System.err.println("Error processing election for order " + orderId + ": " + exception.getMessage());
            return false;
        }
    }
}