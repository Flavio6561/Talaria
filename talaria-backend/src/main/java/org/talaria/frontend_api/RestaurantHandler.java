package main.java.org.talaria.frontend_api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.Customer;
import main.java.org.talaria.entities.Product;
import main.java.org.talaria.entities.Restaurant;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.frontend_api.authentication.SessionManager;
import main.java.org.talaria.services.CustomerService;
import main.java.org.talaria.services.ProductService;
import main.java.org.talaria.services.RestaurantService;
import main.java.org.talaria.services.zone.ZoneService;
import main.java.org.talaria.ttcp.messages.restaurant.MenuProductSummary;
import main.java.org.talaria.ttcp.messages.restaurant.MenuResponse;
import main.java.org.talaria.ttcp.messages.restaurant.RestaurantListResponse;
import main.java.org.talaria.ttcp.messages.restaurant.RestaurantSummary;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;

import static main.java.org.talaria.frontend_api.WebApiServer.*;
import static main.java.org.talaria.frontend_api.authentication.SessionManager.authenticate;
import static main.java.org.talaria.services.order.OrderService.MAX_CUSTOMER_TO_RESTAURANT_DISTANCE_METERS;

class RestaurantHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        if (handlePreflight(httpExchange))
            return;

        SessionManager.UserSession session = authenticate(httpExchange);
        if (session == null) {
            sendErrorResponse(httpExchange, 498, "UNAUTHORIZED", "Token missing or expired");
            return;
        }

        try {
            Connection connection = DatabaseManager.connectToExistingDatabase();
            if ("GET".equalsIgnoreCase(httpExchange.getRequestMethod()))
                handleRequest(httpExchange, connection, session);
            else
                sendErrorResponse(httpExchange, 405, "METHOD_NOT_ALLOWED", "Restaurant handler: method not allowed");
        } catch (SQLException sqlException) {
            System.err.println("Error connecting to database: " + sqlException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "Database connection error");
        }
    }

    /**
     * Handles the request based on the path.
     *
     * @param httpExchange the HTTP exchange object
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void handleRequest(HttpExchange httpExchange, Connection connection, SessionManager.UserSession session) throws IOException {
        String path = httpExchange.getRequestURI().getPath();
        String[] parts = path.split("/");

        if (parts.length == 3) { // GET /api/restaurants?zone=<name>
            listRestaurantsByZone(httpExchange, connection, session);
            return;
        }

        if (parts.length == 5 && "menu".equals(parts[4])) { // GET /api/restaurants/:restaurantId/menu
            getRestaurantMenu(httpExchange, connection, parts[3]);
            return;
        }

        sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Endpoint not found");
    }

    /**
     * Lists all restaurants in a specific zone.
     *
     * @param httpExchange the HTTP exchange object
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void listRestaurantsByZone(HttpExchange httpExchange, Connection connection, SessionManager.UserSession session) throws IOException {
        if (!"customer".equals(session.role())) {
            sendErrorResponse(httpExchange, 403, "FORBIDDEN", "Only customers can list restaurants by zone");
            return;
        }

        String query = httpExchange.getRequestURI().getQuery();
        String zoneName = query != null ? query.replace("zone=", "") : "";
        ArrayList<RestaurantSummary> restaurantsInZone = new ArrayList<>();

        try {
            Customer customer = new CustomerService(connection).getCustomerDetails(session.id());
            RestaurantService restaurantService = new RestaurantService(connection);

            for (Restaurant restaurant : restaurantService.getAllRestaurants()) {
                if (restaurant.zoneName.equals(zoneName)) {
                    double customerToRestaurantDistance = ZoneService.calculateDistance(customer.latitude, customer.longitude, restaurant.latitude, restaurant.longitude);
                    if (customerToRestaurantDistance > MAX_CUSTOMER_TO_RESTAURANT_DISTANCE_METERS)
                        continue;

                    restaurantsInZone.add(new RestaurantSummary(restaurant.id, restaurant.name, restaurant.address, restaurant.phone, restaurant.zoneName, restaurant.isOpen(), restaurant.openingTime.toString(), restaurant.closingTime.toString(), restaurant.latitude, restaurant.longitude));
                }
            }

        } catch (DatabaseException | InvalidDataException exception) {
            System.err.println("Error getting available restaurants: database error: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred getting available restaurants");
            return;
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred getting available restaurants");
            return;
        }

        sendJsonResponse(httpExchange, 200, new RestaurantListResponse(restaurantsInZone));
    }

    /**
     * Gets the menu of a restaurant.
     *
     * @param httpExchange        the HTTP exchange object
     * @param connection          the database connection
     * @param restaurantIdSegment the restaurant ID
     * @throws IOException if an I/O error occurs
     */
    private void getRestaurantMenu(HttpExchange httpExchange, Connection connection, String restaurantIdSegment) throws IOException {
        ArrayList<MenuProductSummary> menus = new ArrayList<>();

        try {
            int restaurantId = Integer.parseInt(restaurantIdSegment);
            ProductService productService = new ProductService(connection);
            for (Product product : productService.getProductsByRestaurant(restaurantId))
                menus.add(new MenuProductSummary(product.id, product.name, product.price, product.timer));
        } catch (NumberFormatException numberFormatException) {
            System.err.println("Error getting restaurant items: " + numberFormatException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Invalid restaurant ID");
            return;
        } catch (DatabaseException databaseException) {
            System.err.println("Error getting restaurant items: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred getting restaurant items");
            return;
        } catch (Exception exception) {
            System.err.println("Unexpected exception getting restaurant items: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred getting restaurant items");
            return;
        }

        sendJsonResponse(httpExchange, 200, new MenuResponse(menus));
    }
}