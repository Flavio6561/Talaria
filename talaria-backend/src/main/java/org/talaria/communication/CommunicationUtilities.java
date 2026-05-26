package main.java.org.talaria.communication;

import main.java.org.talaria.exceptions.communication.NoValidNetworkInterfaceFound;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.ByteBuffer;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Scanner;

/**
 * A collection of utility methods and constants.
 *
 * @author Flavio
 */
public class CommunicationUtilities {
    public static final int DEFAULT_WAIT_SERVER_TIME_MS = 100;
    public static final int DEFAULT_SOCKET_TIMEOUT_MS = 10000;
    public static final int MAX_PACKET_SIZE = 2048;
    public static final String DEFAULT_HANDSHAKING_SERVER_IP = "localhost";
    public static final String DEFAULT_MULTICAST_IP = "230.0.0.1";
    public static final int DEFAULT_HANDSHAKING_PORT = 5555;
    public static final int MAX_MESSAGE_AGE_MS = 5000;

    public static final String publicSignature = "SHA256withRSA";
    public static final String symmetricKeyAlgorithm = "AES";
    public static final String asymmetricKeyGeneratorType = "RSA";
    public static final String rsaCipherTransformation = "RSA/ECB/PKCS1Padding";
    public static final int RSA_KEY_PAIR_SIZE = 2048; // bits
    public static final int AES_KEY_SIZE = 256; // bits
    /**
     * The network interface to use.
     */
    public static final NetworkInterface NETWORK_INTERFACE;
    private static final int GCM_IV_LENGTH = 12; // bytes
    private static final int GCM_TAG_LENGTH = 128; // bits

    static {
        try {
            NETWORK_INTERFACE = getFirstWorkingNetworkInterface();
        } catch (SocketException | NoValidNetworkInterfaceFound exception) {
            throw new RuntimeException(exception);
        }
    }

    /**
     * Get the first working network interface that supports IPv4, is not a loopback interface, and supports multicast.
     *
     * @return the first working network interface
     * @throws SocketException              if failed to get the network interfaces
     * @throws NoValidNetworkInterfaceFound if no valid network interface was found
     */
    private static NetworkInterface getFirstWorkingNetworkInterface() throws SocketException, NoValidNetworkInterfaceFound {
        return NetworkInterface.networkInterfaces().filter(networkInterface -> {
            try {
                if (!networkInterface.isUp() || networkInterface.isLoopback() || !networkInterface.supportsMulticast())
                    return false;

                return networkInterface.inetAddresses().anyMatch(inetAddress -> inetAddress instanceof java.net.Inet4Address);
            } catch (SocketException ignored) {
                return false;
            }
        }).findFirst().orElseThrow(NoValidNetworkInterfaceFound::new);
    }

    /**
     * Encrypt a byte array using AES/GCM/NoPadding.
     *
     * @param aesSecretKey the AES secret key to encrypt with
     * @param bytes        the byte array to encrypt
     * @return the encrypted byte array
     * @throws GeneralSecurityException if failed to encrypt the byte array
     */
    public static byte[] aesEncrypt(SecretKey aesSecretKey, byte[] bytes) throws GeneralSecurityException {
        byte[] initializationVector = new byte[GCM_IV_LENGTH];
        new SecureRandom().nextBytes(initializationVector);

        Cipher aesCipher = Cipher.getInstance("AES/GCM/NoPadding");
        GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH, initializationVector);
        aesCipher.init(Cipher.ENCRYPT_MODE, aesSecretKey, gcmParameterSpec);

        byte[] cipherText = aesCipher.doFinal(bytes);
        ByteBuffer byteBuffer = ByteBuffer.allocate(initializationVector.length + cipherText.length);
        byteBuffer.put(initializationVector);
        byteBuffer.put(cipherText);
        return byteBuffer.array();
    }

    /**
     * Decrypt a byte array using AES/GCM/NoPadding.
     *
     * @param aesSecretKey the AES secret key to decrypt with
     * @param bytes        the byte array to decrypt
     * @return the decrypted byte array
     * @throws GeneralSecurityException if failed to decrypt the byte array
     */
    public static byte[] aesDecrypt(SecretKey aesSecretKey, byte[] bytes) throws GeneralSecurityException {
        ByteBuffer byteBuffer = ByteBuffer.wrap(bytes);
        byte[] initializationVector = new byte[GCM_IV_LENGTH];
        byteBuffer.get(initializationVector);

        byte[] cipherText = new byte[byteBuffer.remaining()];
        byteBuffer.get(cipherText);

        Cipher aesCipher = Cipher.getInstance("AES/GCM/NoPadding");
        GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH, initializationVector);
        aesCipher.init(Cipher.DECRYPT_MODE, aesSecretKey, gcmParameterSpec);

        return aesCipher.doFinal(cipherText);
    }

    /**
     * Convert an object to a byte array.
     *
     * @param object the object to convert
     * @return the byte array
     * @throws IOException if failed to convert the object to a byte array
     */
    public static byte[] objectToBytes(Object object) throws IOException {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        ObjectOutputStream objectOutputStream = new ObjectOutputStream(byteArrayOutputStream);
        objectOutputStream.writeObject(object);
        objectOutputStream.flush();
        return byteArrayOutputStream.toByteArray();
    }

    /**
     * Convert a byte array to an object.
     *
     * @param bytes the byte array to convert
     * @return the object
     * @throws IOException            if failed to convert the byte array to an object
     * @throws ClassNotFoundException if the class of the object could not be found
     */
    public static Object bytesToObject(byte[] bytes) throws IOException, ClassNotFoundException {
        ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(bytes);
        ObjectInputStream objectInputStream = new ObjectInputStream(byteArrayInputStream);
        return objectInputStream.readObject();
    }

    /**
     * Methods that are used to establish point-to-point communication with asymmetric encryption to then switch to symmetric encryption.
     *
     * @author Flavio
     */
    public static class MiscellaneousPointToPoint {
        /**
         * Connects to a server and exchanges the public key to establish symmetric encryption.
         *
         * @param handshakingServerIp the host of the tcp server that will be used to exchange the public key
         * @param handshakingTcpPort  the port used to host the tcp server that will be used to exchange the public key
         * @return the aes secret key
         * @throws GeneralSecurityException if the key exchange fails
         * @throws IOException              if the key exchange fails
         * @throws InterruptedException     if the thread gets interrupted
         */
        public static SecretKey getClientAesKey(String handshakingServerIp, int handshakingTcpPort) throws GeneralSecurityException, IOException, InterruptedException {
            try (Socket socket = new Socket(handshakingServerIp, handshakingTcpPort);
                 PrintWriter printWriter = new PrintWriter(socket.getOutputStream(), true);
                 Scanner scanner = new Scanner(socket.getInputStream())) {

                byte[] publicKeyServer = Base64.getDecoder().decode(scanner.nextLine()); // Receive public key from server

                KeyFactory rsaKeyFactory = KeyFactory.getInstance(CommunicationUtilities.asymmetricKeyGeneratorType);
                PublicKey serverPublicKey = rsaKeyFactory.generatePublic(new X509EncodedKeySpec(publicKeyServer));

                KeyGenerator aesKeyGenerator = KeyGenerator.getInstance(CommunicationUtilities.symmetricKeyAlgorithm);
                aesKeyGenerator.init(CommunicationUtilities.AES_KEY_SIZE);
                SecretKey aesSecretKey = aesKeyGenerator.generateKey();

                Cipher rsaCipher = Cipher.getInstance(CommunicationUtilities.rsaCipherTransformation);
                rsaCipher.init(Cipher.ENCRYPT_MODE, serverPublicKey);
                byte[] encryptedAesKey = rsaCipher.doFinal(aesSecretKey.getEncoded());

                printWriter.println(Base64.getEncoder().encodeToString(encryptedAesKey)); // Send encrypted AES key to server
                Thread.sleep(CommunicationUtilities.DEFAULT_WAIT_SERVER_TIME_MS);

                return aesSecretKey;
            }
        }

        /**
         * Establishes a tcp server that will be used to exchange the public key to establish symmetric encryption.
         *
         * @param handshakingTcpPort the port used to host the tcp server that will be used to exchange the public key
         * @return the aes secret key
         * @throws GeneralSecurityException if the key exchange fails
         * @throws IOException              if the key exchange fails
         */
        public static SecretKey getServerAesSecretKey(int handshakingTcpPort) throws GeneralSecurityException, IOException {
            try (ServerSocket serverSocketHandshaking = new ServerSocket(handshakingTcpPort);
                 Socket socketHandshaking = serverSocketHandshaking.accept();
                 PrintWriter printWriterHandshaking = new PrintWriter(socketHandshaking.getOutputStream(), true);
                 Scanner scannerHandshaking = new Scanner(socketHandshaking.getInputStream())) {

                KeyPairGenerator rsaKeyPairGenerator = KeyPairGenerator.getInstance(CommunicationUtilities.asymmetricKeyGeneratorType);
                rsaKeyPairGenerator.initialize(CommunicationUtilities.RSA_KEY_PAIR_SIZE);
                KeyPair rsaKeyPair = rsaKeyPairGenerator.generateKeyPair();
                PublicKey publicKey = rsaKeyPair.getPublic();
                PrivateKey privateKey = rsaKeyPair.getPrivate();

                printWriterHandshaking.println(Base64.getEncoder().encodeToString(publicKey.getEncoded())); // Send public key to client

                byte[] encryptedAesKey = Base64.getDecoder().decode(scannerHandshaking.nextLine()); // Receive encrypted AES key from client

                Cipher rsaCipher = Cipher.getInstance(CommunicationUtilities.rsaCipherTransformation);
                rsaCipher.init(Cipher.DECRYPT_MODE, privateKey);
                byte[] decryptedAesKey = rsaCipher.doFinal(encryptedAesKey);

                return new SecretKeySpec(decryptedAesKey, 0, decryptedAesKey.length, CommunicationUtilities.symmetricKeyAlgorithm);
            }
        }
    }
}