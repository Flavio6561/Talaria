package main.java.org.talaria.frontend_api;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.InvalidDataException;
import main.java.org.talaria.exceptions.InvalidOperationException;
import main.java.org.talaria.frontend_api.authentication.SessionManager;
import main.java.org.talaria.services.CustomerService;
import main.java.org.talaria.ttcp.messages.GenericResponse;
import main.java.org.talaria.ttcp.messages.customer.CustomerBalanceRequest;
import main.java.org.talaria.ttcp.messages.customer.CustomerPositionRequest;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

import static main.java.org.talaria.frontend_api.WebApiServer.*;
import static main.java.org.talaria.frontend_api.authentication.SessionManager.authenticate;

class CustomerHandler implements HttpHandler {
    /**
     * Handles the balance update request.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @param body         the request body
     * @throws IOException if an I/O error occurs
     */
    private static void balance(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, JsonObject body) throws IOException { // POST /api/customer/balance
        try {
            CustomerBalanceRequest customerBalanceRequest = fromJson(body, CustomerBalanceRequest.class);
            double amount = customerBalanceRequest.amount();

            CustomerService customerService = new CustomerService(connection);
            if (customerService.addToBalance(session.id(), amount))
                sendJsonResponse(httpExchange, 200, new GenericResponse(true));
            else
                throw new InvalidDataException("Unexpected error: balance update failed");

        } catch (InvalidDataException | JsonParseException invalidDataException) {
            System.err.println("Error updating balance to user " + session.username() + ": " + invalidDataException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Invalid balance amount provided");
        } catch (DatabaseException databaseException) {
            System.err.println("Error updating balance to user " + session.username() + ": database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred updating balance");
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred updating balance");
        }
    }

    /**
     * Handles the position update request.
     *
     * @param httpExchange the HTTP exchange object
     * @param session      the authenticated user session
     * @param connection   the database connection
     * @param body         the request body
     * @throws IOException if an I/O error occurs
     */
    private static void position(HttpExchange httpExchange, SessionManager.UserSession session, Connection connection, JsonObject body) throws IOException { // POST /api/customer/position
        try {
            CustomerPositionRequest customerPositionRequest = fromJson(body, CustomerPositionRequest.class);
            CustomerService customerService = new CustomerService(connection);

            if (customerService.updatePosition(session.id(), customerPositionRequest.zoneName(), customerPositionRequest.address(), customerPositionRequest.latitude(), customerPositionRequest.longitude()))
                sendJsonResponse(httpExchange, 200, new GenericResponse(true));
            else
                throw new InvalidDataException("Unexpected error: position update failed");

        } catch (JsonParseException jsonParseException) {
            System.err.println("Error updating position to user " + session.username() + ": " + jsonParseException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", "Invalid position data provided");
        } catch (InvalidOperationException invalidOperationException) {
            System.err.println("Error updating position to user " + session.username() + ": " + invalidOperationException.getMessage());
            sendErrorResponse(httpExchange, 400, "INVALID_DATA", invalidOperationException.getMessage());
        } catch (DatabaseException databaseException) {
            System.err.println("Error updating position to user " + session.username() + ": database error: " + databaseException.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "A database error occurred updating position");
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred updating position");
        }
    }

    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        if (handlePreflight(httpExchange))
            return;

        SessionManager.UserSession session = authenticate(httpExchange);
        if (session == null) {
            sendErrorResponse(httpExchange, 498, "UNAUTHORIZED", "Token missing or expired");
            return;
        }

        if (!session.role().equals("customer")) {
            sendErrorResponse(httpExchange, 403, "FORBIDDEN", "Only customers can manage balance");
            return;
        }

        try {
            Connection connection = DatabaseManager.connectToExistingDatabase();
            if ("POST".equalsIgnoreCase(httpExchange.getRequestMethod()))
                handleRequest(httpExchange, session, connection);
            else
                sendErrorResponse(httpExchange, 405, "METHOD_NOT_ALLOWED", "Customer balance handler: method not allowed");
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
        JsonObject body = parseBody(httpExchange);
        String path = httpExchange.getRequestURI().getPath();
        String[] segments = path.split("/");
        if (segments.length != 4) {
            sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Endpoint not found");
            return;
        }

        switch (segments[3]) {
            case "balance":
                balance(httpExchange, session, connection, body);
                break;
            case "position":
                position(httpExchange, session, connection, body);
                break;
            default:
                sendErrorResponse(httpExchange, 404, "NOT_FOUND", "Endpoint not found");
        }
    }
}