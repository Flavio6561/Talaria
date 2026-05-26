package main.java.org.talaria.frontend_api;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.database.crud.RiderCRUD;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.frontend_api.authentication.LoginHandler;
import main.java.org.talaria.frontend_api.authentication.RegisterHandler;
import main.java.org.talaria.services.order.MulticastServer;
import main.java.org.talaria.services.zone.ZoneServer;
import main.java.org.talaria.ttcp.Message;
import main.java.org.talaria.ttcp.MessageEnvelope;
import main.java.org.talaria.ttcp.messages.ErrorResponse;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.Executors;

/**
 * The main class for the HTTPS REST API server.
 *
 * @author Flavio
 */
public class WebApiServer {
    private static final Gson gson = new Gson();

    static void main() {
        start();
    }

    /**
     * Start the HTTPS REST API server.
     */
    private static void start() {
        int port = 60690;
        try {
            ZoneServer.startZoneServers();
            Connection connection = DatabaseManager.connectToExistingDatabase();
            new RiderCRUD(connection).clearAllOrdersApplications();
            MulticastServer.publishOrders(connection);

            char[] password = "TalariairalaT".toCharArray();
            KeyStore keyStore = KeyStore.getInstance("JKS");
            keyStore.load(new FileInputStream("src/main/resources/https/keystore.jks"), password);

            KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance("SunX509");
            keyManagerFactory.init(keyStore, password);
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(keyManagerFactory.getKeyManagers(), null, null);

            HttpsServer server = HttpsServer.create(new InetSocketAddress(port), 0);
            server.setHttpsConfigurator(new HttpsConfigurator(sslContext));

            server.createContext("/api/login", new LoginHandler());
            server.createContext("/api/register", new RegisterHandler());
            server.createContext("/api/zones", new ZoneHandler());
            server.createContext("/api/restaurants", new RestaurantHandler());
            server.createContext("/api/orders", new OrderHandler());
            server.createContext("/api/profile", new ProfileHandler());
            server.createContext("/api/rider", new RiderHandler());
            server.createContext("/api/customer", new CustomerHandler());
            server.createContext("/api/restaurant/manage", new RestaurantManagerHandler());

            server.setExecutor(Executors.newCachedThreadPool());
            server.start();
            System.out.println("HTTPS REST API server started on port " + port);
        } catch (IOException | GeneralSecurityException exception) {
            System.err.println("Error starting HTTPS REST API server: " + exception.getMessage());
            System.exit(1);
        } catch (SQLException | DatabaseException exception) {
            System.err.println("Error clearing or assigning all pending applications on start: " + exception.getMessage());
            System.exit(1);
        }
    }

    /**
     * Add headers to the response.
     *
     * @param exchange the exchange
     */
    private static void addHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    /**
     * Send a JSON response with the given status code and message.
     *
     * @param exchange   the exchange
     * @param statusCode the status code
     * @param message    the message
     * @throws IOException if an I/O error occurs
     */
    public static void sendJsonResponse(HttpExchange exchange, int statusCode, Message message) throws IOException {
        addHeaders(exchange);
        exchange.getResponseHeaders().add("Content-Type", "application/json");

        MessageEnvelope messageEnvelope = new MessageEnvelope(message);
        String jsonResponse = gson.toJson(messageEnvelope);
        byte[] responseBytes = jsonResponse.getBytes(StandardCharsets.UTF_8);

        exchange.sendResponseHeaders(statusCode, responseBytes.length);
        OutputStream outputStream = exchange.getResponseBody();
        outputStream.write(responseBytes);
        outputStream.close();
    }

    /**
     * Send a raw JSON response with the given status code and message envelope.
     *
     * @param exchange        the exchange
     * @param messageEnvelope the message envelope
     * @throws IOException if an I/O error occurs
     */
    static void sendRawMessageJsonSuccessfulResponse(HttpExchange exchange, MessageEnvelope messageEnvelope) throws IOException {
        addHeaders(exchange);
        exchange.getResponseHeaders().add("Content-Type", "application/json");

        String jsonResponse = gson.toJson(messageEnvelope);
        byte[] responseBytes = jsonResponse.getBytes(StandardCharsets.UTF_8);

        exchange.sendResponseHeaders(200, responseBytes.length);
        OutputStream outputStream = exchange.getResponseBody();
        outputStream.write(responseBytes);
        outputStream.close();
    }

    /**
     * Handle preflight requests.
     *
     * @param httpExchange the exchange
     * @return true if the request was handled, false otherwise
     * @throws IOException if an I/O error occurs
     */
    public static boolean handlePreflight(HttpExchange httpExchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(httpExchange.getRequestMethod())) {
            addHeaders(httpExchange);
            httpExchange.sendResponseHeaders(204, -1);
            return true;
        }
        return false;
    }

    /**
     * Parse the request body as a JSON object.
     *
     * @param httpExchange the exchange
     * @return the parsed JSON object
     */
    public static JsonObject parseBody(HttpExchange httpExchange) {
        return JsonParser.parseReader(new InputStreamReader(httpExchange.getRequestBody())).getAsJsonObject();
    }

    /**
     * Parse the request body as a JSON object.
     *
     * @param httpExchange the exchange
     * @param classOfT     the class of the object to parse
     * @param <T>          the type of the object to parse
     * @return the parsed JSON object
     */
    public static <T> T parseBody(HttpExchange httpExchange, Class<T> classOfT) {
        return gson.fromJson(new InputStreamReader(httpExchange.getRequestBody()), classOfT);
    }

    /**
     * Convert a JSON object to an object of the given class.
     *
     * @param jsonObject the JSON object to convert
     * @param classOfT   the class of the object to convert to
     * @param <T>        the type of the object to convert to
     * @return the converted object
     */
    public static <T> T fromJson(JsonObject jsonObject, Class<T> classOfT) {
        return gson.fromJson(jsonObject, classOfT);
    }

    /**
     * Helper method to format errors according to api.js
     */
    public static void sendErrorResponse(HttpExchange httpExchange, int statusCode, String code, String message) throws IOException {
        sendJsonResponse(httpExchange, statusCode, new ErrorResponse(code, message));
    }
}