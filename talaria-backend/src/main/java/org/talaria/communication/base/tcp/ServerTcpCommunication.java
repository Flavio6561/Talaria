package main.java.org.talaria.communication.base.tcp;

import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.net.ServerSocket;
import java.security.GeneralSecurityException;
import java.util.ArrayList;

/**
 * Create multiple TCP communication channels. Can be used to send and receive in TCP mode.
 *
 * @author Flavio
 * @see TcpCommunication
 */
public class ServerTcpCommunication implements AutoCloseable {
    private final ArrayList<TcpCommunication> tcpCommunications = new ArrayList<>();

    /**
     * Create TCP server communication channels.
     *
     * @param numberOfClients the number of clients to create
     * @param port            the port to listen to
     * @throws IOException if failed to create the socket
     */
    public ServerTcpCommunication(int numberOfClients, int port) throws IOException {
        if (numberOfClients < 1)
            throw new IllegalArgumentException("numberOfClients must be greater than 0");
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            while (numberOfClients-- > 0)
                tcpCommunications.add(new TcpCommunication(serverSocket.accept()));
        }
    }

    /**
     * Send a message to all connected hosts.
     *
     * @param message the message to send
     */
    public void send(String message) throws IOException, GeneralSecurityException {
        for (TcpCommunication tcpCommunication : tcpCommunications)
            tcpCommunication.send(message);
    }

    /**
     * Send a byte array to all connected hosts.
     *
     * @param bytes the byte array to send
     * @throws IOException if failed to send
     */
    public void send(byte[] bytes) throws IOException, GeneralSecurityException {
        for (TcpCommunication tcpCommunication : tcpCommunications)
            tcpCommunication.send(bytes);
    }

    /**
     * Receive messages from all connected hosts.
     *
     * @return the messages received
     */
    public ArrayList<String> receiveMessageArrayList() throws IOException, GeneralSecurityException, CommunicationException {
        ArrayList<String> messages = new ArrayList<>();
        for (TcpCommunication tcpCommunication : tcpCommunications)
            messages.add(tcpCommunication.receiveMessage());
        return messages;
    }

    /**
     * Receive a message from the single connected host.
     *
     * @return the message received
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     * @throws CommunicationException   if there is more than one client connected
     */
    public String receiveMessage() throws IOException, GeneralSecurityException, CommunicationException {
        hasOneClientConnected();
        return receiveMessageArrayList().getFirst();
    }

    /**
     * Receive the byte array from all connected hosts.
     *
     * @return the byte arrays received
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     * @throws CommunicationException   if there is no client connected
     */
    public ArrayList<byte[]> receiveBytesArrayList() throws IOException, GeneralSecurityException, CommunicationException {
        ArrayList<byte[]> bytes = new ArrayList<>();
        for (TcpCommunication tcpCommunication : tcpCommunications)
            bytes.add(tcpCommunication.receiveBytes());
        return bytes;
    }

    /**
     * Receive the byte array from the single connected host.
     *
     * @return the byte array received
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     * @throws CommunicationException   if there is more than one client connected
     */
    public byte[] receiveBytes() throws IOException, GeneralSecurityException, CommunicationException {
        hasOneClientConnected();
        return receiveBytesArrayList().getFirst();
    }

    protected void hasOneClientConnected() throws CommunicationException {
        if (tcpCommunications.size() != 1)
            throw new CommunicationException("This method can only be used with a single client connected");
    }

    @Override
    public void close() throws IOException {
        for (TcpCommunication tcpCommunication : tcpCommunications)
            tcpCommunication.close();
    }
}