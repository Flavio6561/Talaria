package main.java.org.talaria.communication.test_examples.secure.multicast_chat.udp;

import main.java.org.talaria.communication.secure.multicast_chat.udp.UdpChatServer;

import java.io.IOException;
import java.util.Scanner;

/**
 * Example of a server that accepts and manages connections in the chat.
 *
 * @author Flavio
 */
class Server {
    static void main() throws IOException {
        UdpChatServer udpChatServer = new UdpChatServer(true, 9999, 9992);
        System.out.println("Server started. Press enter to stop");
        new Scanner(System.in).nextLine();
        udpChatServer.stop();
    }
}