package main.java.org.talaria.frontend_api.authentication;

import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.Customer;
import main.java.org.talaria.entities.Restaurant;
import main.java.org.talaria.entities.Rider;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.LoginFailedException;
import main.java.org.talaria.services.CustomerService;
import main.java.org.talaria.services.RestaurantService;
import main.java.org.talaria.services.RiderService;
import main.java.org.talaria.services.order.MulticastClient;
import main.java.org.talaria.ttcp.messages.auth.LoginRequest;
import main.java.org.talaria.ttcp.messages.auth.LoginResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

import static main.java.org.talaria.frontend_api.WebApiServer.*;

/**
 * Handler for login requests.
 *
 * @author Flavio
 */
public class LoginHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        if (handlePreflight(httpExchange))
            return;

        try {
            Connection connection = DatabaseManager.connectToExistingDatabase();
            if ("POST".equalsIgnoreCase(httpExchange.getRequestMethod()))
                handleRequest(httpExchange, connection);
            else
                sendErrorResponse(httpExchange, 405, "METHOD_NOT_ALLOWED", "Login: method not allowed");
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
    @SuppressWarnings("resource")
    private void handleRequest(HttpExchange httpExchange, Connection connection) throws IOException { // POST /api/login
        String username;
        String password;
        String role;
        try {
            LoginRequest body = parseBody(httpExchange, LoginRequest.class);
            username = body.username();
            password = body.password();
            role = body.role();
        } catch (JsonParseException jsonParseException) {
            System.err.println("Invalid login request JSON: " + jsonParseException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_JSON", "Invalid login request");
            return;
        }

        LoginResponse response;

        try {
            switch (role) {
                case "customer":
                    CustomerService customerService = new CustomerService(connection);
                    Customer customer = customerService.performLogin(username, password);
                    String customerToken = SessionManager.createSession(username, role, customer.id);

                    response = new LoginResponse(username, role, customerToken, customer.id, customer.zoneName, customer.balance);
                    break;

                case "rider":
                    RiderService riderService = new RiderService(connection);
                    Rider rider = riderService.performLogin(username, password);
                    String riderToken = SessionManager.createSession(username, role, rider.id);
                    MulticastClient.startOrGetRiderChatClient(rider);

                    response = new LoginResponse(username, role, riderToken, rider.id, rider.zoneName, rider.balance);
                    break;

                case "restaurant":
                    RestaurantService restaurantService = new RestaurantService(connection);
                    Restaurant restaurant = restaurantService.performLogin(username, password);
                    String restaurantToken = SessionManager.createSession(username, role, restaurant.id);

                    response = new LoginResponse(username, role, restaurantToken, restaurant.vatNumber, restaurant.zoneName, restaurant.balance);
                    break;

                default:
                    System.out.println("Login attempt: " + username + " but as invalid role: " + role);
                    sendErrorResponse(httpExchange, 400, "INVALID_ROLE", "Invalid role (" + role + ") specified");
                    return;
            }

            sendJsonResponse(httpExchange, 200, response);

        } catch (LoginFailedException.UsernameNotFoundException usernameNotFoundException) {
            System.err.println(role + " '" + username + "' login failed: " + usernameNotFoundException.getMessage());
            sendErrorResponse(httpExchange, 401, "INVALID_CREDENTIALS", "Username does not exist");
        } catch (LoginFailedException.VatNumberNotFoundException vatNumberNotFoundException) {
            System.err.println(role + " '" + username + "' login failed: " + vatNumberNotFoundException.getMessage());
            sendErrorResponse(httpExchange, 401, "INVALID_CREDENTIALS", "VAT number does not exist");
        } catch (LoginFailedException.IncorrectPasswordException incorrectPasswordException) {
            System.err.println(role + " '" + username + "' login failed: " + incorrectPasswordException.getMessage());
            sendErrorResponse(httpExchange, 401, "INVALID_CREDENTIALS", "Wrong password");
        } catch (DatabaseException | SQLException databaseException) {
            System.err.println(role + " '" + username + "' login failed: database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred during login");
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred during login");
        }
    }
}