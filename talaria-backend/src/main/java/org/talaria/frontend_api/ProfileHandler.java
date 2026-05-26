package main.java.org.talaria.frontend_api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.Customer;
import main.java.org.talaria.entities.Restaurant;
import main.java.org.talaria.entities.Rider;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.frontend_api.authentication.SessionManager;
import main.java.org.talaria.services.CustomerService;
import main.java.org.talaria.services.RestaurantService;
import main.java.org.talaria.services.RiderService;
import main.java.org.talaria.ttcp.messages.profile.ProfileResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

import static main.java.org.talaria.frontend_api.WebApiServer.*;
import static main.java.org.talaria.frontend_api.authentication.SessionManager.authenticate;
import static main.java.org.talaria.services.order.OrderService.MAX_CUSTOMER_TO_RESTAURANT_DISTANCE_METERS;
import static main.java.org.talaria.services.order.OrderService.MAX_RIDER_TO_RESTAURANT_DISTANCE_METERS;

class ProfileHandler implements HttpHandler {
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
                handleRequest(httpExchange, session, connection);
            else
                sendErrorResponse(httpExchange, 405, "METHOD_NOT_ALLOWED", "Profile handler: method not allowed");
        } catch (SQLException sqlException) {
            System.err.println("Error connecting to database: " + sqlException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "Database connection error");
        }
    }

    /**
     * Handles the profile request.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @throws IOException if an I/O error occurs
     */
    private void handleRequest(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection) throws IOException { // GET /api/profile
        try {
            String name;
            String zoneName;
            double balance;
            String address = null;
            String vatNumber = null;
            String openingTime = null;
            String closingTime = null;
            double latitude;
            double longitude;
            int radiusMeters;

            switch (session.role()) {
                case "customer":
                    CustomerService customerService = new CustomerService(connection);
                    Customer customer = customerService.getCustomerDetails(session.id());

                    name = customer.firstName;
                    zoneName = customer.zoneName;
                    balance = customer.balance;
                    address = customer.address;
                    latitude = customer.latitude;
                    longitude = customer.longitude;
                    radiusMeters = MAX_CUSTOMER_TO_RESTAURANT_DISTANCE_METERS;

                    break;

                case "rider":
                    RiderService riderService = new RiderService(connection);
                    Rider rider = riderService.getRiderById(session.id());

                    name = rider.firstName;
                    balance = rider.balance;
                    zoneName = rider.zoneName;
                    latitude = rider.latitude;
                    longitude = rider.longitude;
                    radiusMeters = MAX_RIDER_TO_RESTAURANT_DISTANCE_METERS;
                    break;

                case "restaurant":
                    RestaurantService restaurantService = new RestaurantService(connection);
                    Restaurant restaurant = restaurantService.getRestaurantById(session.id());

                    name = restaurant.name;
                    zoneName = restaurant.zoneName;
                    address = restaurant.address;
                    vatNumber = restaurant.vatNumber;
                    balance = restaurant.balance;
                    openingTime = restaurant.openingTime.toString();
                    closingTime = restaurant.closingTime.toString();
                    latitude = restaurant.latitude;
                    longitude = restaurant.longitude;
                    radiusMeters = MAX_CUSTOMER_TO_RESTAURANT_DISTANCE_METERS;
                    break;

                default:
                    sendErrorResponse(httpExchange, 400, "INVALID_ROLE", "Invalid session role");
                    return;
            }

            ProfileResponse profile = new ProfileResponse(session.id(), session.username(), session.role(), name, zoneName, balance, address, vatNumber, openingTime, closingTime, latitude, longitude, radiusMeters);

            sendJsonResponse(httpExchange, 200, profile);

        } catch (InvalidDataException invalidDataException) {
            System.err.println("Error fetching profile: " + invalidDataException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
        } catch (DatabaseException databaseException) {
            System.err.println("Error fetching profile: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred fetching profile");
        } catch (Exception exception) {
            System.err.println("Unexpected exception fetching profile: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred fetching profile");
        }
    }
}