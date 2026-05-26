package main.java.org.talaria.communication.secure.multicast_chat.udp;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The TCP KDC (Key Distribution Center) server.
 *
 * @author Flavio
 * @see UdpChatClient
 * @see UdpMulticastManager
 */
public class UdpChatServer {
    private static final int MAX_PORT_RANGE_NUMBER = 8292;
    private static final int MIN_PORT_RANGE_NUMBER = 7181;
    private static final CopyOnWriteArrayList<Integer> inUseHostPorts = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<Integer> inUseMulticastPorts = new CopyOnWriteArrayList<>();
    public final int hostPort;
    /**
     * The phonebook of all connected clients and their public keys.
     */
    private final ConcurrentHashMap<String, PublicKey> phonebook = new ConcurrentHashMap<>();
    /**
     * The output streams of all connected clients.
     */
    private final ConcurrentHashMap<String, ObjectOutputStream> clientStreams = new ConcurrentHashMap<>();
    private final int multicastPort;
    /**
     * The secret aes key that is used to encrypt messages
     */
    private SecretKey currentGroupKey;
    private volatile boolean isRunning = true;

    /**
     * Create a new KDC server.
     *
     * @param autoStart     whether to start the server automatically
     * @param hostPort      the port to listen on
     * @param multicastPort the port to use for the multicast chat group
     */
    public UdpChatServer(boolean autoStart, int hostPort, int multicastPort) {
        this.hostPort = hostPort;
        this.multicastPort = multicastPort;
        inUseHostPorts.add(hostPort);
        inUseMulticastPorts.add(multicastPort);
        initKey();
        if (autoStart)
            new Thread(this::start, "UDP CHAT SERVER").start();
    }

    /**
     * Create a new KDC server and automatically assign the host and multicast port.
     *
     * @param autoStart whether to start the server automatically
     */
    public UdpChatServer(boolean autoStart) {
        this.hostPort = getFreeHostPort();
        this.multicastPort = getFreeMulticastPort();
        initKey();
        if (autoStart)
            new Thread(this::start, "UDP CHAT SERVER").start();
    }

    /**
     * Get a free host port.
     *
     * @return the free host port
     */
    private static int getFreeHostPort() {
        for (int i = MIN_PORT_RANGE_NUMBER; i <= MAX_PORT_RANGE_NUMBER; i++) {
            if (!inUseHostPorts.contains(i)) {
                inUseHostPorts.add(i);
                return i;
            }
        }
        throw new CommunicationException.NoPortAvailable("No free host port available");
    }

    /**
     * Get a free multicast port.
     *
     * @return the free multicast port
     */
    private static int getFreeMulticastPort() {
        for (int i = MIN_PORT_RANGE_NUMBER; i <= MAX_PORT_RANGE_NUMBER; i++) {
            if (!inUseMulticastPorts.contains(i)) {
                inUseMulticastPorts.add(i);
                return i;
            }
        }
        throw new CommunicationException.NoPortAvailable("No free multicast port available");
    }

    /**
     * Initialize the group key.
     */
    private void initKey() {
        try {
            generateNewGroupKey();
        } catch (GeneralSecurityException generalSecurityException) {
            System.err.println("Security error while generating key: " + generalSecurityException.getMessage());
        }
    }

    /**
     * Generate a new aes key for the group.
     *
     * @throws GeneralSecurityException if the key generation fails
     */
    private void generateNewGroupKey() throws GeneralSecurityException {
        KeyGenerator aesKeyGenerator = KeyGenerator.getInstance(CommunicationUtilities.symmetricKeyAlgorithm);
        aesKeyGenerator.init(CommunicationUtilities.AES_KEY_SIZE);
        currentGroupKey = aesKeyGenerator.generateKey();
    }

    /**
     * Start the server.
     */
    private void start() {
        System.out.println("KDC TCP Server started on port " + hostPort + " | UDP Multicast chat group port " + multicastPort);
        try (ServerSocket serverSocket = new ServerSocket(hostPort)) {
            while (isRunning) {
                Socket socket = serverSocket.accept();
                new Thread(new ClientHandler(socket, isRunning), "UDP CHAT SEVER").start();
            }
        } catch (IOException ioException) {
            System.err.println("Error starting client handler: " + ioException.getMessage());
            try {
                stop();
            } catch (IOException ignored) {
                System.err.println("Error stopping server");
            }
        }
    }

    /**
     * Stop the server.
     *
     * @throws IOException if the server fails to stop
     */
    public void stop() throws IOException {
        isRunning = false;
        Socket acceptAndCloseTheLastClient = new Socket(CommunicationUtilities.DEFAULT_HANDSHAKING_SERVER_IP, hostPort);
        acceptAndCloseTheLastClient.close();

        for (ObjectOutputStream objectOutputStream : clientStreams.values()) {
            try {
                objectOutputStream.writeObject(new ServerLeave("Chat closed"));
                objectOutputStream.close();
            } catch (IOException ignored) {
            }
        }
        clientStreams.clear();
        phonebook.clear();
        inUseHostPorts.remove((Object) hostPort);
        inUseMulticastPorts.remove((Object) multicastPort);
        System.out.println("TCP Server stopped");
    }

    /**
     * Broadcast the phonebook to all connected clients.
     */
    private synchronized void broadcastPhonebook() {
        PhonebookUpdate phonebookUpdate = new PhonebookUpdate(new HashMap<>(phonebook));

        for (ObjectOutputStream objectOutputStream : clientStreams.values()) {
            try {
                objectOutputStream.writeObject(phonebookUpdate);
                objectOutputStream.flush();
                objectOutputStream.reset();
            } catch (IOException ioException) {
                if (!ioException.getMessage().equals("Socket closed"))
                    System.err.println("Error: " + ioException.getMessage() + " | Skipped dead client during phonebook broadcast | May also be a send error");
            }
        }
    }

    /**
     * Rotate the aes key and broadcast it to all connected clients.
     *
     * @throws GeneralSecurityException if the key generation fails
     */
    private synchronized void rotateKeyAndBroadcast() throws GeneralSecurityException {
        generateNewGroupKey();
        System.out.println("KDC Server | Rotating keys for " + clientStreams.size() + " remaining clients");

        Cipher rsaCipher = Cipher.getInstance(CommunicationUtilities.rsaCipherTransformation);

        for (Map.Entry<String, ObjectOutputStream> entry : clientStreams.entrySet()) {
            String username = entry.getKey();
            PublicKey userPublicKey = phonebook.get(username);
            ObjectOutputStream objectOutputStream = entry.getValue();

            rsaCipher.init(Cipher.ENCRYPT_MODE, userPublicKey);
            byte[] encryptedKey = rsaCipher.doFinal(currentGroupKey.getEncoded());

            try {
                objectOutputStream.writeObject(new ServerWelcome(encryptedKey, multicastPort));
                objectOutputStream.flush();
                objectOutputStream.reset();
            } catch (IOException ioException) {
                if (!ioException.getMessage().equals("Socket closed"))
                    System.err.println("Error: " + ioException.getMessage() + " | Skipped dead client during phonebook broadcast | May also be a send error");
            }
        }
    }

    /**
     * Handles a new client connection.
     *
     * @author Flavio
     */
    private class ClientHandler implements Runnable {
        private final Socket socket;
        private final boolean isRunning;
        private String username;

        /**
         * Create a new ClientHandler.
         *
         * @param socket    the socket to handle
         * @param isRunning whether the server is still running
         */
        private ClientHandler(Socket socket, boolean isRunning) {
            this.socket = socket;
            this.isRunning = isRunning;
        }

        /**
         * Handle a new client connection.
         */
        @SuppressWarnings("InfiniteLoopStatement")
        @Override
        public void run() {
            if (!isRunning)
                return;

            try {
                ObjectOutputStream objectOutputStream = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream objectInputStream = new ObjectInputStream(socket.getInputStream());

                if (!(objectInputStream.readObject() instanceof ClientHandshake(
                        String username1, PublicKey rsaPublicKey
                )))
                    throw new CommunicationException("TCP Handshake failed: invalid message format");

                username = username1;
                if (phonebook.containsKey(username)) {
                    objectOutputStream.writeObject(new ServerLeave("Username already in use"));
                    throw new CommunicationException("TCP Handshake failed: username already in use");
                }

                phonebook.put(username, rsaPublicKey);
                clientStreams.put(username, objectOutputStream);
                System.out.println(username + " joined");

                Cipher rsaCipher = Cipher.getInstance(CommunicationUtilities.rsaCipherTransformation);
                rsaCipher.init(Cipher.ENCRYPT_MODE, rsaPublicKey);
                byte[] encryptedGroupKey = rsaCipher.doFinal(currentGroupKey.getEncoded());

                objectOutputStream.writeObject(new ServerWelcome(encryptedGroupKey, multicastPort));
                objectOutputStream.flush();

                broadcastPhonebook();

                while (true)
                    objectInputStream.readObject(); // Waits for client to disconnect
            } catch (EOFException | SocketException ignored) {
                System.out.println(username + " disconnected");
            } catch (IOException | GeneralSecurityException | ClassNotFoundException exception) {
                System.err.println("Error in handling client connection: " + exception.getMessage());
            } catch (CommunicationException communicationException) {
                System.err.println("Error during communication: " + communicationException.getMessage());
            } finally {
                if (username != null) {
                    try {
                        phonebook.remove(username);
                        ObjectOutputStream remove = clientStreams.remove(username);
                        if (remove != null)
                            remove.close();

                        broadcastPhonebook();

                        rotateKeyAndBroadcast();
                    } catch (GeneralSecurityException generalSecurityException) {
                        System.err.println("Security error while rotating keys: " + generalSecurityException.getMessage());
                    } catch (IOException ioException) {
                        System.err.println("Error closing client stream: " + ioException.getMessage());
                    }
                }
            }
        }
    }
}