package main.java.org.talaria.ttcp;

import java.io.Serializable;

public record MessageEnvelope(String protocol, String version, String messageType,
                              Message message) implements Serializable {
    public MessageEnvelope(Message message) {
        this("TTCP (Talaria Transmission Control Protocol)", "1.0.0", message.type(), message);
    }
}