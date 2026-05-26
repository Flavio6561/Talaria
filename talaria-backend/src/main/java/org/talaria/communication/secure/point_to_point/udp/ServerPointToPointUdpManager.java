package main.java.org.talaria.communication.secure.point_to_point.udp;

import main.java.org.talaria.communication.secure.udp.SecureUdpCommunication;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.security.GeneralSecurityException;

import static main.java.org.talaria.communication.CommunicationUtilities.MiscellaneousPointToPoint.getServerAesSecretKey;

/**
 * Helper class to accept secure connections from clients.
 *
 * @author Flavio
 */
public class ServerPointToPointUdpManager {
    /**
     * Accepts a secure connection from a client.
     *
     * @param handshakingTcpPort the port used to host the udp server that will be used to exchange the public key
     * @param defaultReceivePort the default port to receive from
     * @return a secure udp communication channel
     * @throws GeneralSecurityException if errors occur during the key exchange and or the communication creation
     * @throws IOException              if errors occur during the key exchange and or the communication creation
     */
    public static SecureUdpCommunication accept(int handshakingTcpPort, int defaultReceivePort) throws GeneralSecurityException, IOException {
        SecretKey secretKey = getServerAesSecretKey(handshakingTcpPort);

        return new SecureUdpCommunication(secretKey, defaultReceivePort);
    }
}