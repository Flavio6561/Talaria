package main.java.org.talaria.communication.test_examples.secure.point_to_point.udp;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.secure.point_to_point.udp.ClientPointToPointUdpManager;
import main.java.org.talaria.communication.secure.udp.SecureUdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.security.GeneralSecurityException;

/**
 * Example of a client that connects to a server.
 *
 * @author Flavio
 */
class Client {
    static void main() {
        try (SecureUdpCommunication secureUdpCommunication = ClientPointToPointUdpManager.connect(CommunicationUtilities.DEFAULT_HANDSHAKING_SERVER_IP, CommunicationUtilities.DEFAULT_HANDSHAKING_PORT, 7777)) {
            System.out.println(secureUdpCommunication.receiveMessage());
            secureUdpCommunication.send("hello server", "localhost", 7778);
        } catch (IOException | GeneralSecurityException | InterruptedException |
                 CommunicationException.ReceivePortNotSet exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}