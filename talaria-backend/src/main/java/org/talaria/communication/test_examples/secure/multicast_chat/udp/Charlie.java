package main.java.org.talaria.communication.test_examples.secure.multicast_chat.udp;

import main.java.org.talaria.communication.secure.multicast_chat.udp.UdpChatClient;

import java.security.GeneralSecurityException;
import java.util.Scanner;

/**
 * Example of a client that connects and sends to the chat.
 *
 * @author Flavio
 */
class Charlie {
    static void main() {
        try (UdpChatClient udpChatClient = new UdpChatClient("CharlieUdp", 9999, true, true)) {
            Scanner scanner = new Scanner(System.in);
            while (true) {
                String message = scanner.nextLine();
                if (message.equals("exit"))
                    break;
                udpChatClient.sendChatMessage(message);
            }
        } catch (GeneralSecurityException generalSecurityException) {
            System.err.println("Security error: " + generalSecurityException.getMessage());
        }
    }
}