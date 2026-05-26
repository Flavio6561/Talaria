package main.java.org.talaria.communication.base.tcp;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.util.Scanner;

/**
 * Create a TCP client communication channel. Can be used to send and receive in TCP mode.
 *
 * @author Flavio
 * @see ServerTcpCommunication
 */
public class TcpCommunication implements AutoCloseable {
    private final Socket socket;
    private final PrintWriter printWriter;
    private final Scanner scanner;

    /**
     * Create a TCP communication channel.
     *
     * @param host the host to connect to
     * @param port the port to connect to
     * @throws IOException if failed to create the socket
     */
    public TcpCommunication(String host, int port) throws IOException {
        socket = new Socket(host, port);
        socket.setSoTimeout(CommunicationUtilities.DEFAULT_SOCKET_TIMEOUT_MS);
        printWriter = new PrintWriter(socket.getOutputStream(), true);
        scanner = new Scanner(socket.getInputStream());
    }

    /**
     * Create a TCP communication channel.
     *
     * @param socket the socket to use
     * @throws IOException if failed to create the socket
     */
    public TcpCommunication(Socket socket) throws IOException {
        this.socket = socket;
        socket.setSoTimeout(CommunicationUtilities.DEFAULT_SOCKET_TIMEOUT_MS);
        printWriter = new PrintWriter(socket.getOutputStream(), true);
        scanner = new Scanner(socket.getInputStream());
    }

    /**
     * Send a message to the connected host.
     *
     * @param message the message to send
     * @throws IOException              if failed to send
     * @throws GeneralSecurityException if failed to encrypt the message
     */
    public void send(String message) throws IOException, GeneralSecurityException {
        printWriter.println(message);
    }

    /**
     * Send a byte array to the connected host.
     *
     * @param bytes the byte array to send
     * @throws IOException              if failed to send
     * @throws GeneralSecurityException if failed to encrypt the message
     */
    public void send(byte[] bytes) throws IOException, GeneralSecurityException {
        byte[] lengthHeader = ByteBuffer.allocate(4).putInt(bytes.length).array();
        socket.getOutputStream().write(lengthHeader);
        socket.getOutputStream().write(bytes);
        socket.getOutputStream().flush();
    }

    /**
     * Receive a message from the connected host.
     *
     * @return the message received
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     */
    public String receiveMessage() throws IOException, GeneralSecurityException, CommunicationException {
        return scanner.nextLine();
    }

    /**
     * Receive a byte array from the connected host.
     *
     * @return the byte array received
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     * @throws CommunicationException   if the message is not in the correct format
     */
    public byte[] receiveBytes() throws IOException, GeneralSecurityException, CommunicationException {
        byte[] lengthHeader = new byte[4];
        int read = socket.getInputStream().readNBytes(lengthHeader, 0, 4);
        if (read < 4)
            throw new CommunicationException("An error occurred while receiving the message");

        int length = ByteBuffer.wrap(lengthHeader).getInt();
        return socket.getInputStream().readNBytes(length);
    }

    @Override
    public void close() throws IOException {
        if (!socket.isClosed())
            socket.close();
        printWriter.close();
        scanner.close();
    }
}