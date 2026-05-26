package main.java.org.talaria.communication.test_examples.base.tcp.multiple_clients;

import main.java.org.talaria.communication.base.tcp.ServerTcpCommunication;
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
        try (ServerTcpCommunication serverTcpCommunication = new ServerTcpCommunication(2, 5557)) {
            System.out.println(serverTcpCommunication.receiveMessageArrayList());
            serverTcpCommunication.send("hello client");
        } catch (IOException | GeneralSecurityException | CommunicationException exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}