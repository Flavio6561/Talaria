package main.java.org.talaria.communication.test_examples.base.udp.multicast;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.base.udp.MulticastUdpCommunication;

import java.io.IOException;
import java.security.GeneralSecurityException;

/**
 * Example of a client that receives and sends messages.
 *
 * @author Flavio
 * @author Fontani dittatore
 */
class Client2 {
    static void main() {
        try (MulticastUdpCommunication multicastUdpCommunication = new MulticastUdpCommunication(CommunicationUtilities.DEFAULT_MULTICAST_IP, 8889)) {
            System.out.println(multicastUdpCommunication.receiveMessage());

            multicastUdpCommunication.send("hello server from client 2", "localhost", 8887);
        } catch (IOException | GeneralSecurityException exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}