package main.java.org.talaria.communication.secure.udp;

import main.java.org.talaria.communication.base.udp.MulticastUdpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.security.GeneralSecurityException;

import static main.java.org.talaria.communication.CommunicationUtilities.aesDecrypt;
import static main.java.org.talaria.communication.CommunicationUtilities.aesEncrypt;

/**
 * MulticastUdpCommunication but secure.
 *
 * @author Flavio
 * @see MulticastUdpCommunication
 */
public class SecureMulticastUdpCommunication extends MulticastUdpCommunication {
    /**
     * The secret key to use for encryption.
     */
    private final SecretKey aesSecretKey;

    /**
     * MulticastUdpCommunication but secure.
     *
     * @param aesSecretKey the secret key to use for encryption
     * @see MulticastUdpCommunication#MulticastUdpCommunication(String, int)
     */
    public SecureMulticastUdpCommunication(SecretKey aesSecretKey, String multicastGroupIp, int defaultReceivePort) throws IOException {
        this.aesSecretKey = aesSecretKey;
        super(multicastGroupIp, defaultReceivePort);
    }

    /**
     * MulticastUdpCommunication but secure.
     *
     * @param aesSecretKey the secret key to use for encryption
     * @see MulticastUdpCommunication#MulticastUdpCommunication(String, int, String, int)
     */
    public SecureMulticastUdpCommunication(SecretKey aesSecretKey, String multicastGroupIp, int defaultReceivePort, String defaultSendHost, int defaultSendPort) throws IOException {
        this.aesSecretKey = aesSecretKey;
        super(multicastGroupIp, defaultReceivePort, defaultSendHost, defaultSendPort);
    }

    /**
     * send(String, String, int) but secure.
     *
     * @see MulticastUdpCommunication#send(String, String, int)
     */
    @Override
    public void send(String message, String host, int port) throws IOException, GeneralSecurityException {
        send(message.getBytes(), host, port);
    }

    /**
     * send(byte[], String, int) but secure.
     *
     * @see MulticastUdpCommunication#send(byte[], String, int)
     */
    @Override
    public void send(byte[] bytes, String host, int port) throws IOException, GeneralSecurityException {
        byte[] encrypt = aesEncrypt(aesSecretKey, bytes);
        super.send(encrypt, host, port);
    }

    /**
     * send(String) but secure.
     *
     * @see MulticastUdpCommunication#send(String)
     */
    @Override
    public void send(String message) throws IOException, CommunicationException.HostAddressNotSet, CommunicationException.SendPortNotSet, GeneralSecurityException {
        send(message.getBytes());
    }

    /**
     * send(byte[]) but secure.
     *
     * @see MulticastUdpCommunication#send(byte[])
     */
    @Override
    public void send(byte[] bytes) throws IOException, CommunicationException.HostAddressNotSet, CommunicationException.SendPortNotSet, GeneralSecurityException {
        byte[] encrypt = aesEncrypt(aesSecretKey, bytes);
        super.send(encrypt);
    }

    /**
     * receiveMessage() but secure.
     *
     * @see MulticastUdpCommunication#receiveMessage()
     */
    @Override
    public String receiveMessage() throws IOException, GeneralSecurityException {
        return new String(receiveBytes());
    }

    /**
     * receiveBytes() but secure.
     *
     * @see MulticastUdpCommunication#receiveBytes()
     */
    @Override
    public byte[] receiveBytes() throws IOException, GeneralSecurityException {
        byte[] bytes = super.receiveBytes();
        return aesDecrypt(aesSecretKey, bytes);
    }

    /**
     * receiveMessage(int receivePort) but secure.
     *
     * @see MulticastUdpCommunication#receiveMessage(String, int)
     */
    @Override
    public String receiveMessage(String receiveGroupIp, int receivePort) throws IOException, GeneralSecurityException {
        return new String(receiveBytes(receiveGroupIp, receivePort));
    }

    /**
     * receiveBytes(int receivePort) but secure.
     *
     * @see MulticastUdpCommunication#receiveBytes(String, int)
     */
    @Override
    public byte[] receiveBytes(String receiveGroupIp, int receivePort) throws IOException, GeneralSecurityException {
        byte[] bytes = super.receiveBytes(receiveGroupIp, receivePort);
        return aesDecrypt(aesSecretKey, bytes);
    }
}