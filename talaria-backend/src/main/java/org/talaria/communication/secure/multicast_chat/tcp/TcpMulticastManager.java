package main.java.org.talaria.communication.secure.multicast_chat.tcp;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Base TCP "multicast" fanout.
 * Maintains a set of named ObjectOutputStreams and broadcasts objects to all of them.
 */
class TcpMulticastManager {
    private final ConcurrentHashMap<String, ObjectOutputStream> subscribers = new ConcurrentHashMap<>();

    /**
     * Register a subscriber.
     */
    void subscribe(String id, ObjectOutputStream out) {
        subscribers.put(id, out);
    }

    /**
     * Remove a subscriber.
     */
    void unsubscribe(String id) {
        ObjectOutputStream remove = subscribers.remove(id);
        try {
            remove.close();
        } catch (IOException ioException) {
            throw new RuntimeException(ioException);
        }
    }

    /**
     * Broadcast an object to every subscriber except the one with {@code excludeId}.
     * Dead streams are silently skipped.
     */
    synchronized void broadcast(Object message, String excludeId) {
        for (var entry : subscribers.entrySet()) {
            if (entry.getKey().equals(excludeId)) continue;
            try {
                ObjectOutputStream out = entry.getValue();
                out.writeObject(message);
                out.flush();
                out.reset();
            } catch (IOException ignored) {
            }
        }
    }

    /**
     * Broadcast to everyone (no exclusion).
     */
    void broadcast(Object message) {
        broadcast(message, null);
    }

    /**
     * Number of subscribers.
     *
     * @return the number of subscribers
     */
    public int size() {
        return subscribers.size();
    }
}