package main.java.org.talaria.communication.secure.point_to_point.tcp;

import main.java.org.talaria.communication.secure.tcp.SecureTcpCommunication;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.security.GeneralSecurityException;

import static main.java.org.talaria.communication.CommunicationUtilities.MiscellaneousPointToPoint.getClientAesKey;

/**
 * Helper class to connect securely to a server.
 *
 * @author Flavio
 */
public class ClientPointToPointTcpManager {
    /**
     * Connects securely to a server.
     *
     * @param handshakingServerIp the host of the tcp server that will be used to exchange the public key
     * @param handshakingTcpPort  the port used to host the tcp server that will be used to exchange the public key
     * @param host                the host to connect to
     * @param port                the port to connect to
     * @return a secure tcp communication channel
     * @throws GeneralSecurityException if errors occur during the key exchange and or the communication creation
     * @throws IOException              if errors occur during the key exchange and or the communication creation
     * @throws InterruptedException     if the thread gets interrupted
     */
    public static SecureTcpCommunication connect(String handshakingServerIp, int handshakingTcpPort, String host, int port) throws GeneralSecurityException, IOException, InterruptedException {
        SecretKey aesSecretKey = getClientAesKey(handshakingServerIp, handshakingTcpPort);

        return new SecureTcpCommunication(aesSecretKey, host, port);
    }
}