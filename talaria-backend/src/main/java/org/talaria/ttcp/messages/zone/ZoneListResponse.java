package main.java.org.talaria.ttcp.messages.zone;

import java.io.Serializable;
import java.util.List;

public record ZoneListResponse(List<ZoneSummary> zones) implements ZoneMessage, Serializable {
}