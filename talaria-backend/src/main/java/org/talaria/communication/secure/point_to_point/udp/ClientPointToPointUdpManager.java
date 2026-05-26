package main.java.org.talaria.communication.secure.point_to_point.udp;

import main.java.org.talaria.communication.secure.udp.SecureUdpCommunication;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.security.GeneralSecurityException;

import static main.java.org.talaria.communication.CommunicationUtilities.MiscellaneousPointToPoint.getClientAesKey;

/**
 * Helper class to connect securely to a server.
 *
 * @author Flavio
 */
public class ClientPointToPointUdpManager {
    /**
     * Connects securely to a server.
     *
     * @param handshakingServerIp the host of the udp server that will be used to exchange the public key
     * @param handshakingTcpPort  the port used to host the udp server that will be used to exchange the public key
     * @param defaultReceivePort  the default port to receive from
     * @return a secure udp communication channel
     * @throws GeneralSecurityException if errors occur during the key exchange and or the communication creation
     * @throws IOException              if errors occur during the key exchange and or the communication creation
     * @throws InterruptedException     if the thread gets interrupted
     */
    public static SecureUdpCommunication connect(String handshakingServerIp, int handshakingTcpPort, int defaultReceivePort) throws GeneralSecurityException, IOException, InterruptedException {
        SecretKey aesSecretKey = getClientAesKey(handshakingServerIp, handshakingTcpPort);

        return new SecureUdpCommunication(aesSecretKey, defaultReceivePort);
    }
}