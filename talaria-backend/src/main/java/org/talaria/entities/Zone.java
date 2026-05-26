package main.java.org.talaria.entities;

import java.util.ArrayList;

/**
 * Represents a zone.
 *
 * @author Marco Stagi
 */
public record Zone(String id, String name, String ip, double latitude, double longitude, int radiusMeters,
                   ArrayList<String> phonePrefixes) {
}