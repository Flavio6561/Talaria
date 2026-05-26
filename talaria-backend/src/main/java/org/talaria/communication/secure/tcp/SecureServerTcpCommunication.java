package main.java.org.talaria.communication.secure.tcp;

import main.java.org.talaria.communication.base.tcp.ServerTcpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.ArrayList;

import static main.java.org.talaria.communication.CommunicationUtilities.aesDecrypt;
import static main.java.org.talaria.communication.CommunicationUtilities.aesEncrypt;

/**
 * MultipleServerTcpCommunication but secure.
 *
 * @author Flavio
 * @see ServerTcpCommunication
 */
public class SecureServerTcpCommunication extends ServerTcpCommunication {
    /**
     * The secret key to use for encryption.
     */
    private final SecretKey aesSecretKey;

    /**
     * MultipleServerTcpCommunication but secure.
     *
     * @param aesSecretKey the secret key to use for encryption
     * @see ServerTcpCommunication#ServerTcpCommunication(int, int)
     */
    public SecureServerTcpCommunication(SecretKey aesSecretKey, int numberOfClients, int port) throws IOException {
        this.aesSecretKey = aesSecretKey;
        super(numberOfClients, port);
    }

    /**
     * send(String) but secure.
     *
     * @see ServerTcpCommunication#send(String)
     */
    @Override
    public void send(String message) throws IOException, GeneralSecurityException {
        send(message.getBytes());
    }

    /**
     * send(byte[]) but secure.
     *
     * @see ServerTcpCommunication#send(byte[])
     */
    @Override
    public void send(byte[] bytes) throws IOException, GeneralSecurityException {
        byte[] encrypt = aesEncrypt(aesSecretKey, bytes);
        super.send(encrypt);
    }

    /**
     * receiveMessageArrayList() but secure.
     *
     * @see ServerTcpCommunication#receiveMessageArrayList()
     */
    @Override
    public ArrayList<String> receiveMessageArrayList() throws IOException, GeneralSecurityException, CommunicationException {
        ArrayList<byte[]> decryptedBytesList = receiveBytesArrayList();
        ArrayList<String> messages = new ArrayList<>();

        for (byte[] bytes : decryptedBytesList)
            messages.add(new String(bytes));

        return messages;
    }

    /**
     * receiveMessage() but secure.
     *
     * @see ServerTcpCommunication#receiveMessage()
     */
    @Override
    public String receiveMessage() throws IOException, GeneralSecurityException, CommunicationException {
        super.hasOneClientConnected();
        return receiveMessageArrayList().getFirst();
    }

    /**
     * receiveBytesArrayList() but secure.
     *
     * @see ServerTcpCommunication#receiveBytesArrayList()
     */
    @Override
    public ArrayList<byte[]> receiveBytesArrayList() throws IOException, GeneralSecurityException, CommunicationException {
        ArrayList<byte[]> encryptedList = super.receiveBytesArrayList();
        ArrayList<byte[]> decryptedList = new ArrayList<>();

        for (byte[] encrypted : encryptedList)
            decryptedList.add(aesDecrypt(aesSecretKey, encrypted));

        return decryptedList;
    }

    /**
     * receiveBytes() but secure.
     *
     * @see ServerTcpCommunication#receiveBytes()
     */
    @Override
    public byte[] receiveBytes() throws IOException, GeneralSecurityException, CommunicationException {
        super.hasOneClientConnected();
        return receiveBytesArrayList().getFirst();
    }
}