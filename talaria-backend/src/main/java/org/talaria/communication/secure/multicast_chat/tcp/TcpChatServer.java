package main.java.org.talaria.communication.secure.multicast_chat.tcp;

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
import java.security.Signature;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The TCP KDC (Key Distribution Center) server.
 *
 * @author Flavio
 * @see TcpChatClient
 * @see TcpMulticastManager
 */
public class TcpChatServer {
    private static final int MAX_PORT_RANGE_NUMBER = 18292;
    private static final int MIN_PORT_RANGE_NUMBER = 17181;
    /**
     * The list of host ports that are currently in use.
     */
    private static final CopyOnWriteArrayList<Integer> inUseHostPorts = new CopyOnWriteArrayList<>();
    /**
     * The port of the server.
     */
    private final int hostPort;
    /**
     * The phonebook of all connected clients and their public keys.
     */
    private final ConcurrentHashMap<String, PublicKey> phonebook = new ConcurrentHashMap<>();
    /**
     * The output streams of all connected clients.
     */
    private final ConcurrentHashMap<String, ObjectOutputStream> clientStreams = new ConcurrentHashMap<>();
    /**
     * The multicast manager that broadcasts messages to all clients.
     */
    private final TcpMulticastManager multicast = new TcpMulticastManager();
    /**
     * The secret aes key that is used to encrypt messages
     */
    private SecretKey currentGroupKey;
    /**
     * Whether the server is running.
     */
    private volatile boolean isRunning = true;

    /**
     * Create a new KDC server.
     *
     * @param autoStart whether to start the server automatically
     * @param hostPort  the port to listen on
     */
    public TcpChatServer(boolean autoStart, int hostPort) {
        this.hostPort = hostPort;
        inUseHostPorts.add(hostPort);
        initKey();
        if (autoStart)
            new Thread(this::start, "TCP CHAT SEVER").start();
    }

    /**
     * Create a new KDC server and automatically assign the host port.
     *
     * @param autoStart whether to start the server automatically
     */
    public TcpChatServer(boolean autoStart) {
        this.hostPort = getFreeHostPort();
        initKey();
        if (autoStart)
            new Thread(this::start, "TCP CHAT SERVER").start();
    }

    /**
     * Get a free host port.
     *
     * @return the free host port
     */
    private static synchronized int getFreeHostPort() {
        for (int i = MIN_PORT_RANGE_NUMBER; i <= MAX_PORT_RANGE_NUMBER; i++) {
            if (!inUseHostPorts.contains(i)) {
                inUseHostPorts.add(i);
                return i;
            }
        }
        throw new CommunicationException.NoPortAvailable("No free port available");
    }

    /**
     * Send a message to a specific client.
     *
     * @param username the username of the client to send to
     * @param message  the message to send
     */
    private void sendMessage(String username, String message) {
        ObjectOutputStream objectOutputStream = clientStreams.get(username);
        if (objectOutputStream == null)
            return;
        try {
            objectOutputStream.writeObject(new ClientChatMessage(CommunicationUtilities.aesEncrypt(currentGroupKey, message.getBytes())));
            objectOutputStream.flush();
        } catch (IOException | GeneralSecurityException exception) {
            System.err.println("Send error: " + exception.getMessage());
        }
    }

    /**
     * Send a message to all connected clients.
     *
     * @param message the message to send
     */
    public void sendMessage(String message) {
        Iterator<String> iterator = clientStreams.keys().asIterator();

        while (iterator.hasNext()) {
            String username = iterator.next();
            sendMessage(username, message);
        }
    }

    /**
     * Initialize the group key.
     */
    private void initKey() {
        try {
            generateNewGroupKey();
        } catch (GeneralSecurityException generalSecurityException) {
            System.err.println("Key generation failed: " + generalSecurityException.getMessage());
        }
    }

    /**
     * Start the server.
     */
    private void start() {
        System.out.println("KDC TCP Server started on port " + hostPort);
        try (ServerSocket serverSocket = new ServerSocket(hostPort)) {
            while (isRunning) {
                Socket accepted = serverSocket.accept();
                new Thread(new ClientHandler(accepted), "TCP CHAT SERVER").start();
            }
        } catch (IOException ioException) {
            System.err.println("Server error: " + ioException.getMessage());
        }
    }

    /**
     * Stop the server.
     *
     * @throws IOException if an I/O error occurs
     */
    public void stop() throws IOException {
        isRunning = false;
        Socket socket = new Socket(CommunicationUtilities.DEFAULT_HANDSHAKING_SERVER_IP, hostPort);
        socket.close();

        multicast.broadcast(new ServerLeave("Chat closed"));
        for (ObjectOutputStream objectOutputStream : clientStreams.values()) {
            try {
                objectOutputStream.close();
            } catch (IOException ignored) {
            }
        }
        clientStreams.clear();
        phonebook.clear();
        inUseHostPorts.remove((Object) hostPort);
        System.out.println("TCP Server stopped");
    }

    /**
     * Generate a new AES key.
     *
     * @throws GeneralSecurityException if the key generation fails
     */
    private void generateNewGroupKey() throws GeneralSecurityException {
        KeyGenerator aeskeyGenerator = KeyGenerator.getInstance(CommunicationUtilities.symmetricKeyAlgorithm);
        aeskeyGenerator.init(CommunicationUtilities.AES_KEY_SIZE);
        currentGroupKey = aeskeyGenerator.generateKey();
    }

    /**
     * Encrypt the current group key for one client and send ServerWelcome.
     */
    private void sendGroupKey(String username, ObjectOutputStream objectOutputStream) throws GeneralSecurityException, IOException {
        PublicKey publicKey = phonebook.get(username);
        Cipher rsaCypher = Cipher.getInstance(CommunicationUtilities.rsaCipherTransformation);
        rsaCypher.init(Cipher.ENCRYPT_MODE, publicKey);
        byte[] encryptedKey = rsaCypher.doFinal(currentGroupKey.getEncoded());
        objectOutputStream.writeObject(new ServerWelcome(encryptedKey));
        objectOutputStream.flush();
        objectOutputStream.reset();
    }

    /**
     * Broadcast the phonebook to everyone.
     */
    private synchronized void broadcastPhonebook() {
        PhonebookUpdate phonebookUpdate = new PhonebookUpdate(new HashMap<>(phonebook));
        multicast.broadcast(phonebookUpdate);
    }

    /**
     * Generate a fresh key and deliver it individually to each remaining client.
     */
    private synchronized void rotateKeyAndBroadcast() throws GeneralSecurityException {
        generateNewGroupKey();
        System.out.println("Rotating key for " + clientStreams.size() + " clients");
        for (Map.Entry<String, ObjectOutputStream> entry : clientStreams.entrySet()) {
            try {
                sendGroupKey(entry.getKey(), entry.getValue());
            } catch (IOException ioException) {
                System.err.println("Failed to deliver new key to " + entry.getKey());
            }
        }
    }

    /**
     * The thread that handles a single client connection.
     */
    private class ClientHandler implements Runnable {
        private final Socket socket;
        private String username;

        /**
         * Create a new ClientHandler.
         *
         * @param socket the socket to handle
         */
        private ClientHandler(Socket socket) {
            this.socket = socket;
        }

        /**
         * Handle a new client connection.
         */
        @Override
        public void run() {
            if (!isRunning)
                return;

            try {
                ObjectOutputStream objectOutputStream = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream objectInputStream = new ObjectInputStream(socket.getInputStream());

                if (!(objectInputStream.readObject() instanceof ClientHandshake(
                        String usernameInput, PublicKey publicKey
                )))
                    throw new CommunicationException("Handshake failed: bad format");

                username = usernameInput;
                if (phonebook.containsKey(username)) {
                    objectOutputStream.writeObject(new ServerLeave("Username already in use"));
                    return;
                }

                phonebook.put(username, publicKey);
                clientStreams.put(username, objectOutputStream);
                multicast.subscribe(username, objectOutputStream);
                System.out.println(username + " joined");

                sendGroupKey(username, objectOutputStream);

                broadcastPhonebook();

                while (!socket.isClosed()) {
                    Object message = objectInputStream.readObject();

                    if (message instanceof ClientChatMessage(byte[] payload)) {
                        byte[] plainMessage = CommunicationUtilities.aesDecrypt(currentGroupKey, payload);
                        if (!(CommunicationUtilities.bytesToObject(plainMessage) instanceof SecureChatMessage(
                                String senderUsername, String messageText, long timestamp, byte[] rsaSignature
                        )))
                            continue;

                        if (Math.abs(System.currentTimeMillis() - timestamp) > CommunicationUtilities.MAX_MESSAGE_AGE_MS) {
                            System.err.println("Rejected expired message from " + username);
                            continue;
                        }

                        PublicKey senderKey = phonebook.get(senderUsername);
                        if (senderKey == null) continue;
                        Signature signature = Signature.getInstance(CommunicationUtilities.publicSignature);
                        signature.initVerify(senderKey);
                        signature.update((messageText + timestamp).getBytes());
                        if (!signature.verify(rsaSignature)) {
                            System.err.println("Bad signature from " + username);
                            continue;
                        }

                        multicast.broadcast(new ClientChatMessage(payload), username);
                    }
                }

            } catch (EOFException | SocketException ignored) {
                System.out.println((username != null ? username : "[ERROR] unknown user") + " disconnected");
            } catch (IOException | ClassNotFoundException | GeneralSecurityException exception) {
                System.err.println("Client error: " + exception.getMessage());
            } catch (CommunicationException ce) {
                System.err.println("Protocol error: " + ce.getMessage());
            } finally {
                if (username != null) {
                    phonebook.remove(username);
                    ObjectOutputStream removed = clientStreams.remove(username);
                    multicast.unsubscribe(username);
                    if (removed != null) try {
                        removed.close();
                    } catch (IOException ignored) {
                    }
                    try {
                        socket.close();
                    } catch (IOException ignored) {
                    }

                    broadcastPhonebook();
                    try {
                        rotateKeyAndBroadcast();
                    } catch (GeneralSecurityException generalSecurityException) {
                        System.err.println("Key rotation failed: " + generalSecurityException.getMessage());
                    }
                }
            }
        }
    }
}