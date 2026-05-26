package main.java.org.talaria.communication.test_examples.base.udp.unicast;

import main.java.org.talaria.communication.base.udp.UdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.security.GeneralSecurityException;

/**
 * Example of a server that receives and sends messages.
 *
 * @author Flavio
 */
class Server {
    static void main() {
        try (UdpCommunication udpCommunication = new UdpCommunication(8887)) {
            System.out.println(udpCommunication.receiveMessage());
            udpCommunication.send("hello client", "localhost", 8889);
        } catch (IOException | GeneralSecurityException | InterruptedException |
                 CommunicationException.ReceivePortNotSet exception) {
            System.err.println("An error occurred: " + exception.getMessage());
        }
    }
}