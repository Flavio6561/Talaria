package main.java.org.talaria.frontend_api.authentication;

import com.sun.net.httpserver.HttpExchange;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages user sessions.
 *
 * @author Flavio
 */
public class SessionManager {
    private static final ConcurrentHashMap<String, UserSession> activeSessions = new ConcurrentHashMap<>();

    /**
     * Creates a new session and returns the token.
     *
     * @param username the username of the user
     * @param role     the role of the user
     * @param id       the id of the user
     * @return the token of the session
     */
    static String createSession(String username, String role, int id) {
        String token = UUID.randomUUID().toString();
        activeSessions.put(token, new UserSession(username, role, id));
        return token;
    }

    /**
     * Returns the session associated with the given token.
     *
     * @param token the token of the session
     * @return the session associated with the token, or null if not found
     */
    private static UserSession getSession(String token) {
        return activeSessions.get(token);
    }

    /**
     * Removes the session associated with the given token.
     *
     * @param token the token of the session to remove
     */
    public static void removeSession(String token) {
        activeSessions.remove(token);
    }

    /**
     * Authenticates the user based on the Authorization header.
     *
     * @param httpExchange the HTTP httpExchange
     * @return the authenticated user session, or null if authentication fails
     */
    public static UserSession authenticate(HttpExchange httpExchange) {
        String authHeader = httpExchange.getRequestHeaders().getFirst("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            return SessionManager.getSession(token);
        }

        return null;
    }

    /**
     * Represents a user session.
     */
    public record UserSession(String username, String role, int id) {
    }
}