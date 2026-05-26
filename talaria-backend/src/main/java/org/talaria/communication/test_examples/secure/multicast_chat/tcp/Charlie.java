package main.java.org.talaria.communication.test_examples.secure.multicast_chat.tcp;

import main.java.org.talaria.communication.secure.multicast_chat.tcp.TcpChatClient;

import java.security.GeneralSecurityException;
import java.util.Scanner;

/**
 * Example of a client that connects and sends to the chat.
 *
 * @author Flavio
 */
class Charlie {
    static void main() {
        try (TcpChatClient tcpChatClient = new TcpChatClient("CharlieTcp", 19999, true, true)) {
            Scanner scanner = new Scanner(System.in);
            while (true) {
                String message = scanner.nextLine();
                if (message.equals("exit"))
                    break;
                tcpChatClient.sendChatMessage(message);
            }
        } catch (GeneralSecurityException generalSecurityException) {
            System.err.println("Security error: " + generalSecurityException.getMessage());
        }
    }
}