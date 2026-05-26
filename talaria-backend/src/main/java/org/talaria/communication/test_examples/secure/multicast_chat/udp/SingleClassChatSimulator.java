package main.java.org.talaria.communication.test_examples.secure.multicast_chat.udp;

import main.java.org.talaria.communication.secure.multicast_chat.udp.UdpChatClient;
import main.java.org.talaria.communication.secure.multicast_chat.udp.UdpChatServer;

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
        UdpChatServer udpChatServer = new UdpChatServer(true, 9998, 9991);

        // Give the server a moment to bind to the port
        Thread.sleep(1000);

        try (UdpChatClient alice = new UdpChatClient("AliceUdp", 9998, true, true);
             UdpChatClient bob = new UdpChatClient("BobUdp", 9998, true, true)) {

            // Wait for TCP handshakes and AES key distribution to finish
            Thread.sleep(1000);

            alice.sendChatMessage("Hello everyone! This is AliceUdp");
            bob.sendChatMessage("Hi AliceUdp, BobUdp here. The AES encryption works perfectly!");

            try (UdpChatClient charlie = new UdpChatClient("Charlie", 9998, true, true)) {
                Thread.sleep(1000); // Wait for Charlie's handshake and everyone's phonebook to update

                charlie.sendChatMessage("Hey guys, CharlieUdp just joined the multicast group!");
                alice.sendChatMessage("Welcome CharlieUdp!");

                bob.disconnect();

                // Wait for the Server to detect the dropped socket, generate a new AES key, encrypt it for Alice and Charlie, and send it over TCP.
                Thread.sleep(1000);

                charlie.sendChatMessage("Did BobUdp just leave? Are we on a new AES key?");
                alice.sendChatMessage("Yes, the server rotated the key. BobUdp can't read this anymore!");
            }
        }

        udpChatServer.stop();
    }
}