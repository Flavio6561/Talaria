package main.java.org.talaria.exceptions.communication;

/**
 * Thrown when no valid network interface is found.
 *
 * @author Flavio
 */
public class NoValidNetworkInterfaceFound extends Exception {
    public NoValidNetworkInterfaceFound() {
        super("No valid network interface found");
    }
}