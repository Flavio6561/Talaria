package main.java.org.talaria.services.order;

import com.google.gson.Gson;
import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.secure.multicast_chat.udp.UdpChatClient;
import main.java.org.talaria.database.crud.OrderCRUD;
import main.java.org.talaria.database.crud.RiderCRUD;
import main.java.org.talaria.database.crud.ZoneCRUD;
import main.java.org.talaria.entities.*;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.exceptions.InvalidOperationException;
import main.java.org.talaria.services.CustomerService;
import main.java.org.talaria.services.OrderItemService;
import main.java.org.talaria.services.RestaurantService;
import main.java.org.talaria.services.RiderService;
import main.java.org.talaria.services.zone.ZoneService;
import main.java.org.talaria.ttcp.MessageEnvelope;
import main.java.org.talaria.ttcp.messages.order.udp_application_system.OrderCandidacyMessage;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service class for managing orders.
 *
 * @author Marco Stagi
 * @author Flavio
 */
public class OrderService {
    public static final int MAX_CUSTOMER_TO_RESTAURANT_DISTANCE_METERS = 10000;
    public static final int MAX_RIDER_TO_RESTAURANT_DISTANCE_METERS = 7000;
    private static final int MAX_PICK_UP_DISTANCE_METERS = 100;
    private static final int MAX_DELIVERY_DISTANCE_METERS = 100;

    private static final int ORDER_CODE_VALIDITY_SECONDS = 60;
    private static final int MIN_ORDER_CODE = 100000;
    private static final int MAX_ORDER_CODE = 999999;
    private static final String PICKUP_STATUS = "PICKED_UP";
    private static final String DELIVERY_STATUS = "DELIVERED";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ConcurrentHashMap<String, OrderCodeEntry> ORDER_CODES = new ConcurrentHashMap<>();

    private final OrderCRUD orderCRUD;
    private final CustomerService customerService;
    private final RiderCRUD riderCRUD;
    private final ZoneCRUD zoneCRUD;
    private final OrderItemService orderItemService;
    private final RestaurantService restaurantService;
    private final RiderService riderService;

    /**
     * Constructor for OrderService.
     *
     * @param connection the database connection to use
     */
    public OrderService(Connection connection) {
        this.orderCRUD = new OrderCRUD(connection);
        this.riderCRUD = new RiderCRUD(connection);
        this.zoneCRUD = new ZoneCRUD(connection);
        this.customerService = new CustomerService(connection);
        this.orderItemService = new OrderItemService(connection);
        this.restaurantService = new RestaurantService(connection);
        this.riderService = new RiderService(connection);
    }

    /**
     * Calculate the total amount for an order.
     *
     * @param orderItems the order items
     * @param customer   the customer
     * @return the total amount
     * @throws InvalidDataException if the total amount is invalid
     */
    private static double getTotalAmount(ArrayList<OrderItem> orderItems, Customer customer) throws InvalidDataException {
        double totalAmount = 0;
        for (OrderItem orderItem : orderItems) {
            if (orderItem.quantity <= 0)
                throw new InvalidDataException("Item quantity must be greater than zero");

            if (orderItem.priceAtPurchase < 0)
                throw new InvalidDataException("Item price cannot be negative");

            totalAmount += (orderItem.priceAtPurchase * orderItem.quantity);
        }

        if (customer.balance < totalAmount)
            throw new InvalidDataException("Customer balance is insufficient");
        return totalAmount;
    }

    private static String getOrderCodeKey(int orderId, String targetStatus) {
        return orderId + "||" + targetStatus;
    }

    /**
     * Create a new order for a customer.
     *
     * @param customerId   the customer id
     * @param restaurantId the restaurant id
     * @param orderItems   the order items
     * @return the created order
     * @throws DatabaseException                          if database error occurs
     * @throws InvalidDataException                       if invalid data is provided
     * @throws InvalidOperationException.RestaurantClosed if the restaurant is closed
     */
    public Order createNewOrder(int customerId, int restaurantId, ArrayList<OrderItem> orderItems) throws DatabaseException, InvalidDataException, InvalidOperationException.RestaurantClosed {
        Restaurant restaurant = restaurantService.getRestaurantById(restaurantId);
        if (restaurant == null)
            throw new InvalidDataException("Restaurant does not exist");

        if (!restaurant.isOpen())
            throw new InvalidOperationException.RestaurantClosed();

        Customer customer = customerService.getCustomerDetails(customerId);
        if (customer == null)
            throw new InvalidDataException("Customer does not exist");

        if (orderItems == null || orderItems.isEmpty())
            throw new InvalidDataException("Order must contain at least one item");

        double totalAmount = getTotalAmount(orderItems, customer);

        Order order = new Order(-1, customerId, restaurantId, -1, totalAmount, "CREATED", Timestamp.from(Instant.now()));

        if (orderCRUD.insertOrder(order)) {
            Zone zone = zoneCRUD.getZoneByName(restaurant.zoneName);

            if (!(customerService.removeFromBalance(customerId, totalAmount)))
                throw new DatabaseException("Error removing customer balance: database error");

            System.out.println("Order created with success from customer " + customer.firstName + " " + customer.lastName + " (ID: " + customerId + ") | Order ID: " + order.id);

            for (OrderItem orderItem : orderItems)
                orderItemService.addItemToOrder(order.id, orderItem.productId, orderItem.quantity, orderItem.priceAtPurchase);

            MulticastServer.getOrStartZoneChatServer(zone);

            return order;
        } else
            throw new DatabaseException("Error creating order: database error");
    }

    /**
     * Get all orders for a customer.
     *
     * @param customerId the customer id
     * @return the list of orders
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Order> getOrdersByCustomerId(int customerId) throws DatabaseException {
        return orderCRUD.getOrdersByCustomer(customerId);
    }

    /**
     * Finalizes the assignment of a rider to an order.
     *
     * @param orderId the order id
     * @param riderId the rider id
     * @throws DatabaseException if database error occurs
     */
    void assignRiderToOrder(int orderId, int riderId) throws DatabaseException, InvalidDataException {
        Rider rider = riderService.getRiderById(riderId);
        if (rider == null)
            throw new InvalidDataException("Invalid rider ID");

        Order order = orderCRUD.getOrder(orderId);
        if (order == null)
            throw new InvalidDataException("Invalid order ID");

        if (!order.status.equals("PREPARING"))
            throw new InvalidDataException("Order is not in PREPARING status: cannot assign rider to order");

        if (!riderCRUD.updateStatus(riderId, "BUSY"))
            throw new DatabaseException("Error updating rider status: database error");

        if (orderCRUD.assignRider(orderId, riderId)) {
            if (!riderCRUD.clearAllOrderApplications(orderId))
                throw new DatabaseException("Error clearing all order applications: database error");
        } else {
            riderCRUD.updateStatus(riderId, "FREE");
            throw new DatabaseException("Error assigning rider to order: database error");
        }
    }

    /**
     * Assign a rider to an order.
     *
     * @param id      the order id
     * @param riderId the rider id
     * @return true if the rider was assigned successfully, false otherwise
     * @throws DatabaseException                   if database error occurs
     * @throws InvalidDataException                if invalid data is provided
     * @throws InvalidOperationException.RiderBusy if the rider is already assigned to another order
     */
    public boolean applyRiderToOrder(int id, int riderId) throws DatabaseException, InvalidOperationException.RiderBusy, InvalidDataException, GeneralSecurityException, SQLException {
        Order order = orderCRUD.getOrder(id);
        if (order == null)
            throw new InvalidDataException("Invalid order ID");

        Rider rider = riderService.getRiderById(riderId);
        if (rider == null)
            throw new InvalidDataException("Invalid rider ID");

        if (!rider.status.equals("FREE") || rider.idOrderAppliedTo > 0)
            throw new InvalidOperationException.RiderBusy();

        Restaurant restaurant = restaurantService.getRestaurantById(order.restaurantId);
        Customer customer = customerService.getCustomerDetails(order.customerId);
        if (restaurant == null || customer == null)
            throw new InvalidDataException("Invalid order metadata for rider assignment");

        Zone zone = zoneCRUD.getZoneByName(restaurant.zoneName);
        if (zone == null)
            throw new InvalidDataException("Zone not found for restaurant " + restaurant.id);

        double riderToRestaurantDistanceMeters = ZoneService.calculateDistance(rider.latitude, rider.longitude, restaurant.latitude, restaurant.longitude);
        if (riderToRestaurantDistanceMeters > MAX_RIDER_TO_RESTAURANT_DISTANCE_METERS)
            throw new InvalidDataException("Rider is farther than than " + MAX_RIDER_TO_RESTAURANT_DISTANCE_METERS + " meters from the restaurant");

        rider.idOrderAppliedTo = id;
        if (!riderCRUD.updateRider(rider))
            throw new DatabaseException("Error updating applying order id to rider: database error");

        @SuppressWarnings("resource")
        UdpChatClient udpChatClient = MulticastClient.startOrGetRiderChatClient(rider);
        OrderCandidacyMessage orderCandidacyMessage = new OrderCandidacyMessage(id, rider);
        MessageEnvelope messageEnvelope = new MessageEnvelope(orderCandidacyMessage);
        try {
            Thread.sleep(CommunicationUtilities.DEFAULT_WAIT_SERVER_TIME_MS); // Waiting for 'potential' server start. We don't have to worry about stopping the API; other requests are handled by separate threads
        } catch (InterruptedException interruptedException) {
            System.err.println("Error applying to order: Thread interrupted while waiting for message to be sent: " + interruptedException.getMessage());
            return false;
        }
        udpChatClient.sendChatMessage(new Gson().toJson(messageEnvelope));
        System.out.println("Rider " + rider.id + " sent application to order " + id);

        return true;
    }

    /**
     * Change the status of an order.
     *
     * @param id        the order id
     * @param newStatus the new status of the order
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public void changeOrderStatus(int id, String newStatus, String role, int orderCode) throws DatabaseException, InvalidOperationException {
        Order order = orderCRUD.getOrder(id);
        if (order == null)
            throw new InvalidDataException("Invalid order ID");

        Restaurant restaurant = restaurantService.getRestaurantById(order.restaurantId);
        if (restaurant == null)
            throw new InvalidDataException("Restaurant associated to order " + id + " not found");

        Zone zone = zoneCRUD.getZoneByName(restaurant.zoneName);
        if (zone == null)
            throw new InvalidDataException("Zone associated to restaurant " + restaurant.id + " not found");

        if (newStatus == null || newStatus.trim().isEmpty())
            throw new InvalidDataException("Status cannot be empty");

        String normalizedStatus = newStatus.trim().toUpperCase();
        String currentStatus = order.status == null ? "" : order.status.toUpperCase();

        if (!restaurant.isOpen() && role.equals("restaurant") && "PREPARING".equals(normalizedStatus))
            throw new InvalidOperationException("New status " + newStatus + " cannot be set: restaurant is closed");

        if (!isValidTransition(currentStatus, normalizedStatus))
            throw new InvalidDataException("Invalid order status transition: " + currentStatus + " -> " + normalizedStatus);

        if (DELIVERY_STATUS.equals(normalizedStatus)) {
            if (!role.equals("rider"))
                throw new InvalidOperationException("New status " + newStatus + " cannot be set: you are not a rider");

            double totalCost = order.totalAmount;
            double riderFee = totalCost * 0.1;
            double restaurantRevenue = totalCost - riderFee;

            Rider rider = riderService.getRiderById(order.riderId);
            if (rider == null)
                throw new InvalidDataException("Rider associated to order " + id + " not found");

            Customer customer = customerService.getCustomerDetails(order.customerId);
            if (customer == null)
                throw new InvalidDataException("Customer associated to order " + id + " not found");

            double distanceRiderToCustomer = ZoneService.calculateDistance(rider.latitude, rider.longitude, customer.latitude, customer.longitude);
            if (distanceRiderToCustomer > MAX_DELIVERY_DISTANCE_METERS)
                throw new InvalidOperationException("You can't deliver the order if you are not at least " + MAX_DELIVERY_DISTANCE_METERS + " meters away from the customer");

            verifyOrderCode(id, DELIVERY_STATUS, orderCode);

            rider.status = "FREE";
            rider.balance += riderFee;
            riderCRUD.updateRider(rider);

            restaurant.balance += restaurantRevenue;
            restaurantService.updateRestaurant(restaurant);
        }

        if (PICKUP_STATUS.equals(normalizedStatus)) {
            if (!role.equals("rider"))
                throw new InvalidOperationException("New status " + newStatus + " cannot be set: you are not a rider");
            else {
                Rider rider = riderService.getRiderById(order.riderId);
                if (rider == null)
                    throw new InvalidDataException("Rider associated to order " + id + " not found");

                double distanceRiderToRestaurant = ZoneService.calculateDistance(rider.latitude, rider.longitude, restaurant.latitude, restaurant.longitude);
                if (distanceRiderToRestaurant > MAX_PICK_UP_DISTANCE_METERS)
                    throw new InvalidOperationException("You can't pick up the order if you are not at least " + MAX_PICK_UP_DISTANCE_METERS + " meters away from the restaurant");

                verifyOrderCode(id, PICKUP_STATUS, orderCode);
            }
        }

        if ("PREPARING".equals(normalizedStatus)) {
            if (role.equals("restaurant"))
                MulticastServer.publishOrder(order, zone);
            else
                throw new InvalidOperationException("New status " + newStatus + " cannot be set: you are not a restaurant");
        }

        if (orderCRUD.updateStatus(id, normalizedStatus)) {
            if (PICKUP_STATUS.equals(newStatus))
                ORDER_CODES.remove(getOrderCodeKey(id, PICKUP_STATUS));
            if (DELIVERY_STATUS.equals(newStatus))
                ORDER_CODES.remove(getOrderCodeKey(id, DELIVERY_STATUS));

            System.out.println("Status of order n." + id + " updated: " + normalizedStatus);
        }
    }

    public int getOrderCodeForRole(Order order, String role) {
        if (order == null || role == null)
            return 0;

        if ("restaurant".equals(role) && "PREPARING".equals(order.status) && order.riderId > 0)
            return getOrCreateOrderCode(order.id, PICKUP_STATUS);

        if ("customer".equals(role) && PICKUP_STATUS.equals(order.status))
            return getOrCreateOrderCode(order.id, DELIVERY_STATUS);

        return 0;
    }

    private int getOrCreateOrderCode(int orderId, String targetStatus) {
        String orderCodeKey = getOrderCodeKey(orderId, targetStatus);
        Instant now = Instant.now();
        OrderCodeEntry orderCodeEntry = ORDER_CODES.compute(orderCodeKey, (key, existingOrderCodeEntry) -> {
            if (existingOrderCodeEntry != null && existingOrderCodeEntry.expiresAt().isAfter(now))
                return existingOrderCodeEntry;

            int code = RANDOM.nextInt((MAX_ORDER_CODE - MIN_ORDER_CODE) + 1) + MIN_ORDER_CODE;
            return new OrderCodeEntry(code, now.plusSeconds(ORDER_CODE_VALIDITY_SECONDS));
        });

        return orderCodeEntry.code();
    }

    private void verifyOrderCode(int orderId, String targetStatus, int userCode) throws InvalidOperationException {
        if (userCode < MIN_ORDER_CODE || userCode > MAX_ORDER_CODE)
            throw new InvalidOperationException("Order code must be a valid 6-digit number");

        int orderCode = getOrCreateOrderCode(orderId, targetStatus);
        if (userCode != orderCode)
            throw new InvalidOperationException("Invalid order code");
    }

    private boolean isValidTransition(String currentStatus, String newStatus) {
        if (currentStatus.equals(newStatus))
            return true;

        return switch (currentStatus) {
            case "CREATED" -> "PREPARING".equals(newStatus);
            case "PREPARING" -> "PICKED_UP".equals(newStatus);
            case "PICKED_UP" -> "DELIVERED".equals(newStatus);
            default -> false;
        };
    }

    /**
     * Cancel an order and remove it from the database.
     *
     * @param id the order id
     * @throws DatabaseException         if database error occurs
     * @throws InvalidDataException      if invalid data is provided
     * @throws InvalidOperationException if the order is already arrived or finished
     */
    public void cancelAndRemoveOrder(int id, boolean allowPreparing) throws DatabaseException, InvalidDataException, InvalidOperationException {
        Order order = orderCRUD.getOrder(id);
        if (order == null)
            throw new InvalidDataException("Order not found");

        boolean canCancel = "CREATED".equals(order.status) || (allowPreparing && "PREPARING".equals(order.status));
        if (!canCancel)
            throw new InvalidOperationException("Cannot cancel an order that has already been processed");

        customerService.addToBalance(order.customerId, order.totalAmount);

        orderCRUD.deleteOrder(id);
    }

    /**
     * Update the items in an order.
     *
     * @param id         the order id
     * @param orderItems the new items for the order
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data is provided
     */
    public void updateOrderItems(int id, ArrayList<OrderItem> orderItems) throws DatabaseException, InvalidDataException {
        if (!orderItemService.clearOrder(id))
            throw new DatabaseException("Error updating order items: database error");

        for (OrderItem orderItem : orderItems)
            orderItemService.addItemToOrder(id, orderItem.productId, orderItem.quantity, orderItem.priceAtPurchase);
    }

    /**
     * Get an order by id.
     *
     * @param id the order id
     * @return the order
     * @throws DatabaseException if database error occurs
     */
    public Order getOrderById(int id) throws DatabaseException {
        return orderCRUD.getOrder(id);
    }

    /**
     * Get all orders by status.
     *
     * @param status the status to filter by
     * @return an array list of orders with the given status, or an empty array list if none found
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Order> getOrdersByStatus(String status) throws DatabaseException {
        return orderCRUD.getOrdersByStatus(status);
    }

    /**
     * Get all orders.
     *
     * @return an array list of all orders, or an empty array list if none found
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Order> getOrders() throws DatabaseException {
        return orderCRUD.getOrders();
    }

    /**
     * Get all orders by zone_name.
     *
     * @param zoneName the zone_name to filter by
     * @return an array list of orders with the given zone_name, or an empty array list if none found
     * @throws DatabaseException if database error occurs
     */
    ArrayList<Order> getOrdersByZone(String zoneName) throws DatabaseException {
        return orderCRUD.getOrdersByZone(zoneName);
    }

    /**
     * Get all orders by rider.
     *
     * @param riderId the rider id
     * @return an array list of orders with the given rider, or an empty array list if none found
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Order> getOrdersByRider(int riderId) throws DatabaseException {
        return orderCRUD.getOrdersByRider(riderId);
    }

    /**
     * Get the current applied order for a rider.
     *
     * @param riderId the rider id
     * @return the current order for the rider, or null if none found
     * @throws DatabaseException.DatabaseQueryException if database error occurs
     */
    public Order getCurrentOrder(int riderId) throws DatabaseException.DatabaseQueryException {
        return orderCRUD.getCurrentRiderAppliedOrder(riderId);
    }

    /**
     * Get all orders by restaurant.
     *
     * @param restaurantId the restaurant id
     * @return an array list of orders with the given restaurant, or an empty array list if none found
     * @throws DatabaseException if database error occurs
     */
    public ArrayList<Order> getOrdersByRestaurant(int restaurantId) throws DatabaseException {
        return orderCRUD.getOrdersByRestaurant(restaurantId);
    }

    /**
     * Gets the best rider candidate for a restaurant generic order.
     *
     * @param restaurant the restaurant
     * @param orderId    the order id
     * @return the best rider candidate
     * @throws DatabaseException if database error occurs
     */
    RiderCandidate selectBestRiderCandidate(Restaurant restaurant, int orderId) throws DatabaseException {
        ArrayList<Rider> availableRiders = riderCRUD.getAvailableRidersByZoneAndAppliedToOrder(restaurant.zoneName, orderId);
        if (availableRiders.isEmpty())
            return null;

        Timestamp oneHourAgo = Timestamp.from(Instant.now().minusSeconds(3600));
        RiderCandidate bestCandidate = null;

        for (Rider availableRider : availableRiders) {
            double riderToRestaurantDistanceMeters = ZoneService.calculateDistance(availableRider.latitude, availableRider.longitude, restaurant.latitude, restaurant.longitude);
            if (riderToRestaurantDistanceMeters > MAX_RIDER_TO_RESTAURANT_DISTANCE_METERS)
                continue;

            int recentOrdersCount = orderCRUD.countOrdersByRiderSince(availableRider.id, oneHourAgo);
            Timestamp lastOrderDate = orderCRUD.getMostRecentOrderDateByRider(availableRider.id);
            RiderCandidate candidate = new RiderCandidate(availableRider, recentOrdersCount, riderToRestaurantDistanceMeters, lastOrderDate);

            if (bestCandidate == null || RiderScoring.RIDER_CANDIDATE_COMPARATOR.compare(candidate, bestCandidate) < 0)
                bestCandidate = candidate;
        }

        return bestCandidate;
    }

    private record OrderCodeEntry(int code, Instant expiresAt) {
    }

    /**
     * Record for a rider candidate.
     *
     * @param rider
     * @param recentOrdersCount
     * @param riderToRestaurantDistanceMeters
     * @param lastOrderDate
     */
    record RiderCandidate(Rider rider, int recentOrdersCount, double riderToRestaurantDistanceMeters,
                          Timestamp lastOrderDate) {
    }

    /**
     * Utility class for calculating the score of a rider candidate.
     */
    private static class RiderScoring {
        private static final double PENALTY_PER_RECENT_ORDER = 800;
        private static final double REWARD_PER_IDLE_MINUTE = 20;
        private static final long MAX_IDLE_MINUTES_REWARDED = 120;
        private static final Comparator<RiderCandidate> RIDER_CANDIDATE_COMPARATOR =
                Comparator.comparingDouble(RiderScoring::calculateRiderScore)
                        .thenComparingInt(riderCandidate -> riderCandidate.rider.id);

        private static double calculateRiderScore(RiderCandidate riderCandidate) {
            double distanceScore = riderCandidate.riderToRestaurantDistanceMeters;
            double workloadPenalty = riderCandidate.recentOrdersCount * PENALTY_PER_RECENT_ORDER;

            long idleMinutes = calculateIdleMinutes(riderCandidate.lastOrderDate);
            double idleReward = Math.min(idleMinutes, MAX_IDLE_MINUTES_REWARDED) * REWARD_PER_IDLE_MINUTE;

            return distanceScore + workloadPenalty - idleReward;
        }

        private static long calculateIdleMinutes(Timestamp lastOrderDate) {
            if (lastOrderDate == null) {
                return MAX_IDLE_MINUTES_REWARDED;
            }
            Instant now = Instant.now();
            Instant lastOrder = lastOrderDate.toInstant();

            if (lastOrder.isAfter(now))
                return 0;

            return ChronoUnit.MINUTES.between(lastOrder, now);
        }
    }
}