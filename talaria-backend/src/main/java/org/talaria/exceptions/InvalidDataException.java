package main.java.org.talaria.exceptions;

/**
 * Represents an exception that occurs when the data provided is invalid.
 *
 * @author Flavio
 */
public class InvalidDataException extends InvalidOperationException {
    public InvalidDataException(String message) {
        super(message);
    }

    /**
     * Thrown when the result of a query is invalid.
     */
    public static class InvalidResultException extends InvalidDataException {
        public InvalidResultException(String message) {
            super(message);
        }
    }
}