package main.java.org.talaria.communication.test_examples.secure.multicast_chat.tcp;

import main.java.org.talaria.communication.secure.multicast_chat.tcp.TcpChatClient;
import main.java.org.talaria.communication.secure.multicast_chat.tcp.TcpChatServer;

import java.io.IOException;
import java.security.GeneralSecurityException;

/**
 * A simple test of the multicast chat infrastructure
 * Console output may be a bit confusing. The chat infrastructure is designed to be used from different classes
 *
 * @author Flavio
 */
class SingleClassChatSimulator {
    static void main() throws GeneralSecurityException, InterruptedException, IOException {
        TcpChatServer tcpChatServer = new TcpChatServer(true, 19998);

        // Give the server a moment to bind to the port
        Thread.sleep(1000);

        try (TcpChatClient alice = new TcpChatClient("AliceTcp", 19998, true, true);
             TcpChatClient bob = new TcpChatClient("BobTcp", 19998, true, true)) {

            // Wait for TCP handshakes and AES key distribution to finish
            Thread.sleep(1000);

            alice.sendChatMessage("Hello everyone! This is AliceTcp");
            bob.sendChatMessage("Hi AliceTcp, BobTcp here. The AES encryption works perfectly!");

            try (TcpChatClient charlie = new TcpChatClient("CharlieTcp", 19998, true, true)) {
                Thread.sleep(1000); // Wait for Charlie's handshake and everyone's phonebook to update

                charlie.sendChatMessage("Hey guys, CharlieTcp just joined the multicast group!");
                alice.sendChatMessage("Welcome CharlieTcp!");

                bob.disconnect();

                // Wait for the Server to detect the dropped socket, generate a new AES key, encrypt it for Alice and Charlie, and send it over TCP.
                Thread.sleep(1000);

                charlie.sendChatMessage("Did BobTcp just leave? Are we on a new AES key?");
                alice.sendChatMessage("Yes, the server rotated the key. BobTcp can't read this anymore!");
            }
        }

        tcpChatServer.stop();
    }
}