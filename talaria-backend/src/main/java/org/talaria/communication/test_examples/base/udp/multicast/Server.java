package main.java.org.talaria.communication.test_examples.base.udp.multicast;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.base.udp.UdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.security.GeneralSecurityException;

/**
 * Example of a server that sends and receives messages.
 *
 * @author Flavio
 */
class Server {
    static void main() {
        try (UdpCommunication udpCommunication = new UdpCommunication(8887)) {
            udpCommunication.send("hello clients", CommunicationUtilities.DEFAULT_MULTICAST_IP, 8889);
            System.out.println(udpCommunication.receiveMessage());
            System.out.println(udpCommunication.receiveMessage());
        } catch (IOException | GeneralSecurityException | InterruptedException |
                 CommunicationException.ReceivePortNotSet exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}