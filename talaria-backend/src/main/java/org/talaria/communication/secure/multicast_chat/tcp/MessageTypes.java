package main.java.org.talaria.communication.secure.multicast_chat.tcp;

import java.io.Serializable;
import java.security.PublicKey;
import java.util.Map;

/**
 * The handshake containing the username and the RSA Public Key of the client
 *
 * @param username     the username
 * @param rsaPublicKey the RSA Public Key
 */
record ClientHandshake(String username, PublicKey rsaPublicKey) implements Serializable {
}

/**
 * Contains the AES Key encrypted with the Client's RSA Public Key
 *
 * @param encryptedAesKey the encrypted AES Key
 */
record ServerWelcome(byte[] encryptedAesKey) implements Serializable {
}

/**
 * The disconnect message sent to the client
 *
 * @param reason the reason for the disconnect
 */
record ServerLeave(String reason) implements Serializable {
}

/**
 * Contains the phonebook of the server
 *
 * @param phonebook the phonebook
 */
record PhonebookUpdate(Map<String, PublicKey> phonebook) implements Serializable {
}

/**
 * A secure message
 *
 * @param senderUsername the username of the sender
 * @param messageText    the message text
 * @param timestamp      the timestamp of the message
 * @param rsaSignature   the RSA signature of the message
 */
record SecureChatMessage(String senderUsername, String messageText, long timestamp,
                         byte[] rsaSignature) implements Serializable {
}

/**
 * A message sent by the client
 *
 * @param encryptedPayload the encrypted payload
 */
record ClientChatMessage(byte[] encryptedPayload) implements Serializable {
}