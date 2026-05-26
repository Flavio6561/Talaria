package main.java.org.talaria.communication.test_examples.secure.point_to_point.tcp;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.secure.point_to_point.tcp.ServerPointToPointTcpManager;
import main.java.org.talaria.communication.secure.tcp.SecureServerTcpCommunication;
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
        try (SecureServerTcpCommunication secureSingleServerTcpCommunication = ServerPointToPointTcpManager.accept(CommunicationUtilities.DEFAULT_HANDSHAKING_PORT, 7777)) {
            secureSingleServerTcpCommunication.send("hello client");
            System.out.println(secureSingleServerTcpCommunication.receiveMessage());
        } catch (IOException | GeneralSecurityException | CommunicationException exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}