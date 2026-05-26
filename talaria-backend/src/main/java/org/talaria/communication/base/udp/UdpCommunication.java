package main.java.org.talaria.communication.base.udp;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.secure.udp.SecureUdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/**
 * Create a UDP communication channel. Can be used to send either in unicast or multicast mode but only to receive in unicast mode.
 *
 * @author Flavio
 * @see SecureUdpCommunication
 * @see MulticastUdpCommunication
 */
public class UdpCommunication implements AutoCloseable {
    private DatagramSocket datagramSocket;
    private int defaultReceivePort;
    private String defaultSendHost;
    private int defaultSendPort;

    /**
     * Create a UDP communication channel. Also define the default receive port.
     *
     * @param defaultReceivePort the default port to receive from
     * @throws SocketException if failed to create the socket
     */
    public UdpCommunication(int defaultReceivePort) throws SocketException {
        setDefaultReceivePort(defaultReceivePort);
    }

    /**
     * Create a UDP communication channel. Also define the default receive port and default send host and port.
     *
     * @param defaultReceivePort the default port to receive from
     * @param defaultSendHost    the default host to send to
     * @param defaultSendPort    the default port to send to
     * @throws SocketException if failed to create the socket
     */
    public UdpCommunication(int defaultReceivePort, String defaultSendHost, int defaultSendPort) throws SocketException {
        this.defaultSendHost = defaultSendHost;
        this.defaultSendPort = defaultSendPort;
        setDefaultReceivePort(defaultReceivePort);
    }

    /**
     * Send a message to a specific host and port.
     *
     * @param message the message to send
     * @param host    the host to send to
     * @param port    the port to send to
     * @throws IOException              if failed to send
     * @throws GeneralSecurityException if failed to encrypt the message
     * @throws InterruptedException     if the thread gets interrupted
     */
    public void send(String message, String host, int port) throws IOException, GeneralSecurityException, InterruptedException {
        byte[] sendBuffer = message.getBytes();
        DatagramPacket datagramPacket = new DatagramPacket(sendBuffer, sendBuffer.length, InetAddress.getByName(host), port);
        Thread.sleep(CommunicationUtilities.DEFAULT_WAIT_SERVER_TIME_MS);
        datagramSocket.send(datagramPacket);
    }

    /**
     * Send a byte array to a specific host and port.
     *
     * @param bytes the byte array to send
     * @param host  the host to send to
     * @param port  the port to send to
     * @throws IOException              if failed to send
     * @throws GeneralSecurityException if failed to encrypt the message
     * @throws InterruptedException     if the thread gets interrupted
     */
    public void send(byte[] bytes, String host, int port) throws IOException, GeneralSecurityException, InterruptedException {
        DatagramPacket datagramPacket = new DatagramPacket(bytes, bytes.length, InetAddress.getByName(host), port);
        Thread.sleep(CommunicationUtilities.DEFAULT_WAIT_SERVER_TIME_MS);
        datagramSocket.send(datagramPacket);
    }

    /**
     * Send a message to the default host and port.
     *
     * @param message the message to send
     * @throws IOException                              if failed to send
     * @throws CommunicationException.HostAddressNotSet if the default send host is not set
     * @throws CommunicationException.SendPortNotSet    if the default send port is not set
     * @throws GeneralSecurityException                 if failed to encrypt the message
     * @throws InterruptedException                     if the thread gets interrupted
     */
    public void send(String message) throws IOException, CommunicationException.HostAddressNotSet, CommunicationException.SendPortNotSet, GeneralSecurityException, InterruptedException {
        if (defaultSendHost == null)
            throw new CommunicationException.HostAddressNotSet();
        if (defaultSendPort == 0)
            throw new CommunicationException.SendPortNotSet();

        send(message, defaultSendHost, defaultSendPort);
    }

    /**
     * Send a byte array to the default host and port.
     *
     * @param bytes the byte array to send
     * @throws IOException                              if failed to send
     * @throws CommunicationException.HostAddressNotSet if the default send host is not set
     * @throws CommunicationException.SendPortNotSet    if the default send port is not set
     * @throws GeneralSecurityException                 if failed to encrypt the message
     * @throws InterruptedException                     if the thread gets interrupted
     */
    public void send(byte[] bytes) throws IOException, CommunicationException.HostAddressNotSet, CommunicationException.SendPortNotSet, GeneralSecurityException, InterruptedException {
        if (defaultSendHost == null)
            throw new CommunicationException.HostAddressNotSet();
        if (defaultSendPort == 0)
            throw new CommunicationException.SendPortNotSet();

        send(bytes, defaultSendHost, defaultSendPort);
    }

    /**
     * Receive a message from the default receive port.
     *
     * @return the message received
     * @throws IOException                              if failed to receive
     * @throws CommunicationException.ReceivePortNotSet if the default receive port is not set
     * @throws GeneralSecurityException                 if failed to decrypt the message
     */
    public String receiveMessage() throws IOException, CommunicationException.ReceivePortNotSet, GeneralSecurityException {
        if (defaultReceivePort == 0)
            throw new CommunicationException.ReceivePortNotSet();

        byte[] receiveBuffer = new byte[CommunicationUtilities.MAX_PACKET_SIZE];
        DatagramPacket datagramPacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);
        datagramSocket.receive(datagramPacket);
        return new String(datagramPacket.getData(), datagramPacket.getOffset(), datagramPacket.getLength());
    }

    /**
     * Receive a byte array from the default receive port.
     *
     * @return the byte array received
     * @throws IOException                              if failed to receive
     * @throws CommunicationException.ReceivePortNotSet if the default receive port is not set
     * @throws GeneralSecurityException                 if failed to decrypt the message
     */
    public byte[] receiveBytes() throws IOException, CommunicationException.ReceivePortNotSet, GeneralSecurityException {
        if (defaultReceivePort == 0)
            throw new CommunicationException.ReceivePortNotSet();

        byte[] receiveBuffer = new byte[CommunicationUtilities.MAX_PACKET_SIZE];
        DatagramPacket datagramPacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);
        datagramSocket.receive(datagramPacket);
        return Arrays.copyOfRange(datagramPacket.getData(), datagramPacket.getOffset(), datagramPacket.getLength());
    }

    /**
     * Receive a message from a specific port.
     *
     * @param receivePort the port to receive from
     * @return the message received
     * @throws IOException                              if failed to receive
     * @throws GeneralSecurityException                 if failed to decrypt the message
     * @throws CommunicationException.ReceivePortNotSet if the receive port is not set
     */
    public String receiveMessage(int receivePort) throws IOException, GeneralSecurityException, CommunicationException.ReceivePortNotSet {
        if (receivePort == defaultReceivePort)
            return receiveMessage();
        try (UdpCommunication udpCommunication = new UdpCommunication(receivePort)) {
            return udpCommunication.receiveMessage();
        }
    }

    /**
     * Receive a byte array from a specific port.
     *
     * @param receivePort the port to receive from
     * @return the byte array received
     * @throws IOException                              if failed to receive
     * @throws GeneralSecurityException                 if failed to decrypt the message
     * @throws CommunicationException.ReceivePortNotSet if the receive port is not set
     */
    public byte[] receiveBytes(int receivePort) throws IOException, GeneralSecurityException, CommunicationException.ReceivePortNotSet {
        if (receivePort == defaultReceivePort)
            return receiveBytes();
        try (UdpCommunication udpCommunication = new UdpCommunication(receivePort)) {
            return udpCommunication.receiveBytes();
        }
    }

    /**
     * Set the default receive port.
     *
     * @param port the port to receive from
     */
    private void setDefaultReceivePort(int port) throws SocketException {
        datagramSocket = new DatagramSocket(defaultReceivePort = port);
        datagramSocket.setSoTimeout(CommunicationUtilities.DEFAULT_SOCKET_TIMEOUT_MS);
    }

    /**
     * Set the default send host and port.
     *
     * @param host the host to send to
     * @param port the port to send to
     */
    public void setDefaultSendConnection(String host, int port) {
        defaultSendHost = host;
        defaultSendPort = port;
    }

    @Override
    public void close() {
        if (!datagramSocket.isClosed())
            datagramSocket.close();
    }
}