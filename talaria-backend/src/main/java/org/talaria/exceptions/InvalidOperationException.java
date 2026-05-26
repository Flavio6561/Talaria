package main.java.org.talaria.exceptions;

/**
 * Exception thrown when an operation is not allowed.
 *
 * @author Flavio
 */
public class InvalidOperationException extends Exception {
    public InvalidOperationException(String message) {
        super(message);
    }

    public static class RestaurantClosed extends InvalidOperationException {
        public RestaurantClosed() {
            super("Restaurant is closed");
        }
    }

    public static class RiderBusy extends InvalidOperationException {
        public RiderBusy() {
            super("The rider is currently busy");
        }
    }
}