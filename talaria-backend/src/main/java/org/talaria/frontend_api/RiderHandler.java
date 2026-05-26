package main.java.org.talaria.frontend_api;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.Customer;
import main.java.org.talaria.entities.Order;
import main.java.org.talaria.entities.Restaurant;
import main.java.org.talaria.entities.Rider;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.exceptions.InvalidOperationException;
import main.java.org.talaria.frontend_api.authentication.SessionManager;
import main.java.org.talaria.services.CustomerService;
import main.java.org.talaria.services.RestaurantService;
import main.java.org.talaria.services.RiderService;
import main.java.org.talaria.services.order.OrderService;
import main.java.org.talaria.services.zone.ZoneService;
import main.java.org.talaria.ttcp.messages.GenericResponse;
import main.java.org.talaria.ttcp.messages.rider.RiderOrderListResponse;
import main.java.org.talaria.ttcp.messages.rider.RiderOrderSummary;
import main.java.org.talaria.ttcp.messages.rider.RiderPositionResponse;
import main.java.org.talaria.ttcp.messages.rider.RiderPositionUpdateRequest;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;

import static main.java.org.talaria.frontend_api.WebApiServer.*;
import static main.java.org.talaria.frontend_api.authentication.SessionManager.authenticate;
import static main.java.org.talaria.services.order.OrderService.MAX_RIDER_TO_RESTAURANT_DISTANCE_METERS;

class RiderHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        if (handlePreflight(httpExchange))
            return;

        SessionManager.UserSession session = authenticate(httpExchange);
        if (session == null) {
            sendErrorResponse(httpExchange, 498, "UNAUTHORIZED", "Token missing or expired");
            return;
        }

        if (!"rider".equals(session.role())) {
            sendErrorResponse(httpExchange, 403, "FORBIDDEN", "Only riders can access this resource");
            return;
        }

        try {
            Connection connection = DatabaseManager.connectToExistingDatabase();
            handleRequest(httpExchange, session, connection);
        } catch (SQLException sqlException) {
            System.err.println("Error connecting to database: " + sqlException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "Database connection error");
        }
    }

    /**
     * Handles the request based on the path.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void handleRequest(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection) throws IOException {
        String method = httpExchange.getRequestMethod();
        String path = httpExchange.getRequestURI().getPath();
        String[] segments = path.split("/");

        if ("GET".equalsIgnoreCase(method) && segments.length == 4 && "orders".equals(segments[3])) { // GET /api/rider/orders
            getAvailableOrders(httpExchange, session, connection);
            return;
        }

        if ("POST".equalsIgnoreCase(method) && segments.length == 6 && "orders".equals(segments[3]) && "apply".equals(segments[5])) { // POST /api/rider/orders/:id/apply
            applyForOrder(httpExchange, session, connection, segments[4]);
            return;
        }

        if ("GET".equalsIgnoreCase(method) && segments.length == 5 && "position".equals(segments[4])) { // GET /api/rider/:id/position
            getRiderPosition(httpExchange, connection, segments[3]);
            return;
        }

        if ("PUT".equalsIgnoreCase(method) && segments.length == 4 && "position".equals(segments[3])) { // PUT /api/rider/position
            updateOwnPosition(httpExchange, session, connection);
            return;
        }

        sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Endpoint not found");
    }

    /**
     * Gets the available orders for the authenticated rider.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void getAvailableOrders(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection) throws IOException {
        ArrayList<RiderOrderSummary> availableOrders = new ArrayList<>();

        try {
            RiderService riderService = new RiderService(connection);
            Rider rider = riderService.getRiderById(session.id());
            OrderService orderService = new OrderService(connection);
            ArrayList<Order> ordersByStatus = orderService.getOrdersByStatus("PREPARING");
            Order currentOrder = orderService.getCurrentOrder(rider.id);
            if (currentOrder != null)
                ordersByStatus.removeIf(order -> order.id == currentOrder.id);
            RestaurantService restaurantService = new RestaurantService(connection);

            CustomerService customerService = new CustomerService(connection);
            for (Order order : ordersByStatus) {
                if (order.riderId > 0)
                    continue;

                Restaurant restaurant = restaurantService.getRestaurantById(order.restaurantId);
                if (restaurant == null || !restaurant.zoneName.equals(rider.zoneName))
                    continue;

                Customer customer = customerService.getCustomerDetails(order.customerId);

                double riderToRestaurantDistance = ZoneService.calculateDistance(rider.latitude, rider.longitude, restaurant.latitude, restaurant.longitude);
                if (riderToRestaurantDistance > MAX_RIDER_TO_RESTAURANT_DISTANCE_METERS)
                    continue;

                availableOrders.add(new RiderOrderSummary(order.id, restaurant.name, restaurant.latitude, restaurant.longitude, customer.address, order.totalAmount, order.totalAmount * 0.1, customer.latitude, customer.longitude));
            }

        } catch (InvalidDataException invalidDataException) {
            System.err.println("Error fetching available rider orders: " + invalidDataException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Invalid order data provided fetching available rider orders");
            return;
        } catch (DatabaseException databaseException) {
            System.err.println("Error fetching available rider orders: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred fetching available rider orders");
            return;
        } catch (Exception exception) {
            System.err.println("Unexpected exception fetching available rider orders: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred fetching available rider orders");
            return;
        }

        sendJsonResponse(httpExchange, 200, new RiderOrderListResponse(availableOrders));
    }

    /**
     * Applies for an order.
     *
     * @param httpExchange   the HTTP exchange object
     * @param session        the authenticated user session
     * @param connection     the database connection
     * @param orderIdSegment the order ID segment
     * @throws IOException if an I/O error occurs
     */
    private void applyForOrder(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, String orderIdSegment) throws IOException {
        try {
            int orderId = Integer.parseInt(orderIdSegment);
            OrderService orderService = new OrderService(connection);

            if (orderService.applyRiderToOrder(orderId, session.id()))
                sendJsonResponse(httpExchange, 200, new GenericResponse(true));
            else
                throw new DatabaseException.DatabaseUpdateException("Database error: rider application update failed");
        } catch (InvalidOperationException.RiderBusy riderBusy) {
            System.err.println(riderBusy.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", riderBusy.getMessage());
        } catch (InvalidDataException invalidDataException) {
            System.err.println("Error applying for order: " + invalidDataException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
        } catch (GeneralSecurityException generalSecurityException) {
            System.err.println("Error applying for order: UDP communication error: " + generalSecurityException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "Error applying for order: internal UDP communication error");
        } catch (DatabaseException | SQLException databaseException) {
            System.err.println("Error applying for order: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred applying for order");
        } catch (Exception exception) {
            System.err.println("Unexpected exception applying for order: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred applying for order");
        }
    }

    /**
     * Gets the position of a rider.
     *
     * @param httpExchange   the HTTP exchange object
     * @param connection     the database connection
     * @param riderIdSegment the rider ID segment
     * @throws IOException if an I/O error occurs
     */
    private void getRiderPosition(HttpExchange httpExchange, Connection connection, String riderIdSegment) throws IOException {
        try {
            int riderId = Integer.parseInt(riderIdSegment);
            RiderService riderService = new RiderService(connection);
            Rider rider = riderService.getRiderById(riderId);
            if (rider == null) {
                sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Rider not found");
                return;
            }

            sendJsonResponse(httpExchange, 200, new RiderPositionResponse(rider.id, rider.latitude, rider.longitude));
        } catch (NumberFormatException numberFormatException) {
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Invalid rider ID");
        } catch (DatabaseException databaseException) {
            System.err.println("Error getting rider position: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred getting rider position");
        } catch (Exception exception) {
            System.err.println("Unexpected exception getting rider position: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred getting rider position");
        }
    }

    /**
     * Updates the position of the authenticated rider.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void updateOwnPosition(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection) throws IOException {
        JsonObject body = parseBody(httpExchange);

        try {
            RiderPositionUpdateRequest riderPositionUpdateRequest = fromJson(body, RiderPositionUpdateRequest.class);

            RiderService riderService = new RiderService(connection);
            if (riderService.updateLocation(session.id(), riderPositionUpdateRequest.latitude(), riderPositionUpdateRequest.longitude()))
                sendJsonResponse(httpExchange, 200, new GenericResponse(true));
            else
                throw new DatabaseException("Unexpected error: rider position update failed");
        } catch (DatabaseException databaseException) {
            System.err.println("Error updating rider position: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred updating rider position");
        } catch (Exception exception) {
            System.err.println("Unexpected exception updating rider position: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred updating rider position");
        }
    }
}