package main.java.org.talaria.frontend_api;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.*;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.exceptions.InvalidOperationException;
import main.java.org.talaria.frontend_api.authentication.SessionManager;
import main.java.org.talaria.services.*;
import main.java.org.talaria.services.order.OrderService;
import main.java.org.talaria.ttcp.messages.GenericResponse;
import main.java.org.talaria.ttcp.messages.order.*;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;

import static main.java.org.talaria.frontend_api.WebApiServer.*;
import static main.java.org.talaria.frontend_api.authentication.SessionManager.authenticate;

class OrderHandler implements HttpHandler {
    /**
     * Gets the order detail response.
     *
     * @param connection the database connection
     * @param orderById  the order
     * @return the order detail response
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data exception occurs
     */
    private static OrderDetailResponse getOrderDetailResponse(Connection connection, Order orderById, String role) throws DatabaseException, InvalidDataException {
        RestaurantService restaurantService = new RestaurantService(connection);
        Restaurant restaurantById = restaurantService.getRestaurantById(orderById.restaurantId);
        CustomerService customerService = new CustomerService(connection);
        Customer customer = customerService.getCustomerDetails(orderById.customerId);
        OrderService orderService = new OrderService(connection);

        Double riderLatitude = null;
        Double riderLongitude = null;
        if (orderById.riderId > 0) {
            RiderService riderService = new RiderService(connection);
            Rider rider = riderService.getRiderById(orderById.riderId);
            if (rider != null) {
                riderLatitude = rider.latitude;
                riderLongitude = rider.longitude;
            }
        }

        int orderCode = orderService.getOrderCodeForRole(orderById, role);
        return new OrderDetailResponse(orderById.id, orderById.status, restaurantById.name, restaurantById.latitude, restaurantById.longitude, customer.latitude, customer.longitude, riderLatitude, riderLongitude, orderCode);
    }

    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        if (handlePreflight(httpExchange)) return;

        SessionManager.UserSession session = authenticate(httpExchange);
        if (session == null) {
            sendErrorResponse(httpExchange, 498, "UNAUTHORIZED", "Token missing or expired");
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
        JsonObject body = ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method)) ? parseBody(httpExchange) : new JsonObject();

        if ("POST".equalsIgnoreCase(method) && segments.length == 3) { // POST /api/orders
            createOrder(httpExchange, session, connection, body);
            return;
        }

        if ("GET".equalsIgnoreCase(method) && segments.length == 4 && "mine".equals(segments[3])) { // GET /api/orders/mine
            getOwnOrders(httpExchange, session, connection);
            return;
        }

        if ("GET".equalsIgnoreCase(method) && segments.length == 4) { // GET /api/orders/:id
            getOrderDetails(httpExchange, session, connection, segments[3]);
            return;
        }

        if ("PUT".equalsIgnoreCase(method) && segments.length == 5 && "state".equals(segments[4])) { // PUT /api/orders/:id/state
            updateOrderState(httpExchange, session, connection, segments[3], body);
            return;
        }

        if ("DELETE".equalsIgnoreCase(method) && segments.length == 4) { // DELETE /api/orders/:id
            deleteOrder(httpExchange, session, connection, segments[3]);
            return;
        }

        sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Endpoint not found");
    }

    /**
     * Creates a new order.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @param body         the request body
     * @throws IOException if an I/O error occurs
     */
    private void createOrder(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, JsonObject body) throws IOException {
        if (!session.role().equals("customer")) {
            sendErrorResponse(httpExchange, 403, "FORBIDDEN", "Only customers can create orders");
            return;
        }

        try {
            OrderCreateRequest orderCreateRequest = fromJson(body, OrderCreateRequest.class);
            ArrayList<OrderItem> orderItems = new ArrayList<>();

            for (OrderItemRequest orderItemRequest : orderCreateRequest.items()) {
                ProductService productService = new ProductService(connection);
                Product productById = productService.getProductById(orderItemRequest.productId());
                orderItems.add(new OrderItem(-1, orderItemRequest.productId(), orderItemRequest.quantity(), productById.price));
            }

            OrderService orderService = new OrderService(connection);
            Order newOrder = orderService.createNewOrder(session.id(), orderCreateRequest.restaurantId(), orderItems);

            sendJsonResponse(httpExchange, 200, new OrderCreateResponse(newOrder.id, newOrder.status));
        } catch (InvalidOperationException.RestaurantClosed restaurantClosed) {
            System.err.println("Order creation failed: " + restaurantClosed.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Restaurant is closed");
        } catch (InvalidDataException invalidDataException) {
            System.err.println("New order creation failed: " + invalidDataException.getMessage());
            String message = invalidDataException.getMessage();
            if (message != null && message.toLowerCase().contains("insufficient"))
                sendErrorResponse(httpExchange, 400, "INSUFFICIENT_FUNDS", "Customer balance is insufficient");
            else sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Invalid order data provided");
        } catch (DatabaseException exception) {
            System.err.println("Order creation failed: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An internal error occurred creating the order");
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred creating the order");
        }
    }

    /**
     * Gets the orders of the authenticated user.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void getOwnOrders(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection) throws IOException {
        ArrayList<OrderSummary> summaries;

        switch (session.role()) {
            case "customer":
                try {
                    OrderService orderService = new OrderService(connection);
                    ArrayList<Order> ordersByCustomerId = orderService.getOrdersByCustomerId(session.id());
                    summaries = populateOrderSummaries(ordersByCustomerId, connection, session.role());
                } catch (InvalidDataException invalidDataException) {
                    System.err.println("Error getting own customer orders: " + invalidDataException.getMessage());
                    sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Could not fetch orders");
                    return;
                } catch (DatabaseException databaseException) {
                    System.err.println("Error getting own customer orders: database error: " + databaseException.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred getting own customer orders");
                    return;
                } catch (Exception exception) {
                    System.err.println("Unexpected exception getting own customer orders: " + exception.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred getting own customer orders");
                    return;
                }
                break;

            case "rider":
                try {
                    OrderService orderService = new OrderService(connection);
                    ArrayList<Order> ordersByRider = orderService.getOrdersByRider(session.id());
                    Order currentOrder = orderService.getCurrentOrder(session.id());
                    if (currentOrder != null)
                        ordersByRider.add(currentOrder);
                    summaries = populateOrderSummaries(ordersByRider, connection, session.role());
                } catch (InvalidDataException invalidDataException) {
                    System.err.println("Error getting own rider orders: " + invalidDataException.getMessage());
                    sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Could not fetch orders");
                    return;
                } catch (DatabaseException databaseException) {
                    System.err.println("Error getting own rider orders: database error: " + databaseException.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred getting own rider orders");
                    return;
                } catch (Exception exception) {
                    System.err.println("Unexpected exception getting own rider orders: " + exception.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred getting own rider orders");
                    return;
                }
                break;

            case "restaurant":
                try {
                    OrderService orderService = new OrderService(connection);
                    ArrayList<Order> ordersByRestaurant = orderService.getOrdersByRestaurant(session.id());
                    summaries = populateOrderSummaries(ordersByRestaurant, connection, session.role());
                } catch (InvalidDataException invalidDataException) {
                    System.err.println("Error getting own restaurant orders: " + invalidDataException.getMessage());
                    sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Could not fetch orders");
                    return;
                } catch (DatabaseException databaseException) {
                    System.err.println("Error getting own restaurant orders: database error: " + databaseException.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred getting own restaurant orders");
                    return;
                } catch (Exception exception) {
                    System.err.println("Unexpected exception getting own restaurant orders: " + exception.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred getting own restaurant orders");
                    return;
                }
                break;

            default:
                System.out.println("Error getting own orders: invalid role: " + session.role());
                sendErrorResponse(httpExchange, 400, "INVALID_ROLE", "Invalid role for fetching orders");
                return;
        }

        sendJsonResponse(httpExchange, 200, new OrderListResponse(summaries));
    }

    /**
     * Gets the order details by ID.
     *
     * @param httpExchange  the HTTP exchange object
     * @param connection    the database connection
     * @param orderIdString the order ID
     * @throws IOException if an I/O error occurs
     */
    private void getOrderDetails(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, String orderIdString) throws IOException {
        try {
            int orderId = Integer.parseInt(orderIdString);
            OrderService orderService = new OrderService(connection);
            Order orderById = orderService.getOrderById(orderId);
            if (orderById == null) {
                sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Order not found");
                return;
            }

            OrderDetailResponse orderDetailResponse = getOrderDetailResponse(connection, orderById, session.role());

            sendJsonResponse(httpExchange, 200, orderDetailResponse);
        } catch (DatabaseException databaseException) {
            System.err.println("Error getting order details: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred getting order details");
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred getting order details");
        }
    }

    /**
     * Updates the order state of the specified order.
     *
     * @param httpExchange  the HTTP exchange object
     * @param session       the authenticated user session
     * @param connection    the database connection
     * @param orderIdString the order ID
     * @param body          the request body
     * @throws IOException if an I/O error occurs
     */
    private void updateOrderState(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, String orderIdString, JsonObject body) throws IOException {
        try {
            OrderStatusUpdateRequest orderStatusUpdateRequest = fromJson(body, OrderStatusUpdateRequest.class);
            String newStatus = orderStatusUpdateRequest.status();
            int orderCode = orderStatusUpdateRequest.orderCode();

            int orderId = Integer.parseInt(orderIdString);
            OrderService orderService = new OrderService(connection);
            orderService.changeOrderStatus(orderId, newStatus, session.role(), orderCode);
            sendJsonResponse(httpExchange, 200, new GenericResponse(true));
        } catch (InvalidOperationException invalidOperationException) {
            System.err.println("Error changing order status to order " + orderIdString + ": " + invalidOperationException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidOperationException.getMessage());
        } catch (DatabaseException databaseException) {
            System.err.println("Error changing order status to order " + orderIdString + ": database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred changing order status");
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred changing order status");
        }
    }

    /**
     * Deletes the order by ID.
     *
     * @param httpExchange  the HTTP exchange object
     * @param session       the authenticated user session
     * @param connection    the database connection
     * @param orderIdString the order ID
     * @throws IOException if an I/O error occurs
     */
    private void deleteOrder(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, String orderIdString) throws IOException {
        try {
            int orderId = Integer.parseInt(orderIdString);
            OrderService orderService = new OrderService(connection);
            Order order = orderService.getOrderById(orderId);
            if (order == null) {
                sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Order not found");
                return;
            }

            boolean allowPreparing;
            if ("restaurant".equals(session.role())) {
                if (order.restaurantId != session.id()) {
                    sendErrorResponse(httpExchange, 403, "FORBIDDEN", "You can only cancel your own restaurant orders");
                    return;
                }
                allowPreparing = true;
            } else if ("customer".equals(session.role())) {
                if (order.customerId != session.id()) {
                    sendErrorResponse(httpExchange, 403, "FORBIDDEN", "You can only cancel your own orders");
                    return;
                }
                allowPreparing = false;
            } else {
                sendErrorResponse(httpExchange, 403, "FORBIDDEN", "Only customer and restaurant can cancel orders");
                return;
            }

            orderService.cancelAndRemoveOrder(orderId, allowPreparing);
            sendJsonResponse(httpExchange, 200, new GenericResponse(true));
        } catch (InvalidDataException invalidDataException) {
            System.err.println("Error cancelling order " + orderIdString + ": " + invalidDataException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
        } catch (DatabaseException databaseException) {
            System.err.println("Error cancelling order " + orderIdString + ": database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred cancelling the order");
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred cancelling the order");
        }
    }

    /**
     * Populates the order summaries.
     *
     * @param ordersBy   the orders
     * @param connection the database connection
     * @return the order summaries
     * @throws DatabaseException    if database error occurs
     * @throws InvalidDataException if invalid data exception occurs
     */
    private ArrayList<OrderSummary> populateOrderSummaries(ArrayList<Order> ordersBy, Connection connection, String role) throws DatabaseException, InvalidDataException {
        ArrayList<OrderSummary> summaries = new ArrayList<>();
        OrderService orderService = new OrderService(connection);
        for (Order order : ordersBy) {
            RestaurantService restaurantService = new RestaurantService(connection);
            Restaurant restaurantById = restaurantService.getRestaurantById(order.restaurantId);

            CustomerService customerService = new CustomerService(connection);
            Customer customer = customerService.getCustomerDetails(order.customerId);

            OrderItemService orderItemService = new OrderItemService(connection);
            double orderTotal = orderItemService.calculateOrderTotal(order.id);

            double riderLatitude = 0;
            double riderLongitude = 0;
            String riderPhone = "";
            if (order.riderId > 0) {
                RiderService riderService = new RiderService(connection);
                Rider rider = riderService.getRiderById(order.riderId);
                if (rider == null)
                    throw new DatabaseException("Database error: rider associated to order not found");
                riderLatitude = rider.latitude;
                riderLongitude = rider.longitude;
                riderPhone = rider.phone;
            }

            int orderCode = orderService.getOrderCodeForRole(order, role);
            summaries.add(new OrderSummary(order.id, order.status, order.orderDate.toString(), restaurantById.name, orderTotal, order.riderId, customer.phone, riderPhone, restaurantById.phone, restaurantById.zoneName, restaurantById.latitude, restaurantById.longitude, customer.latitude, customer.longitude, riderLatitude, riderLongitude, orderCode));
        }
        return summaries;
    }
}