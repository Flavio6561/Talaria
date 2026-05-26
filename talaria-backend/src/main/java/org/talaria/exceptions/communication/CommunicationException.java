package main.java.org.talaria.exceptions.communication;

/**
 * Exception thrown when something goes wrong in the communication.
 *
 * @author Flavio
 */
public class CommunicationException extends Exception {
    public CommunicationException(String message) {
        super(message);
    }

    /**
     * Thrown when the default receive port is not set.
     *
     * @author Flavio
     */
    public static class ReceivePortNotSet extends CommunicationException {
        public ReceivePortNotSet() {
            super("Receive port not set");
        }
    }

    /**
     * Thrown when the default host address is not set.
     *
     * @author Flavio
     */
    public static class HostAddressNotSet extends CommunicationException {
        public HostAddressNotSet() {
            super("Send host address not set");
        }
    }

    /**
     * Thrown when the default send port is not set.
     *
     * @author Flavio
     */
    public static class SendPortNotSet extends CommunicationException {
        public SendPortNotSet() {
            super("Send port not set");
        }
    }

    public static class NoPortAvailable extends RuntimeException {
        public NoPortAvailable(String message) {
            super(message);
        }
    }
}