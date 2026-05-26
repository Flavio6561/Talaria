package main.java.org.talaria.ttcp.messages.zone;

import java.io.Serializable;
import java.util.List;

public record ZoneSummary(String id, String name, double latitude, double longitude, double radiusMeters,
                          List<String> phonePrefixes) implements Serializable {
}