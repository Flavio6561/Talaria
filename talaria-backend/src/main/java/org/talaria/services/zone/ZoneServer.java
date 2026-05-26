package main.java.org.talaria.services.zone;

import com.google.gson.Gson;
import main.java.org.talaria.communication.secure.point_to_point.tcp.ServerPointToPointTcpManager;
import main.java.org.talaria.communication.secure.tcp.SecureServerTcpCommunication;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.Zone;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.exceptions.communication.CommunicationException;
import main.java.org.talaria.ttcp.MessageEnvelope;
import main.java.org.talaria.ttcp.messages.zone.ZoneListResponse;
import main.java.org.talaria.ttcp.messages.zone.ZoneSummary;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The TCP Zone server
 *
 * @author Flavio
 */
public class ZoneServer {
    private static final CopyOnWriteArrayList<ZoneServerConnection> zoneServerConnections = new CopyOnWriteArrayList<>();
    private static final Object TCP_ZONE_MANAGER_LOCK = new Object();
    private static final int MIN_AVAILABLE_ACCEPTS = 9;
    private static final AtomicInteger activeConnections = new AtomicInteger(0);

    /**
     * Starts the TCP Zone servers.
     */
    public static void startZoneServers() {
        new Thread(() -> {
            while (true) {
                createAllConnections();

                synchronized (TCP_ZONE_MANAGER_LOCK) {
                    try {
                        TCP_ZONE_MANAGER_LOCK.wait();
                    } catch (InterruptedException interruptedException) {
                        System.err.println("TCP Zone server manager interrupted: " + interruptedException.getMessage());
                    }
                }
            }
        }, "TCP ZONE SERVER MANAGER").start();
    }

    /**
     * Creates all threads to accept incoming connections.
     */
    private static void createAllConnections() {
        int availableToAccept = activeConnections.get() - ZoneServerConnection.getInUseConnections();

        if (availableToAccept < MIN_AVAILABLE_ACCEPTS) {
            int howManyToCreate = MIN_AVAILABLE_ACCEPTS - availableToAccept;

            for (int i = 0; i < howManyToCreate; i++)
                spawnListenerThread();
        }
    }

    /**
     * Spawns a new thread to accept incoming connections.
     */
    private static void spawnListenerThread() {
        new Thread(() -> {
            activeConnections.getAndIncrement();
            ZoneServerConnection availableZoneServerConnection = getAvailableZoneServerConnection(true);

            try (SecureServerTcpCommunication secureServer = ServerPointToPointTcpManager.accept(availableZoneServerConnection.handshakingPort, availableZoneServerConnection.communicationPort)) {
                availableZoneServerConnection.using();

                synchronized (TCP_ZONE_MANAGER_LOCK) {
                    TCP_ZONE_MANAGER_LOCK.notifyAll();
                }

                secureServer.send(getJSONEnvelopedZonesMessage());
            } catch (IOException | GeneralSecurityException | SQLException | DatabaseException exception) {
                System.err.println("TCP Zone server error: " + exception.getMessage());
            } finally {
                activeConnections.getAndDecrement();
                availableZoneServerConnection.free();

                synchronized (TCP_ZONE_MANAGER_LOCK) {
                    TCP_ZONE_MANAGER_LOCK.notifyAll();
                }
            }
        }, "TCP ZONE SERVER").start();
    }

    /**
     * Returns a list of all zones, enveloped in a MessageEnvelope (JSON string).
     *
     * @return String containing the JSON representation of the MessageEnvelope
     * @throws SQLException      if database error occurs
     * @throws DatabaseException if database error occurs
     */
    private static String getJSONEnvelopedZonesMessage() throws SQLException, DatabaseException {
        ZoneService zoneService = new ZoneService(DatabaseManager.connectToExistingDatabase());

        ArrayList<ZoneSummary> summaries = new ArrayList<>();
        ArrayList<Zone> availableZones = zoneService.getAllZones();
        for (Zone zone : availableZones)
            summaries.add(new ZoneSummary(zone.id(), zone.name(), zone.latitude(), zone.longitude(), zone.radiusMeters(), zone.phonePrefixes()));

        ZoneListResponse zoneListResponse = new ZoneListResponse(summaries);
        MessageEnvelope messageEnvelope = new MessageEnvelope(zoneListResponse);
        return new Gson().toJson(messageEnvelope);
    }

    /**
     * Get an available Zone server connection.
     *
     * @param isServer true if the connection is for a server, false if the connection is for a client
     * @return the Zone server connection
     */
    static synchronized ZoneServerConnection getAvailableZoneServerConnection(boolean isServer) {
        synchronized (TCP_ZONE_MANAGER_LOCK) {
            if (!isServer)
                TCP_ZONE_MANAGER_LOCK.notifyAll();
        }

        if (!zoneServerConnections.isEmpty() && !isServer) {
            for (ZoneServerConnection zoneServerConnection : zoneServerConnections) {
                if (!zoneServerConnection.inUse) {
                    zoneServerConnection.using();
                    return zoneServerConnection;
                }
            }
        }

        ZoneServerConnection zoneServerConnection = new ZoneServerConnection();
        zoneServerConnections.add(zoneServerConnection);
        return zoneServerConnection;
    }

    /**
     * Represents a connection to a Zone server
     */
    static class ZoneServerConnection {
        private static final int MIN_ZONE_PORT = 61671;
        private static final int MAX_ZONE_PORT = 62671;

        private static final CopyOnWriteArrayList<Integer> inUseZoneTcpPorts = new CopyOnWriteArrayList<>();

        final String handshakingHostName = "localhost";
        final int handshakingPort;
        final String communicationHostName = "localhost";
        final int communicationPort;
        private boolean inUse = false;

        private ZoneServerConnection() {
            this.handshakingPort = getFreeZoneTcpPort();
            this.communicationPort = getFreeZoneTcpPort();
        }

        /**
         * Get the number of in use connections.
         *
         * @return the number of in use connections
         */
        private static int getInUseConnections() {
            int acc = 0;
            for (ZoneServerConnection zoneServerConnection : zoneServerConnections) {
                if (zoneServerConnection.inUse)
                    acc++;
            }
            return acc;
        }

        /**
         * Get a free host port.
         *
         * @return the free host port
         */
        private synchronized static int getFreeZoneTcpPort() {
            for (int i = MIN_ZONE_PORT; i <= MAX_ZONE_PORT; i++) {
                if (!inUseZoneTcpPorts.contains(i)) {
                    inUseZoneTcpPorts.add(i);
                    return i;
                }
            }
            throw new CommunicationException.NoPortAvailable("No free TCP zone handshaking port available");
        }

        /**
         * Set the connection as in use.
         */
        private void using() {
            inUse = true;
        }

        /**
         * Free the connection.
         */
        void free() {
            inUseZoneTcpPorts.remove((Object) handshakingPort);
            inUseZoneTcpPorts.remove((Object) communicationPort);
            zoneServerConnections.remove(this);
        }
    }
}