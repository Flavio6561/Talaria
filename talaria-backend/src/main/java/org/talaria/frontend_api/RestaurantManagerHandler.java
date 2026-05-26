package main.java.org.talaria.frontend_api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.Restaurant;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.frontend_api.authentication.SessionManager;
import main.java.org.talaria.services.ProductService;
import main.java.org.talaria.services.RestaurantService;
import main.java.org.talaria.ttcp.messages.GenericResponse;
import main.java.org.talaria.ttcp.messages.restaurant.RestaurantManageItemRequest;
import main.java.org.talaria.ttcp.messages.restaurant.RestaurantManageItemResponse;
import main.java.org.talaria.ttcp.messages.restaurant.RestaurantOpeningTimeRequest;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Time;

import static main.java.org.talaria.frontend_api.WebApiServer.*;
import static main.java.org.talaria.frontend_api.authentication.SessionManager.authenticate;

class RestaurantManagerHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        if (handlePreflight(httpExchange))
            return;

        SessionManager.UserSession session = authenticate(httpExchange);
        if (session == null) {
            sendErrorResponse(httpExchange, 498, "UNAUTHORIZED", "Token missing or expired");
            return;
        }

        if (!session.role().equals("restaurant")) {
            sendErrorResponse(httpExchange, 403, "FORBIDDEN", "Only a restaurant can manage itself");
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

        if ("POST".equalsIgnoreCase(method) && segments.length == 5 && "items".equals(segments[4])) { // POST /api/restaurant/manage/items/
            createMenuItem(httpExchange, session, connection);
        } else if ("PUT".equalsIgnoreCase(method) && segments.length == 6 && "items".equals(segments[4])) { // PUT /api/restaurant/manage/items/:id
            updateMenuItem(httpExchange, session, connection, segments[5]);
        } else if ("PUT".equalsIgnoreCase(method) && segments.length == 5 && "opening-time".equals(segments[4])) { // PUT /api/restaurant/manage/opening-time
            updateOpeningTime(httpExchange, session, connection);
        } else if ("DELETE".equalsIgnoreCase(method) && segments.length == 6 && "items".equals(segments[4])) { // DELETE /api/restaurant/manage/items/:id
            deleteMenuItem(httpExchange, session, connection, segments[5]);
        } else {
            sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Endpoint not found");
        }
    }

    /**
     * Creates a new menu item.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void createMenuItem(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection) throws IOException {
        try {
            RestaurantManageItemRequest restaurantManageItemRequest = parseBody(httpExchange, RestaurantManageItemRequest.class);

            ProductService productService = new ProductService(connection);
            if (!productService.createProduct(session.id(), restaurantManageItemRequest.name(), restaurantManageItemRequest.price(), restaurantManageItemRequest.timer()))
                throw new DatabaseException("Unexpected error: menu item creation failed");

            sendJsonResponse(httpExchange, 200, new RestaurantManageItemResponse(true, null, restaurantManageItemRequest.name(), restaurantManageItemRequest.price(), restaurantManageItemRequest.timer()));
        } catch (InvalidDataException invalidDataException) {
            System.err.println("Creating menu item failed: " + invalidDataException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
        } catch (DatabaseException databaseException) {
            System.err.println("Creating menu item failed: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred creating menu item");
        } catch (Exception exception) {
            System.err.println("Unexpected exception creating menu item: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred creating menu item");
        }
    }

    /**
     * Updates an existing menu item.
     *
     * @param httpExchange    the HTTP exchange object
     * @param session         the authenticated user session
     * @param connection      the database connection
     * @param productIdString the product ID
     * @throws IOException if an I/O error occurs
     */
    private void updateMenuItem(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, String productIdString) throws IOException {
        try {
            RestaurantManageItemRequest restaurantManageItemRequest = parseBody(httpExchange, RestaurantManageItemRequest.class);

            int productId = Integer.parseInt(productIdString);
            ProductService productService = new ProductService(connection);
            if (!productService.updateProduct(session.id(), productId, restaurantManageItemRequest.name(), restaurantManageItemRequest.price(), restaurantManageItemRequest.timer()))
                throw new DatabaseException("Unexpected error: menu item update failed");

            sendJsonResponse(httpExchange, 200, new RestaurantManageItemResponse(true, productId, restaurantManageItemRequest.name(), restaurantManageItemRequest.price(), restaurantManageItemRequest.timer()));
        } catch (NumberFormatException numberFormatException) {
            System.err.println("Updating menu item failed: invalid product ID: " + productIdString);
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Invalid product ID");
        } catch (InvalidDataException invalidDataException) {
            System.err.println("Updating menu item failed: " + invalidDataException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
        } catch (DatabaseException databaseException) {
            System.err.println("Updating menu item failed: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred updating menu item");
        } catch (Exception exception) {
            System.err.println("Unexpected exception updating menu item: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred updating menu item");
        }
    }

    /**
     * Deletes an existing menu item.
     *
     * @param httpExchange    the HTTP exchange object
     * @param session         the authenticated user session
     * @param connection      the database connection
     * @param productIdString the product ID
     * @throws IOException if an I/O error occurs
     */
    private void deleteMenuItem(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, String productIdString) throws IOException {
        try {
            int productId = Integer.parseInt(productIdString);
            ProductService productService = new ProductService(connection);
            if (!productService.removeProductByRestaurant(session.id(), productId))
                throw new DatabaseException("Unexpected error: menu item deletion failed");

            sendJsonResponse(httpExchange, 200, new RestaurantManageItemResponse(true, productId, null, null, null));
        } catch (NumberFormatException numberFormatException) {
            System.err.println("Deleting menu item failed: invalid product ID: " + productIdString);
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Invalid product ID");
        } catch (InvalidDataException invalidDataException) {
            System.err.println("Deleting menu item failed: " + invalidDataException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
        } catch (DatabaseException databaseException) {
            System.err.println("Deleting menu item failed: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred deleting menu item | Mind that you can't delete a menu item if it's or has been in use by an order");
        } catch (Exception exception) {
            System.err.println("Unexpected exception deleting menu item: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred deleting menu item");
        }
    }

    /**
     * Updates the opening and closing hours.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void updateOpeningTime(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection) throws IOException {
        try {
            RestaurantOpeningTimeRequest restaurantOpeningTimeRequest = parseBody(httpExchange, RestaurantOpeningTimeRequest.class);

            RestaurantService restaurantService = new RestaurantService(connection);
            Restaurant restaurant = restaurantService.getRestaurantById(session.id());

            restaurant.openingTime = Time.valueOf(restaurantOpeningTimeRequest.openingTime());
            restaurant.closingTime = Time.valueOf(restaurantOpeningTimeRequest.closingTime());

            if (restaurantService.updateRestaurant(restaurant))
                sendJsonResponse(httpExchange, 200, new GenericResponse(true));
            else
                throw new DatabaseException("Unexpected error: opening time update failed");

        } catch (IllegalArgumentException illegalArgumentException) {
            System.err.println("Updating opening / closing hours failed: wrong time formatting: " + illegalArgumentException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Updating opening / closing hours failed: wrong time formatting");
        } catch (DatabaseException databaseException) {
            System.err.println("Updating opening / closing hours failed: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred updating opening / closing hours");
        } catch (Exception exception) {
            System.err.println("Unexpected exception updating opening / closing hours: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred updating opening / closing hours");
        }
    }
}