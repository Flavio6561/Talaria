package main.java.org.talaria.frontend_api.authentication;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.services.CustomerService;
import main.java.org.talaria.services.RestaurantService;
import main.java.org.talaria.services.RiderService;
import main.java.org.talaria.ttcp.messages.auth.CustomerRegisterRequest;
import main.java.org.talaria.ttcp.messages.auth.RegisterResponse;
import main.java.org.talaria.ttcp.messages.auth.RestaurantRegisterRequest;
import main.java.org.talaria.ttcp.messages.auth.RiderRegisterRequest;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Time;

import static main.java.org.talaria.frontend_api.WebApiServer.*;

/**
 * Handler for register requests.
 *
 * @author Flavio
 */
public class RegisterHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        if (handlePreflight(httpExchange))
            return;

        try {
            Connection connection = DatabaseManager.connectToExistingDatabase();
            if ("POST".equalsIgnoreCase(httpExchange.getRequestMethod()))
                handleRequest(httpExchange, connection);
            else
                sendErrorResponse(httpExchange, 405, "METHOD_NOT_ALLOWED", "Register: method not allowed");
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
    private void handleRequest(HttpExchange httpExchange, Connection connection) throws IOException { // POST /api/register
        JsonObject bodyJson = parseBody(httpExchange);
        String role = bodyJson.get("role").getAsString();

        switch (role) {
            case "customer":
                try {
                    CustomerRegisterRequest customerRegisterRequest = fromJson(bodyJson, CustomerRegisterRequest.class);

                    if (customerRegisterRequest.latitude() == 0 || customerRegisterRequest.longitude() == 0)
                        throw new InvalidDataException("Latitude and longitude must be specified: probable invalid address: " + customerRegisterRequest.address());

                    CustomerService customerService = new CustomerService(connection);
                    customerService.registerNewCustomer(customerRegisterRequest.username(), customerRegisterRequest.password(), customerRegisterRequest.firstName(), customerRegisterRequest.lastName(), customerRegisterRequest.phone(), customerRegisterRequest.zoneName(), customerRegisterRequest.address(), customerRegisterRequest.latitude(), customerRegisterRequest.longitude());
                } catch (InvalidDataException invalidDataException) {
                    System.err.println("Customer register failed: " + invalidDataException.getMessage());
                    sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
                    return;
                } catch (DatabaseException databaseException) {
                    System.err.println("Customer register failed: database error: " + databaseException.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred registering customer");
                    return;
                } catch (Exception exception) {
                    System.err.println("Unexpected exception: " + exception.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred registering customer");
                    return;
                }
                break;

            case "rider":
                try {
                    RiderRegisterRequest riderRegisterRequest = fromJson(bodyJson, RiderRegisterRequest.class);

                    RiderService riderService = new RiderService(connection);
                    riderService.registerRider(riderRegisterRequest.username(), riderRegisterRequest.password(), riderRegisterRequest.firstName(), riderRegisterRequest.lastName(), riderRegisterRequest.phone(), riderRegisterRequest.zoneName());
                } catch (InvalidDataException invalidDataException) {
                    System.err.println("Rider register failed: " + invalidDataException.getMessage());
                    sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
                    return;
                } catch (DatabaseException databaseException) {
                    System.err.println("Rider register failed: database error: " + databaseException.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred registering rider");
                    return;
                } catch (Exception exception) {
                    System.err.println("Unexpected exception: " + exception.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred registering rider");
                    return;
                }
                break;

            case "restaurant":
                try {
                    RestaurantRegisterRequest restaurantRegisterRequest = fromJson(bodyJson, RestaurantRegisterRequest.class);

                    if (restaurantRegisterRequest.latitude() == 0 || restaurantRegisterRequest.longitude() == 0)
                        throw new InvalidDataException("Latitude and longitude must be specified: probable invalid address: " + restaurantRegisterRequest.address());

                    RestaurantService restaurantService = new RestaurantService(connection);
                    restaurantService.registerRestaurant(restaurantRegisterRequest.vatNumber(), restaurantRegisterRequest.name(), restaurantRegisterRequest.password(), restaurantRegisterRequest.phone(), restaurantRegisterRequest.zoneName(), restaurantRegisterRequest.address(), restaurantRegisterRequest.latitude(), restaurantRegisterRequest.longitude(), Time.valueOf(restaurantRegisterRequest.openingTime()), Time.valueOf(restaurantRegisterRequest.closingTime()));
                } catch (InvalidDataException invalidDataException) {
                    System.err.println("Restaurant register failed: " + invalidDataException.getMessage());
                    sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidDataException.getMessage());
                    return;
                } catch (DatabaseException databaseException) {
                    System.err.println("Restaurant register failed: database error: " + databaseException.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred registering restaurant");
                    return;
                } catch (Exception exception) {
                    System.err.println("Unexpected exception: " + exception.getMessage());
                    sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred registering restaurant");
                    return;
                }
                break;

            default:
                System.out.println("Register attempt but as invalid role: " + role);
                sendErrorResponse(httpExchange, 400, "INVALID_ROLE", "Invalid role (" + role + ") specified");
                return;
        }

        sendJsonResponse(httpExchange, 200, new RegisterResponse(true));
    }
}