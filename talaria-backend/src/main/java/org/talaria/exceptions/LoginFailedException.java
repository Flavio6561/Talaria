package main.java.org.talaria.exceptions;

/**
 * Exception thrown when login fails.
 *
 * @author Flavio
 */
public class LoginFailedException extends InvalidDataException {
    LoginFailedException(String string) {
        super(string);
    }

    /**
     * Thrown when the username is not found.
     */
    public static class UsernameNotFoundException extends LoginFailedException {
        public UsernameNotFoundException(String username) {
            super("Login failed: username '" + username + "' not found");
        }
    }

    /**
     * Thrown when the VAT number is not found.
     */
    public static class VatNumberNotFoundException extends LoginFailedException {
        public VatNumberNotFoundException(String vatNumber) {
            super("Login failed: VAT number '" + vatNumber + "' not found");
        }
    }

    /**
     * Thrown when the password is incorrect.
     */
    public static class IncorrectPasswordException extends LoginFailedException {
        public IncorrectPasswordException(String username) {
            super("Login failed: incorrect password for user / VAT number '" + username + "'");
        }
    }
}