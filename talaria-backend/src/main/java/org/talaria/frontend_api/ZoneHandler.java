package main.java.org.talaria.frontend_api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import main.java.org.talaria.services.zone.ZoneClient;
import main.java.org.talaria.ttcp.MessageEnvelope;

import java.io.IOException;

import static main.java.org.talaria.frontend_api.WebApiServer.*;

class ZoneHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        if (handlePreflight(httpExchange))
            return;

        if ("GET".equalsIgnoreCase(httpExchange.getRequestMethod()))
            handleRequest(httpExchange);
        else
            sendErrorResponse(httpExchange, 405, "METHOD_NOT_ALLOWED", "Zone fetch: method not allowed");
    }

    /**
     * Handles the request based on the path.
     *
     * @param httpExchange the HTTP exchange object
     * @throws IOException if an I/O error occurs
     */
    private void handleRequest(HttpExchange httpExchange) throws IOException { // GET /api/zones
        try {
            MessageEnvelope zonesEnveloped = new ZoneClient().getZonesEnveloped(); // Get via TCP connection
            sendRawMessageJsonSuccessfulResponse(httpExchange, zonesEnveloped);
        } catch (Exception exception) {
            System.err.println("Unexpected exception: " + exception.getMessage());
            sendErrorResponse(httpExchange, 500, "INTERNAL_ERROR", "An unexpected error occurred getting zones");
        }
    }
}