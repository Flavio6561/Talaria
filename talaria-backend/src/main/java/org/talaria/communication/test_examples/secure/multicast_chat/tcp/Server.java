package main.java.org.talaria.communication.test_examples.secure.multicast_chat.tcp;

import main.java.org.talaria.communication.secure.multicast_chat.tcp.TcpChatServer;

import java.io.IOException;
import java.util.Scanner;

/**
 * Example of a server that accepts and manages connections in the chat.
 *
 * @author Flavio
 */
class Server {
    static void main() throws IOException {
        TcpChatServer tcpChatServer = new TcpChatServer(true, 19999);
        System.out.println("Server started. Press enter to stop");
        new Scanner(System.in).nextLine();
        tcpChatServer.stop();
    }
}