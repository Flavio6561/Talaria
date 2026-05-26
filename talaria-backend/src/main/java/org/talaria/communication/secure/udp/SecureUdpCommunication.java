package main.java.org.talaria.communication.secure.udp;

import main.java.org.talaria.communication.base.udp.UdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.net.SocketException;
import java.security.GeneralSecurityException;

import static main.java.org.talaria.communication.CommunicationUtilities.aesDecrypt;
import static main.java.org.talaria.communication.CommunicationUtilities.aesEncrypt;

/**
 * UdpCommunication but secure.
 *
 * @author Flavio
 * @see UdpCommunication
 */
public class SecureUdpCommunication extends UdpCommunication {
    /**
     * The secret key to use for encryption.
     */
    private final SecretKey aesSecretKey;

    /**
     * UdpCommunication but secure.
     *
     * @param aesSecretKey the secret key to use for encryption
     * @see UdpCommunication#UdpCommunication(int)
     */
    public SecureUdpCommunication(SecretKey aesSecretKey, int defaultReceivePort) throws SocketException {
        this.aesSecretKey = aesSecretKey;
        super(defaultReceivePort);
    }

    /**
     * UdpCommunication but secure.
     *
     * @param aesSecretKey the secret key to use for encryption
     * @see UdpCommunication#UdpCommunication(int, String, int)
     */
    public SecureUdpCommunication(SecretKey aesSecretKey, int defaultReceivePort, String defaultSendHost, int defaultSendPort) throws SocketException {
        this.aesSecretKey = aesSecretKey;
        super(defaultReceivePort, defaultSendHost, defaultSendPort);
    }

    /**
     * send(String, String, int) but secure.
     *
     * @see UdpCommunication#send(String, String, int)
     */
    @Override
    public void send(String message, String host, int port) throws IOException, GeneralSecurityException, InterruptedException {
        send(message.getBytes(), host, port);
    }

    /**
     * send(byte[], String, int) but secure.
     *
     * @see UdpCommunication#send(byte[], String, int)
     */
    @Override
    public void send(byte[] bytes, String host, int port) throws IOException, GeneralSecurityException, InterruptedException {
        byte[] encrypt = aesEncrypt(aesSecretKey, bytes);
        super.send(encrypt, host, port);
    }

    /**
     * send(String) but secure.
     *
     * @see UdpCommunication#send(String)
     */
    @Override
    public void send(String message) throws IOException, CommunicationException.HostAddressNotSet, CommunicationException.SendPortNotSet, GeneralSecurityException, InterruptedException {
        send(message.getBytes());
    }

    /**
     * send(byte[]) but secure.
     *
     * @see UdpCommunication#send(byte[])
     */
    @Override
    public void send(byte[] bytes) throws IOException, CommunicationException.HostAddressNotSet, CommunicationException.SendPortNotSet, GeneralSecurityException, InterruptedException {
        byte[] encrypt = aesEncrypt(aesSecretKey, bytes);
        super.send(encrypt);
    }

    /**
     * receiveMessage() but secure.
     *
     * @see UdpCommunication#receiveMessage()
     */
    @Override
    public String receiveMessage() throws IOException, CommunicationException.ReceivePortNotSet, GeneralSecurityException {
        return new String(receiveBytes());
    }

    /**
     * receiveBytes() but secure.
     *
     * @see UdpCommunication#receiveBytes()
     */
    @Override
    public byte[] receiveBytes() throws IOException, CommunicationException.ReceivePortNotSet, GeneralSecurityException {
        byte[] bytes = super.receiveBytes();
        return aesDecrypt(aesSecretKey, bytes);
    }

    /**
     * receiveMessage(int receivePort) but secure.
     *
     * @see UdpCommunication#receiveMessage(int)
     */
    @Override
    public String receiveMessage(int receivePort) throws IOException, GeneralSecurityException, CommunicationException.ReceivePortNotSet {
        return new String(receiveBytes(receivePort));
    }

    /**
     * receiveBytes(int receivePort) but secure.
     *
     * @see UdpCommunication#receiveBytes(int)
     */
    @Override
    public byte[] receiveBytes(int receivePort) throws IOException, GeneralSecurityException, CommunicationException.ReceivePortNotSet {
        byte[] bytes = super.receiveBytes(receivePort);
        return aesDecrypt(aesSecretKey, bytes);
    }
}