package main.java.org.talaria.services.order;

import main.java.org.talaria.communication.secure.multicast_chat.udp.UdpChatClient;
import main.java.org.talaria.database.DatabaseManager;
import main.java.org.talaria.entities.Rider;
import main.java.org.talaria.entities.Zone;
import main.java.org.talaria.exceptions.DatabaseException;
import main.java.org.talaria.services.zone.ZoneService;

import java.security.GeneralSecurityException;
import java.sql.SQLException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service class for managing multicast clients.
 *
 * @author Flavio
 */
public class MulticastClient {
    /**
     * The active rider chat clients.
     */
    private static final ConcurrentHashMap<Integer, UdpChatClient> activeRiders = new ConcurrentHashMap<>();

    /**
     * Get or start a chat client for a rider.
     *
     * @param rider the rider
     * @return the chat client
     * @throws GeneralSecurityException if failed to start the chat client
     */
    public static UdpChatClient startOrGetRiderChatClient(Rider rider) throws GeneralSecurityException, SQLException, DatabaseException {
        UdpChatClient udpChatClient = activeRiders.get(rider.id);
        if (udpChatClient != null)
            return udpChatClient;

        Zone zone = new ZoneService(DatabaseManager.connectToExistingDatabase()).getZoneByName(rider.zoneName);
        if (zone == null)
            throw new RuntimeException("Zone not found for rider " + rider.id);

        int hostPort = MulticastServer.getOrStartZoneChatServer(zone);
        udpChatClient = new UdpChatClient("UDP ORDER CHAT CLIENT FOR RIDER " + rider.id, hostPort, true, false, zone.ip(), false);
        activeRiders.put(rider.id, udpChatClient);

        return udpChatClient;
    }
}