package main.java.org.talaria.communication.secure.multicast_chat.udp;

import main.java.org.talaria.communication.CommunicationUtilities;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.net.*;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.Map;

import static main.java.org.talaria.communication.CommunicationUtilities.*;

/**
 * Manages the UDP multicast communication for the chat.
 *
 * @author Flavio
 * @see SecureChatMessage
 */
class UdpMulticastManager {
    /**
     * The username of the client.
     */
    private final String username;
    /**
     * The rsa private key of the client.
     */
    private final PrivateKey rsaPrivateKey;
    /**
     * The multicast ip to join.
     */
    private final String multicastIp;
    private final boolean printToConsole;
    private final Object messageLock = new Object();
    /**
     * The AES key used to encrypt messages.
     */
    private SecretKey aesGroupKey;
    /**
     * The phonebook of all connected clients and their public keys.
     */
    private Map<String, PublicKey> phonebook;
    /**
     * The socket used to receive and send messages.
     */
    private MulticastSocket multicastSocket;
    /**
     * The address of the multicast group.
     */
    private InetSocketAddress groupAddress;
    private boolean isWaitingForMessage = false;
    private String message;

    /**
     * Constructor for UdpMulticastManager.
     *
     * @param username      the username of the client
     * @param rsaPrivateKey the private key of the client
     */
    public UdpMulticastManager(String username, PrivateKey rsaPrivateKey) {
        this(username, rsaPrivateKey, DEFAULT_MULTICAST_IP, true);
    }

    /**
     * Constructor for UdpMulticastManager.
     *
     * @param username      the username of the client
     * @param rsaPrivateKey the private key of the client
     * @param multicastIp   the multicast ip to join
     */
    UdpMulticastManager(String username, PrivateKey rsaPrivateKey, String multicastIp, boolean printToConsole) {
        this.username = username;
        this.rsaPrivateKey = rsaPrivateKey;
        this.multicastIp = multicastIp;
        this.printToConsole = printToConsole;
    }

    /**
     * Updates the AES group key.
     *
     * @param newKey the new AES group key
     */
    void updateGroupKey(SecretKey newKey) {
        this.aesGroupKey = newKey;
    }

    /**
     * Updates the phonebook.
     *
     * @param phonebook the new phonebook
     */
    void updatePhonebook(Map<String, PublicKey> phonebook) {
        this.phonebook = phonebook;
    }

    /**
     * Starts the UDP multicast listener.
     *
     * @param multicastPort the port to listen onw
     * @throws IOException if failed to create the socket
     */
    public void start(int multicastPort) throws IOException {
        multicastSocket = new MulticastSocket(multicastPort);
        groupAddress = new InetSocketAddress(InetAddress.getByName(multicastIp), multicastPort);

        multicastSocket.setNetworkInterface(CommunicationUtilities.NETWORK_INTERFACE);

        multicastSocket.joinGroup(groupAddress, CommunicationUtilities.NETWORK_INTERFACE);

        Thread listenerThread = new Thread(this::listenForMessages);
        listenerThread.setName("UDP MULTICAST CHAT LISTENER");
        listenerThread.start();
    }

    /**
     * Sends a message to the group.
     *
     * @param text the message to send
     */
    void sendMessage(String text) {
        if (aesGroupKey == null) {
            System.err.println("Cannot send: AES group key from server yet not received");
            return;
        }

        try {
            long currentTimeMillis = System.currentTimeMillis();

            String dataToSign = text + currentTimeMillis;
            Signature privateSignature = Signature.getInstance(publicSignature);
            privateSignature.initSign(rsaPrivateKey);
            privateSignature.update(dataToSign.getBytes());
            byte[] signature = privateSignature.sign();

            SecureChatMessage secureChatMessage = new SecureChatMessage(username, text, currentTimeMillis, signature);
            byte[] serializedMessage = objectToBytes(secureChatMessage);

            byte[] encryptedPayload = CommunicationUtilities.aesEncrypt(aesGroupKey, serializedMessage);

            if (encryptedPayload.length > CommunicationUtilities.MAX_PACKET_SIZE) {
                System.err.println("[UDP] | Failed to send message: too large to send over UDP");
                return;
            }

            DatagramPacket datagramPacket = new DatagramPacket(encryptedPayload, encryptedPayload.length, groupAddress);
            multicastSocket.send(datagramPacket);
        } catch (IOException | GeneralSecurityException exception) {
            System.err.println("[UDP] | Error while sending message: " + exception.getMessage());
        }
    }

    /**
     * Stops the UDP multicast listener.
     */
    void stop() {
        if (multicastSocket != null && !multicastSocket.isClosed()) try {
            multicastSocket.leaveGroup(groupAddress, CommunicationUtilities.NETWORK_INTERFACE);
            multicastSocket.close();
            System.out.println("[UDP] | Socket closed");
        } catch (IOException ignored) {
            System.err.println("[UDP] | Failed to leave multicast group");
        }
    }

    /**
     * Listens for incoming messages.
     */
    private void listenForMessages() {
        byte[] buffer = new byte[CommunicationUtilities.MAX_PACKET_SIZE];

        while (!multicastSocket.isClosed()) try {
            DatagramPacket datagramPacket = new DatagramPacket(buffer, buffer.length);
            multicastSocket.receive(datagramPacket);

            byte[] receivedBytes = Arrays.copyOf(datagramPacket.getData(), datagramPacket.getLength());

            if (aesGroupKey == null)
                continue;

            byte[] decryptedBytes = CommunicationUtilities.aesDecrypt(aesGroupKey, receivedBytes);

            if (!(bytesToObject(decryptedBytes) instanceof SecureChatMessage(
                    String senderUsername, String messageText, long timestamp, byte[] rsaSignature
            )))
                throw new ClassNotFoundException("Invalid message type");

            if (senderUsername.equals(username))
                continue;

            long currentTimeMillis = System.currentTimeMillis();
            if (Math.abs(currentTimeMillis - timestamp) > MAX_MESSAGE_AGE_MS) {
                System.err.println("[UDP] | Expired message from " + senderUsername);
                continue;
            }

            if (phonebook == null) {
                System.err.println("[UDP] | Received message from unknown user: " + senderUsername);
                continue;
            }

            PublicKey senderPublicKey = phonebook.get(senderUsername);

            String signedData = messageText + timestamp;
            Signature publicSignature = Signature.getInstance(CommunicationUtilities.publicSignature);
            publicSignature.initVerify(senderPublicKey);
            publicSignature.update(signedData.getBytes());

            if (publicSignature.verify(rsaSignature)) {
                synchronized (messageLock) {
                    if (isWaitingForMessage) {
                        message = messageText;
                        messageLock.notifyAll();
                        continue;
                    }
                }
                if (printToConsole)
                    System.out.println("[" + senderUsername + "]: " + messageText);
            } else
                System.err.println("[UDP] | Signature verification failed for user " + senderUsername);
        } catch (GeneralSecurityException generalSecurityException) {
            System.err.println("[UDP] | Decryption failed; wrong AES key or corrupted packet");
        } catch (SocketException socketException) {
            if (multicastSocket.isClosed()) {
                break;
            } else {
                System.err.println("[UDP] | Socket exception: " + socketException.getMessage());
                return;
            }
        } catch (IOException | ClassNotFoundException exception) {
            System.err.println("[UDP] | Error in message reception: " + exception.getMessage());
            return;
        }
    }

    /**
     * Receive a message from the chat.
     *
     * @return the received message
     * @throws InterruptedException if the thread is interrupted
     */
    public String receiveMessage() throws InterruptedException {
        synchronized (messageLock) {
            isWaitingForMessage = true;
            messageLock.wait();
            String message = this.message;
            isWaitingForMessage = false;
            return message;
        }
    }
}