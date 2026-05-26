package main.java.org.talaria.communication.test_examples.base.tcp.single_client;

import main.java.org.talaria.communication.base.tcp.TcpCommunication;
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
        try (TcpCommunication tcpCommunication = new TcpCommunication("localhost", 5557)) {
            tcpCommunication.send("hello server");
            System.out.println(tcpCommunication.receiveMessage());
        } catch (IOException | GeneralSecurityException | CommunicationException exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}