package main.java.org.talaria.communication.test_examples.secure.point_to_point.udp;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.secure.point_to_point.udp.ServerPointToPointUdpManager;
import main.java.org.talaria.communication.secure.udp.SecureUdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.security.GeneralSecurityException;

/**
 * Example of a server that accepts connections.
 *
 * @author Flavio
 */
class Server {
    static void main() {
        try (SecureUdpCommunication secureUdpCommunication = ServerPointToPointUdpManager.accept(CommunicationUtilities.DEFAULT_HANDSHAKING_PORT, 7778)) {
            secureUdpCommunication.send("hello client", "localhost", 7777);
            System.out.println(secureUdpCommunication.receiveMessage());
        } catch (IOException | GeneralSecurityException | InterruptedException |
                 CommunicationException.ReceivePortNotSet exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}