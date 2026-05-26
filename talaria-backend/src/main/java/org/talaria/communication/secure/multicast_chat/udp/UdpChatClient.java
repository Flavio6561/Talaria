package main.java.org.talaria.communication.secure.multicast_chat.udp;

import main.java.org.talaria.communication.CommunicationUtilities;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.util.Map;

/**
 * The client that connects to the KDC server and sends messages to the chat.
 *
 * @author Flavio
 * @see UdpChatServer
 * @see UdpMulticastManager
 */
public class UdpChatClient implements AutoCloseable {
    private final String username;
    private final int serverPort;
    private final KeyPair rsaKeyPair;
    private final UdpMulticastManager udpManager;
    private final boolean autoDisconnect;
    private Socket tcpSocket;

    /**
     * Create a new ChatClient.
     *
     * @param username       the username to use
     * @param kdcServerPort  the port of the KDC server
     * @param autoConnect    whether to automatically connect to the server
     * @param autoDisconnect whether to automatically disconnect from the server when the client is closed
     * @throws GeneralSecurityException if the RSA key pair generation fails
     */
    public UdpChatClient(String username, int kdcServerPort, boolean autoConnect, boolean autoDisconnect) throws GeneralSecurityException {
        this(username, kdcServerPort, autoConnect, autoDisconnect, CommunicationUtilities.DEFAULT_MULTICAST_IP, true);
    }

    /**
     * Create a new ChatClient.
     *
     * @param username       the username to use
     * @param kdcServerPort  the port of the KDC server
     * @param autoConnect    whether to automatically connect to the server
     * @param autoDisconnect whether to automatically disconnect from the server when the client is closed
     * @param multicastIp    the multicast ip for chat messages
     * @throws GeneralSecurityException if the RSA key pair generation fails
     */
    public UdpChatClient(String username, int kdcServerPort, boolean autoConnect, boolean autoDisconnect, String multicastIp, boolean printToConsole) throws GeneralSecurityException {
        this.username = username;
        this.serverPort = kdcServerPort;
        KeyPairGenerator rsaKeyPairGenerator = KeyPairGenerator.getInstance(CommunicationUtilities.asymmetricKeyGeneratorType);
        rsaKeyPairGenerator.initialize(CommunicationUtilities.RSA_KEY_PAIR_SIZE);
        this.rsaKeyPair = rsaKeyPairGenerator.generateKeyPair();
        this.udpManager = new UdpMulticastManager(username, rsaKeyPair.getPrivate(), multicastIp, printToConsole);
        if (autoConnect)
            connect();
        this.autoDisconnect = autoDisconnect;
    }

    /**
     * Connect to the KDC server.
     */
    public void connect() {
        try {
            tcpSocket = new Socket(CommunicationUtilities.DEFAULT_HANDSHAKING_SERVER_IP, serverPort);
            ObjectOutputStream objectOutputStream = new ObjectOutputStream(tcpSocket.getOutputStream());
            ObjectInputStream objectInputStream = new ObjectInputStream(tcpSocket.getInputStream());

            objectOutputStream.writeObject(new ClientHandshake(username, rsaKeyPair.getPublic()));
            objectOutputStream.flush();

            new Thread(() -> listenToServer(objectInputStream), "UDP CHAT CLIENT | USERNAME: " + username).start();
        } catch (IOException ioException) {
            System.err.println("Error while connecting to the chat: " + ioException.getMessage());
        }
    }

    /**
     * Disconnect from the KDC server.
     */
    public void disconnect() {
        try {
            if (tcpSocket != null)
                tcpSocket.close();
            if (udpManager != null)
                udpManager.stop();
        } catch (IOException ioException) {
            System.err.println("Failed to disconnect: " + ioException.getMessage());
        }
    }

    /**
     * Send a message to the chat.
     *
     * @param message the message to send
     */
    public void sendChatMessage(String message) {
        udpManager.sendMessage(message);
    }

    /**
     * Listen to the KDC server's messages.
     *
     * @param objectInputStream the input stream to read from
     */
    @SuppressWarnings("BusyWait")
    private void listenToServer(ObjectInputStream objectInputStream) {
        try {
            while (!tcpSocket.isClosed()) {
                Object serverMessage = objectInputStream.readObject();

                if (serverMessage instanceof ServerWelcome(byte[] encryptedAesKey, int multicastPort)) {
                    udpManager.start(multicastPort);
                    Thread.sleep(CommunicationUtilities.DEFAULT_WAIT_SERVER_TIME_MS);

                    Cipher rsaCipher = Cipher.getInstance(CommunicationUtilities.rsaCipherTransformation);
                    rsaCipher.init(Cipher.DECRYPT_MODE, rsaKeyPair.getPrivate());

                    byte[] decryptedAesBytes = rsaCipher.doFinal(encryptedAesKey);
                    SecretKey currentGroupKey = new SecretKeySpec(decryptedAesBytes, CommunicationUtilities.symmetricKeyAlgorithm);

                    udpManager.updateGroupKey(currentGroupKey);
                    System.out.println("Received and updated new AES group key");
                } else if (serverMessage instanceof PhonebookUpdate(
                        Map<String, PublicKey> phonebook
                )) {
                    udpManager.updatePhonebook(phonebook);
                } else if (serverMessage instanceof ServerLeave(String reason)) {
                    System.out.println("Disconnected from KDC server. Reason: " + reason);
                    disconnect();
                    return;
                }
            }
        } catch (EOFException | SocketException exception) {
            System.out.println("Disconnected from KDC Server");
        } catch (GeneralSecurityException | IOException | ClassNotFoundException | InterruptedException exception) {
            System.err.println("Error listening to KDC server: " + exception.getMessage());
        }
    }

    /**
     * Receive a message from the chat.
     *
     * @return the received message
     * @throws InterruptedException if the thread is interrupted
     */
    public String receiveMessage() throws InterruptedException {
        return udpManager.receiveMessage();
    }

    /**
     * Close the client.
     */
    @Override
    public void close() {
        if (autoDisconnect)
            disconnect();
    }
}