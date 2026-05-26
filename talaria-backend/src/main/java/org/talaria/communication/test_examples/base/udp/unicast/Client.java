package main.java.org.talaria.communication.test_examples.base.udp.unicast;

import main.java.org.talaria.communication.base.udp.UdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.security.GeneralSecurityException;

/**
 * Example of a client that sends and receives messages.
 *
 * @author Flavio
 */
class Client {
    static void main() {
        try (UdpCommunication udpCommunication = new UdpCommunication(8889)) {
            udpCommunication.send("hello server", "localhost", 8887);
            System.out.println(udpCommunication.receiveMessage());
        } catch (IOException | GeneralSecurityException | InterruptedException |
                 CommunicationException.ReceivePortNotSet exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}