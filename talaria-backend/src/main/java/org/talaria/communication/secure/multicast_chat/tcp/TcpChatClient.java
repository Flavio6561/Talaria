package main.java.org.talaria.communication.secure.multicast_chat.tcp;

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
import java.security.*;
import java.util.Map;

/**
 * The client that connects to the server and sends messages to the chat.
 *
 * @author Flavio
 * @see TcpChatServer
 * @see TcpMulticastManager
 */
public class TcpChatClient implements AutoCloseable {
    /**
     * The username of the client.
     */
    private final String username;
    /**
     * The port of the server.
     */
    private final int serverPort;

    /**
     * The RSA key pair of the client.
     */
    private final KeyPair rsaKeyPair;
    /**
     * Whether to automatically disconnect from the server when the client is closed.
     */
    private final boolean autoDisconnect;
    private final Object messageLock = new Object();
    /**
     * The TCP socket used to communicate with the server.
     */
    private Socket tcpSocket;
    /**
     * The ObjectOutputStream used to send messages to the server.
     */
    private ObjectOutputStream objectOutputStream;
    /**
     * The AES key used to encrypt messages.
     */
    private SecretKey aesGroupKey;
    /**
     * The phonebook of all connected clients and their public keys.
     */
    private Map<String, PublicKey> phonebook;
    private boolean isWaitingForMessage = false;
    private String message;

    /**
     * Create a new ChatClient.
     *
     * @param username       the username of the client
     * @param serverPort     the port of the server
     * @param autoConnect    whether to automatically connect to the server
     * @param autoDisconnect whether to automatically disconnect from the server when the client is closed
     * @throws GeneralSecurityException if the RSA key pair generation fails
     */
    public TcpChatClient(String username, int serverPort, boolean autoConnect, boolean autoDisconnect) throws GeneralSecurityException {
        this.username = username;
        this.serverPort = serverPort;
        this.autoDisconnect = autoDisconnect;

        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance(CommunicationUtilities.asymmetricKeyGeneratorType);
        keyPairGenerator.initialize(CommunicationUtilities.RSA_KEY_PAIR_SIZE);
        this.rsaKeyPair = keyPairGenerator.generateKeyPair();

        if (autoConnect)
            connect();
    }

    /**
     * Connect to the server.
     */
    private void connect() {
        try {
            tcpSocket = new Socket(CommunicationUtilities.DEFAULT_HANDSHAKING_SERVER_IP, serverPort);
            objectOutputStream = new ObjectOutputStream(tcpSocket.getOutputStream());
            ObjectInputStream objectInputStream = new ObjectInputStream(tcpSocket.getInputStream());

            objectOutputStream.writeObject(new ClientHandshake(username, rsaKeyPair.getPublic()));
            objectOutputStream.flush();

            new Thread(() -> listenToServer(objectInputStream), "TCP CHAT CLIENT | USERNAME: " + username).start();

        } catch (IOException ioException) {
            System.err.println("Connection error: " + ioException.getMessage());
        }
    }

    /**
     * Disconnect from the server.
     */
    public void disconnect() {
        try {
            if (tcpSocket != null)
                tcpSocket.close();
        } catch (IOException ioException) {
            System.err.println("Disconnect error: " + ioException.getMessage());
        }
    }

    /**
     * Send a message to the chat.
     *
     * @param message the message to send
     */
    public void sendChatMessage(String message) {
        if (aesGroupKey == null) {
            System.err.println("Cannot send: AES key not yet received");
            return;
        }
        try {
            long currentTimeMillis = System.currentTimeMillis();

            Signature privateSignature = Signature.getInstance(CommunicationUtilities.publicSignature);
            privateSignature.initSign(rsaKeyPair.getPrivate());
            privateSignature.update((message + currentTimeMillis).getBytes());
            byte[] signature = privateSignature.sign();

            SecureChatMessage secureChatMessage = new SecureChatMessage(username, message, currentTimeMillis, signature);
            byte[] plain = CommunicationUtilities.objectToBytes(secureChatMessage);
            byte[] encrypted = CommunicationUtilities.aesEncrypt(aesGroupKey, plain);

            objectOutputStream.writeObject(new ClientChatMessage(encrypted));
            objectOutputStream.flush();
            objectOutputStream.reset();
        } catch (IOException | GeneralSecurityException exception) {
            System.err.println("Send error: " + exception.getMessage());
        }
    }

    /**
     * Listen to the server and handle incoming messages.
     *
     * @param objectInputStream the ObjectInputStream to read from
     */
    private void listenToServer(ObjectInputStream objectInputStream) {
        try {
            while (!tcpSocket.isClosed()) {
                Object object = objectInputStream.readObject();

                if (object instanceof ServerWelcome(byte[] encKey)) {
                    Cipher rsaCypher = Cipher.getInstance(CommunicationUtilities.rsaCipherTransformation);
                    rsaCypher.init(Cipher.DECRYPT_MODE, rsaKeyPair.getPrivate());
                    byte[] keyBytes = rsaCypher.doFinal(encKey);
                    aesGroupKey = new SecretKeySpec(keyBytes, CommunicationUtilities.symmetricKeyAlgorithm);
                    System.out.println("AES group key updated");
                } else if (object instanceof PhonebookUpdate(Map<String, PublicKey> phonebookUpdate)) {
                    phonebook = phonebookUpdate;
                } else if (object instanceof ClientChatMessage(byte[] payload)) {
                    handleIncoming(payload);
                } else if (object instanceof ServerLeave(String reason)) {
                    System.out.println("Disconnected: " + reason);
                    disconnect();
                    return;
                }
            }
        } catch (EOFException | SocketException ignored) {
            System.out.println("Disconnected from server");
        } catch (IOException | ClassNotFoundException | GeneralSecurityException exception) {
            System.err.println("Listener error: " + exception.getMessage());
        }
    }

    /**
     * Handle an incoming message.
     *
     * @param payload the payload of the message
     * @throws GeneralSecurityException if the AES decryption fails
     * @throws IOException              if the message is not a SecureChatMessage
     * @throws ClassNotFoundException   if the message is not a SecureChatMessage
     */
    private void handleIncoming(byte[] payload) throws GeneralSecurityException, IOException, ClassNotFoundException {
        if (aesGroupKey == null)
            return;

        byte[] plain = CommunicationUtilities.aesDecrypt(aesGroupKey, payload);
        if (!(CommunicationUtilities.bytesToObject(plain) instanceof SecureChatMessage(
                String senderUsername, String messageText, long timestamp, byte[] rsaSignature
        ))) return;

        if (Math.abs(System.currentTimeMillis() - timestamp) > CommunicationUtilities.MAX_MESSAGE_AGE_MS) {
            System.err.println("Expired message from " + senderUsername);
            return;
        }

        if (phonebook == null)
            return;
        PublicKey senderKey = phonebook.get(senderUsername);
        if (senderKey == null)
            return;

        Signature signature = Signature.getInstance(CommunicationUtilities.publicSignature);
        signature.initVerify(senderKey);
        signature.update((messageText + timestamp).getBytes());

        if (signature.verify(rsaSignature)) {
            synchronized (messageLock) {
                if (isWaitingForMessage) {
                    message = messageText;
                    messageLock.notifyAll();
                    return;
                }
            }
            System.out.println("[" + senderUsername + "]: " + messageText);
        } else
            System.err.println("Bad signature from " + senderUsername);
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

    /**
     * Close the client.
     */
    @Override
    public void close() {
        if (autoDisconnect)
            disconnect();
    }
}