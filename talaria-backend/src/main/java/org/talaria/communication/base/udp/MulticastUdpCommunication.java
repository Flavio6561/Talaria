package main.java.org.talaria.communication.base.udp;

import main.java.org.talaria.communication.CommunicationUtilities;
import main.java.org.talaria.communication.secure.udp.SecureUdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import java.io.IOException;
import java.net.*;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/**
 * Create a multicast UDP communication channel. Can be used to send and receive in multicast mode.
 *
 * @author Flavio
 * @see SecureUdpCommunication
 * @see UdpCommunication
 */
public class MulticastUdpCommunication implements AutoCloseable {
    private final NetworkInterface networkInterface = CommunicationUtilities.NETWORK_INTERFACE;
    private MulticastSocket multicastSocket;
    private InetSocketAddress inetSocketAddress;
    private int defaultReceivePort;
    private String defaultSendHost;
    private int defaultSendPort;

    /**
     * Create a UDP multicast communication channel.
     *
     * @param multicastGroupIp   the multicast group ip
     * @param defaultReceivePort the default port to receive from
     * @throws IOException if failed to create the socket
     */
    public MulticastUdpCommunication(String multicastGroupIp, int defaultReceivePort) throws IOException {
        setDefaultReceiveGroupAndPort(multicastGroupIp, defaultReceivePort);
    }

    /**
     * Create a UDP multicast communication channel.
     *
     * @param multicastGroupIp   the multicast group ip
     * @param defaultReceivePort the default port to receive from
     * @param defaultSendHost    the default host to send to
     * @param defaultSendPort    the default port to send to
     * @throws IOException if failed to create the socket
     */
    public MulticastUdpCommunication(String multicastGroupIp, int defaultReceivePort, String defaultSendHost, int defaultSendPort) throws IOException {
        this.defaultSendHost = defaultSendHost;
        this.defaultSendPort = defaultSendPort;
        setDefaultReceiveGroupAndPort(multicastGroupIp, defaultReceivePort);
    }

    /**
     * Send a message to a specific host and port.
     *
     * @param message the message to send
     * @param host    the host to send to
     * @param port    the port to send to
     * @throws IOException              if failed to send
     * @throws GeneralSecurityException if failed to encrypt the message
     */
    public void send(String message, String host, int port) throws IOException, GeneralSecurityException {
        byte[] sendBuffer = message.getBytes();
        DatagramPacket datagramPacket = new DatagramPacket(sendBuffer, sendBuffer.length, InetAddress.getByName(host), port);
        multicastSocket.send(datagramPacket);
    }

    /**
     * Send a byte array to a specific host and port.
     *
     * @param bytes the byte array to send
     * @param host  the host to send to
     * @param port  the port to send to
     * @throws IOException              if failed to send
     * @throws GeneralSecurityException if failed to encrypt the message
     */
    public void send(byte[] bytes, String host, int port) throws IOException, GeneralSecurityException {
        DatagramPacket datagramPacket = new DatagramPacket(bytes, bytes.length, InetAddress.getByName(host), port);
        multicastSocket.send(datagramPacket);
    }

    /**
     * Send a message to the default host and port.
     *
     * @param message the message to send
     * @throws IOException                              if failed to send
     * @throws CommunicationException.HostAddressNotSet if the default send host is not set
     * @throws CommunicationException.SendPortNotSet    if the default send port is not set
     * @throws GeneralSecurityException                 if failed to encrypt the message
     */
    public void send(String message) throws IOException, CommunicationException.HostAddressNotSet, CommunicationException.SendPortNotSet, GeneralSecurityException {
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
     */
    public void send(byte[] bytes) throws IOException, CommunicationException.HostAddressNotSet, CommunicationException.SendPortNotSet, GeneralSecurityException {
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
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     */
    public String receiveMessage() throws IOException, GeneralSecurityException {
        byte[] receiveBuffer = new byte[CommunicationUtilities.MAX_PACKET_SIZE];
        DatagramPacket datagramPacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);
        multicastSocket.receive(datagramPacket);
        return new String(datagramPacket.getData(), datagramPacket.getOffset(), datagramPacket.getLength());
    }

    /**
     * Receive a byte array from the default receive port.
     *
     * @return the byte array received
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     */
    public byte[] receiveBytes() throws IOException, GeneralSecurityException {
        byte[] receiveBuffer = new byte[CommunicationUtilities.MAX_PACKET_SIZE];
        DatagramPacket datagramPacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);
        multicastSocket.receive(datagramPacket);
        return Arrays.copyOfRange(datagramPacket.getData(), datagramPacket.getOffset(), datagramPacket.getLength());
    }

    /**
     * Receive a message from a specific group ip and port.
     *
     * @param receiveGroupIp the ip of the group to receive from
     * @param receivePort    the port to receive from
     * @return the message received
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     */
    public String receiveMessage(String receiveGroupIp, int receivePort) throws IOException, GeneralSecurityException {
        if (receivePort == defaultReceivePort)
            return receiveMessage();
        try (MulticastUdpCommunication multicastUdpCommunication = new MulticastUdpCommunication(receiveGroupIp, receivePort)) {
            return multicastUdpCommunication.receiveMessage();
        }
    }

    /**
     * Receive a byte array from a specific group ip and port.
     *
     * @param receiveGroupIp the ip of the group to receive from
     * @param receivePort    the port to receive from
     * @return the byte array received
     * @throws IOException              if failed to receive
     * @throws GeneralSecurityException if failed to decrypt the message
     */
    public byte[] receiveBytes(String receiveGroupIp, int receivePort) throws IOException, GeneralSecurityException {
        if (receivePort == defaultReceivePort)
            return receiveBytes();
        try (MulticastUdpCommunication multicastUdpCommunication = new MulticastUdpCommunication(receiveGroupIp, receivePort)) {
            return multicastUdpCommunication.receiveBytes();
        }
    }

    /**
     * Set the default receive group and port.
     *
     * @param multicastGroupIp the ip of the group to receive from
     * @param port             the port to receive from
     * @throws IOException if failed to create the socket
     */
    private void setDefaultReceiveGroupAndPort(String multicastGroupIp, int port) throws IOException {
        multicastSocket = new MulticastSocket(defaultReceivePort = port);
        multicastSocket.setSoTimeout(CommunicationUtilities.DEFAULT_SOCKET_TIMEOUT_MS);
        inetSocketAddress = new InetSocketAddress(InetAddress.getByName(multicastGroupIp), defaultReceivePort);
        multicastSocket.joinGroup(inetSocketAddress, networkInterface);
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
    public void close() throws IOException {
        multicastSocket.leaveGroup(inetSocketAddress, networkInterface);
        if (!multicastSocket.isClosed())
            multicastSocket.close();
    }
}