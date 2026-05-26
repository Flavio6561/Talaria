package main.java.org.talaria.communication.test_examples.secure.point_to_point.tcp;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.secure.point_to_point.tcp.ClientPointToPointTcpManager;
import main.java.org.talaria.communication.secure.tcp.SecureTcpCommunication;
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
        try (SecureTcpCommunication secureTcpCommunication = ClientPointToPointTcpManager.connect(CommunicationUtilities.DEFAULT_HANDSHAKING_SERVER_IP, CommunicationUtilities.DEFAULT_HANDSHAKING_PORT, "localhost", 7777)) {
            System.out.println(secureTcpCommunication.receiveMessage());
            secureTcpCommunication.send("hello server");
        } catch (IOException | GeneralSecurityException | InterruptedException | CommunicationException exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}