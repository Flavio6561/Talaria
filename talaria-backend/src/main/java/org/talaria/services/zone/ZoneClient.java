package main.java.org.talaria.services.zone;

import com.google.gson.*;
import main.java.org.talaria.communication.secure.point_to_point.tcp.ClientPointToPointTcpManager;
import main.java.org.talaria.communication.secure.tcp.SecureTcpCommunication;
import main.java.org.talaria.exceptions.communication.CommunicationException;
import main.java.org.talaria.ttcp.Message;
import main.java.org.talaria.ttcp.MessageEnvelope;
import main.java.org.talaria.ttcp.messages.zone.ZoneListResponse;

import java.io.IOException;
import java.security.GeneralSecurityException;

import static main.java.org.talaria.services.zone.ZoneServer.ZoneServerConnection;
import static main.java.org.talaria.services.zone.ZoneServer.getAvailableZoneServerConnection;

/**
 * The TCP Zone client.
 *
 * @author Flavio
 */
public class ZoneClient {
    /**
     * Gets the enveloped zones from the TCP server.
     *
     * @return MessageEnvelope the TTCP envelope containing the zones
     * @throws IOException if the server is not available
     */
    public MessageEnvelope getZonesEnveloped() throws IOException {
        ZoneServerConnection availableZoneServerConnection = getAvailableZoneServerConnection(false);
        try (SecureTcpCommunication secureTcpCommunication = ClientPointToPointTcpManager.connect(availableZoneServerConnection.handshakingHostName, availableZoneServerConnection.handshakingPort, availableZoneServerConnection.communicationHostName, availableZoneServerConnection.communicationPort)) {
            String json = secureTcpCommunication.receiveMessage();
            availableZoneServerConnection.free();

            return getMessageEnvelopeFromValidatedJson(json);
        } catch (GeneralSecurityException | CommunicationException | InterruptedException exception) {
            throw new IOException("Error while receiving zones via secure TCP channel", exception);
        }
    }

    /**
     * Gets a message envelope from a validated JSON input.
     *
     * @param json the JSON to parse and validate
     * @return MessageEnvelope the TTCP envelope containing the zones
     * @throws IOException if the message type is not valid
     */
    private MessageEnvelope getMessageEnvelopeFromValidatedJson(String json) throws IOException {
        JsonObject jsonObject = JsonParser.parseString(json).getAsJsonObject();
        String messageType = jsonObject.get("messageType").getAsString();

        if ("ZoneListResponse".equals(messageType))
            return getTTCPZoneListResponseGson().fromJson(json, MessageEnvelope.class);
        throw new IOException("Invalid message type found in TCP zone list system: " + messageType);
    }

    /**
     * Gets the Gson instance for deserializing the ZoneListResponse.
     *
     * @return Gson instance
     */
    private Gson getTTCPZoneListResponseGson() {
        return new GsonBuilder().registerTypeAdapter(Message.class, (JsonDeserializer<Message>) (jsonElement, type, jsonDeserializationContext) -> jsonDeserializationContext.deserialize(jsonElement, ZoneListResponse.class)).create();
    }
}