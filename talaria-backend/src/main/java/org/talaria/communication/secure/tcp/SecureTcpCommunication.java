package main.java.org.talaria.communication.secure.tcp;

import main.java.org.talaria.communication.base.tcp.TcpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.net.Socket;
import java.security.GeneralSecurityException;

import static main.java.org.talaria.communication.CommunicationUtilities.aesDecrypt;
import static main.java.org.talaria.communication.CommunicationUtilities.aesEncrypt;

/**
 * TcpCommunication but secure.
 *
 * @author Flavio
 * @see TcpCommunication
 */
public class SecureTcpCommunication extends TcpCommunication {
    /**
     * The secret key to use for encryption.
     */
    private final SecretKey aesSecretKey;

    /**
     * TcpCommunication but secure.
     *
     * @param aesSecretKey the secret key to use for encryption
     * @see TcpCommunication#TcpCommunication(String, int)
     */
    public SecureTcpCommunication(SecretKey aesSecretKey, String host, int port) throws IOException {
        this.aesSecretKey = aesSecretKey;
        super(host, port);
    }

    /**
     * TcpCommunication but secure.
     *
     * @param aesSecretKey the secret key to use for encryption
     * @see TcpCommunication#TcpCommunication(Socket)
     */
    public SecureTcpCommunication(SecretKey aesSecretKey, Socket socket) throws IOException {
        this.aesSecretKey = aesSecretKey;
        super(socket);
    }

    /**
     * send(String) but secure.
     *
     * @see TcpCommunication#send(String)
     */
    @Override
    public void send(String message) throws IOException, GeneralSecurityException {
        send(message.getBytes());
    }

    /**
     * send(byte[]) but secure.
     *
     * @see TcpCommunication#send(byte[])
     */
    @Override
    public void send(byte[] bytes) throws IOException, GeneralSecurityException {
        byte[] encrypt = aesEncrypt(aesSecretKey, bytes);
        super.send(encrypt);
    }

    /**
     * receiveMessage() but secure.
     *
     * @see TcpCommunication#receiveMessage()
     */
    @Override
    public String receiveMessage() throws IOException, GeneralSecurityException, CommunicationException {
        return new String(receiveBytes());
    }

    /**
     * receiveBytes() but secure.
     *
     * @see TcpCommunication#receiveBytes()
     */
    @Override
    public byte[] receiveBytes() throws IOException, GeneralSecurityException, CommunicationException {
        byte[] bytes = super.receiveBytes();
        return aesDecrypt(aesSecretKey, bytes);
    }
}