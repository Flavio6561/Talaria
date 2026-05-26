package main.java.org.talaria.communication.secure.point_to_point.tcp;

import main.java.org.talaria.communication.secure.tcp.SecureServerTcpCommunication;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.security.GeneralSecurityException;

import static main.java.org.talaria.communication.CommunicationUtilities.MiscellaneousPointToPoint.getServerAesSecretKey;

/**
 * Helper class to accept secure connections from clients.
 *
 * @author Flavio
 */
public class ServerPointToPointTcpManager {
    /**
     * Accepts a secure connection from a client.
     *
     * @param handshakingTcpPort the port used to host the tcp server that will be used to exchange the public key
     * @param port               the port to accept connections from
     * @return a secure tcp communication channel
     * @throws GeneralSecurityException if errors occur during the key exchange and or the communication creation
     * @throws IOException              if errors occur during the key exchange and or the communication creation
     */
    public static SecureServerTcpCommunication accept(int handshakingTcpPort, int port) throws GeneralSecurityException, IOException {
        SecretKey secretKey = getServerAesSecretKey(handshakingTcpPort);

        return new SecureServerTcpCommunication(secretKey, 1, port);
    }
}